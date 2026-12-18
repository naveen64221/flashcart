// Flash-sale load test: 200 virtual shoppers send 1,000 orders as fast as they can
// for a product with limited stock. Expected result: exactly as many successful
// orders (201) as there were units in stock, and the rest "sold out" (409).
//
// Run (no install needed, uses Docker):
//   docker run --rm -i -e BASE_URL=http://host.docker.internal:8080 grafana/k6 run - < loadtest/flash-sale.js

import http from "k6/http";
import { check } from "k6";
import { Counter } from "k6/metrics";

const ordersPlaced = new Counter("orders_placed");
const soldOut = new Counter("sold_out");
const errors = new Counter("unexpected_errors");

export const options = {
  scenarios: {
    flash_sale: {
      executor: "shared-iterations",
      vus: 200,
      iterations: 1000,
      maxDuration: "60s",
    },
  },
};

const BASE = __ENV.BASE_URL || "http://localhost:8080";
const PRODUCT_ID = Number(__ENV.PRODUCT_ID || 1);

export default function () {
  const res = http.post(
    `${BASE}/orders`,
    JSON.stringify({ productId: PRODUCT_ID, quantity: 1 }),
    { headers: { "Content-Type": "application/json" } }
  );

  if (res.status === 201) ordersPlaced.add(1);
  else if (res.status === 409) soldOut.add(1);
  else errors.add(1);

  check(res, { "201 placed or 409 sold out": (r) => r.status === 201 || r.status === 409 });
}
