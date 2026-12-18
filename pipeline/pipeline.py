"""FlashCart sales pipeline.

Reads OrderPlaced events from the Kafka topic "orders" and keeps a per-minute
sales table in PostgreSQL ("sales_minutely") that the Java API serves at /analytics/summary.

Reliability:
- Kafka offsets are committed only AFTER the database write succeeds (at-least-once delivery).
- Every order id is recorded in "processed_orders", so a message delivered twice is counted once.
  Together this gives effectively exactly-once results.

Run:  python pipeline.py
"""
from __future__ import annotations

import logging
import os

import pg8000.native
from kafka import KafkaConsumer

from aggregate import OrderEvent, parse_event

TOPIC = "orders"
BOOTSTRAP = os.getenv("KAFKA_BOOTSTRAP", "localhost:9092")

SCHEMA = [
    "CREATE TABLE IF NOT EXISTS processed_orders (order_id BIGINT PRIMARY KEY)",
    """CREATE TABLE IF NOT EXISTS sales_minutely (
           sale_minute   TEXT   NOT NULL,
           product_id    BIGINT NOT NULL,
           orders        INT    NOT NULL,
           units         INT    NOT NULL,
           revenue_cents BIGINT NOT NULL,
           PRIMARY KEY (sale_minute, product_id))""",
]

log = logging.getLogger("pipeline")


def connect_db() -> pg8000.native.Connection:
    return pg8000.native.Connection(
        user=os.getenv("DB_USER", "flashcart"),
        password=os.getenv("DB_PASSWORD", "flashcart"),
        host=os.getenv("DB_HOST", "localhost"),
        port=int(os.getenv("DB_PORT", "5432")),
        database=os.getenv("DB_NAME", "flashcart"),
    )


def record(db: pg8000.native.Connection, event: OrderEvent) -> bool:
    """Adds one order to the sales table. Returns False if it was already counted."""
    db.run("START TRANSACTION")
    try:
        inserted = db.run(
            "INSERT INTO processed_orders (order_id) VALUES (:id) "
            "ON CONFLICT DO NOTHING RETURNING order_id",
            id=event.order_id,
        )
        if inserted:
            db.run(
                "INSERT INTO sales_minutely (sale_minute, product_id, orders, units, revenue_cents) "
                "VALUES (:m, :p, 1, :u, :r) "
                "ON CONFLICT (sale_minute, product_id) DO UPDATE SET "
                "orders = sales_minutely.orders + 1, "
                "units = sales_minutely.units + EXCLUDED.units, "
                "revenue_cents = sales_minutely.revenue_cents + EXCLUDED.revenue_cents",
                m=event.minute, p=event.product_id, u=event.quantity, r=event.total_cents,
            )
        db.run("COMMIT")
        return bool(inserted)
    except Exception:
        db.run("ROLLBACK")
        raise


def main() -> None:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    db = connect_db()
    for statement in SCHEMA:
        db.run(statement)

    consumer = KafkaConsumer(
        TOPIC,
        bootstrap_servers=BOOTSTRAP,
        group_id="sales-pipeline",
        auto_offset_reset="earliest",  # first run: process every order ever placed
        enable_auto_commit=False,      # we commit ourselves, after the database write
    )
    log.info("Listening to Kafka topic '%s' on %s ...", TOPIC, BOOTSTRAP)

    counted = skipped = 0
    for message in consumer:
        event = parse_event(message.value)
        if event is None:
            skipped += 1
            log.warning("Skipped invalid message at offset %s", message.offset)
        elif record(db, event):
            counted += 1
            if counted % 50 == 0:
                log.info("Counted %d orders so far", counted)
        else:
            log.info("Order %d already counted (duplicate delivery)", event.order_id)
        consumer.commit()


if __name__ == "__main__":
    main()
