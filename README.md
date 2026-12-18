# FlashCart

[![CI](https://github.com/naveen64221/flashcart/actions/workflows/ci.yml/badge.svg)](https://github.com/naveen64221/flashcart/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java_21-Spring_Boot_4-6DB33F)
![Redis](https://img.shields.io/badge/Redis-atomic_stock-DC382D)
![Kafka](https://img.shields.io/badge/Kafka-events-231F20)

**A flash-sale order system that never oversells.**
When hundreds of shoppers try to buy the last units at the same moment, FlashCart
reserves stock atomically in Redis, double-checks it in PostgreSQL, publishes every
order to Kafka, and a Python data pipeline turns the event stream into live sales analytics.
Shoppers can also search a product catalog (DummyJSON public API) and turn any product
into a flash sale with one click.

![FlashCart screenshot](docs/images/screenshot.png)

## Load test result

A [k6](https://k6.io) test sent **1,000 orders from 200 concurrent virtual users** for a product with **100 units**:

| Metric | Result |
|--------|--------|
| Orders placed (HTTP 201) | **100**, exactly the stock |
| Sold out (HTTP 409) | 900 |
| Overselling | **0 units** |
| Unexpected errors | 0 (100% of checks passed) |
| Throughput | ~507 requests/second on a laptop |
| Response time p95 | 868 ms |

## Architecture

```
 React storefront ──▶ Spring Boot API (Java 21)
                          │
                          ├─▶ Redis        reserve stock atomically (Lua script)
                          ├─▶ PostgreSQL   guarded UPDATE + save order (JPA)
                          └─▶ Kafka        publish OrderPlaced event
                                   │
                                   ▼
                          Python pipeline ──▶ PostgreSQL sales_minutely ──▶ /analytics/summary ──▶ dashboard
```

| Layer | Technology |
|-------|-----------|
| API | Java 21, Spring Boot 4, Spring Web, Validation, Actuator |
| Stock counter | Redis 7 (Lua script for atomic check-and-decrement) |
| Database | PostgreSQL 17, Spring Data JPA |
| Events | Apache Kafka 3.9 (KRaft mode) |
| Data pipeline | Python, kafka-python, pg8000 |
| Frontend | React 18, TypeScript, Vite |
| External APIs | DummyJSON product catalog, Ticketmaster Discovery API (optional) |
| Testing | JUnit 5 + Mockito, pytest, k6 load test |
| DevOps | Docker, Docker Compose, GitHub Actions (4 jobs) |

## How overselling is prevented

1. **Redis reserves first.** A Lua script reads the stock and decrements it in one atomic step.
   Redis runs scripts one at a time, so two buyers can never both take the last unit.
2. **PostgreSQL double-checks.** `UPDATE ... SET stock = stock - :qty WHERE stock >= :qty`
   only succeeds when enough stock is left. This is a second safety net.
3. **Compensation on failure.** If the database step fails, the Redis reservation is released.
4. **Events after commit.** The Kafka event is sent only after the database transaction commits,
   so downstream systems never see an order that was rolled back.

## Product search (third-party API)

`GET /catalog/search?q=phone` calls the public **DummyJSON** product API from the backend and
returns a simplified list (name, brand, category, price in cents, image). The storefront shows the
results and can turn any product into a FlashCart flash sale with 100 units.

There is also an optional **Ticketmaster Discovery API** integration (`GET /discovery/events?keyword=`)
for real event listings. It reads its key from the `TICKETMASTER_API_KEY` environment variable on the
server, so the key is never sent to the browser or committed to Git.

Catalog and event data come from public APIs; purchases in FlashCart are simulated to demonstrate the order engine.

## Data pipeline

`pipeline/pipeline.py` consumes the `orders` topic and maintains a per-minute sales table.

- **At-least-once delivery:** Kafka offsets are committed only after the database write succeeds.
- **Idempotent processing:** each order id is stored in `processed_orders`; a message delivered
  twice is counted once. Together this gives effectively exactly-once results.
- **Bad messages are skipped, not fatal:** invalid events are logged and ignored.

## Design decisions

| Decision | Why |
|----------|-----|
| Money stored as cents (`long`) | Avoids floating-point rounding errors |
| Redis + PostgreSQL instead of DB locks alone | Redis absorbs the traffic spike; the DB stays the source of truth |
| Stock loaded from PostgreSQL into Redis on startup | Redis always starts from the true number |
| Kafka key = product id | All events for one product stay in order |
| Kafka `max.block.ms=2000` | A slow or stopped Kafka cannot freeze customer requests |
| Unit tests mock Redis and the DB | Fast, free tests that run anywhere, including CI |

## Run locally

**Requirements:** Java 21, Docker Desktop, Python 3.12+, Node.js 20+

```bash
# 1. Start PostgreSQL, Redis and Kafka
docker compose up -d

# 2. Start the API (http://localhost:8080)
#    Optional: the Ticketmaster event search needs a key from developer.ticketmaster.com
#    export TICKETMASTER_API_KEY=your-key-here
./mvnw spring-boot:run

# 3. Start the data pipeline (new terminal)
cd pipeline
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python pipeline.py

# 4. Start the frontend (new terminal, http://localhost:5173)
cd frontend
npm install
npm run dev
```

**Run the load test** (uses Docker, nothing to install):

```bash
curl -X POST localhost:8080/products/1/restock -H "Content-Type: application/json" -d '{"stock":100}'
docker run --rm -i -e BASE_URL=http://host.docker.internal:8080 grafana/k6 run - < loadtest/flash-sale.js
```

## Tests

```bash
./mvnw test                  # 11 Java unit tests
cd pipeline && pytest -q     # 5 pipeline tests
```

GitHub Actions runs 4 jobs on every push: backend tests, pipeline tests, frontend build and Docker build.

## API

| Method | Path | Description |
|--------|------|-------------|
| GET | `/products` | List products with DB stock, Redis stock and units sold |
| GET | `/products/{id}` | One product |
| POST | `/products` | Create a product |
| POST | `/products/{id}/restock` | Reset stock (DB and Redis) |
| POST | `/orders` | Place an order: 201 placed, 409 sold out, 400 invalid, 404 unknown product |
| GET | `/orders/{id}` | One order |
| GET | `/catalog/search?q=` | Search products (DummyJSON) |
| GET | `/discovery/events?keyword=` | Search real events (Ticketmaster, optional key) |
| GET | `/analytics/summary` | Revenue, units and orders per minute (from the pipeline) |
| GET | `/actuator/health` | Health of the app, PostgreSQL and Redis |

## Roadmap

- [ ] Transactional outbox pattern for guaranteed event delivery
- [ ] Integration tests with Testcontainers
- [ ] Deploy on Kubernetes with Helm (see the LaunchPad project)
