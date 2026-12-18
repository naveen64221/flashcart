from aggregate import minute_bucket, parse_event


def event(**overrides):
    data = {
        "event": "OrderPlaced",
        "orderId": 7,
        "productId": 1,
        "quantity": 2,
        "totalCents": 99998,
        "createdAt": "2026-12-17T23:42:32.536249100Z",
    }
    data.update(overrides)
    import json
    return json.dumps(data).encode()


def test_minute_bucket_cuts_to_the_minute():
    assert minute_bucket("2026-12-17T23:42:32.536249100Z") == "2026-12-17T23:42"


def test_parses_a_valid_event():
    e = parse_event(event())
    assert e is not None
    assert (e.order_id, e.product_id, e.quantity, e.total_cents) == (7, 1, 2, 99998)
    assert e.minute == "2026-12-17T23:42"


def test_ignores_invalid_json():
    assert parse_event(b"not json") is None
    assert parse_event(None) is None


def test_ignores_other_event_types():
    assert parse_event(event(event="OrderCancelled")) is None


def test_ignores_missing_fields_and_bad_values():
    assert parse_event(b'{"event": "OrderPlaced"}') is None
    assert parse_event(event(quantity=0)) is None
    assert parse_event(event(createdAt="yesterday")) is None
