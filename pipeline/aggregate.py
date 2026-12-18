"""Pure functions for the sales pipeline: no Kafka or database needed, so they are easy to test."""
from __future__ import annotations

import json
from dataclasses import dataclass


@dataclass(frozen=True)
class OrderEvent:
    order_id: int
    product_id: int
    quantity: int
    total_cents: int
    minute: str  # e.g. "2026-12-17T23:42" (UTC)


def minute_bucket(timestamp: str) -> str:
    """'2026-12-17T23:42:32.536249100Z' -> '2026-12-17T23:42'. Groups sales by minute."""
    if len(timestamp) < 16 or timestamp[10] != "T" or timestamp[13] != ":":
        raise ValueError(f"Not an ISO timestamp: {timestamp!r}")
    return timestamp[:16]


def parse_event(raw: bytes | str | None) -> OrderEvent | None:
    """Turns one Kafka message into an OrderEvent. Returns None for anything invalid,
    so one bad message can never crash the pipeline."""
    if raw is None:
        return None
    try:
        data = json.loads(raw)
    except (ValueError, TypeError):
        return None
    if not isinstance(data, dict) or data.get("event") != "OrderPlaced":
        return None
    try:
        event = OrderEvent(
            order_id=int(data["orderId"]),
            product_id=int(data["productId"]),
            quantity=int(data["quantity"]),
            total_cents=int(data["totalCents"]),
            minute=minute_bucket(str(data["createdAt"])),
        )
    except (KeyError, ValueError, TypeError):
        return None
    if event.quantity <= 0 or event.total_cents < 0:
        return None
    return event
