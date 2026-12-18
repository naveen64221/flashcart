// All calls to the Spring Boot backend live here.

export type Product = {
  id: number;
  name: string;
  priceCents: number;
  dbStock: number;
  redisStock: number | null;
  unitsSold: number;
};

export type MinuteSales = { minute: string; orders: number; units: number; revenueCents: number };

export type Summary = {
  orders: number;
  units: number;
  revenueCents: number;
  perMinute: MinuteSales[];
  pipelineConnected: boolean;
};

export type OrderResult = { status: number; orderId?: number };

const BASE = "/api";

async function getJson<T>(path: string): Promise<T> {
  const res = await fetch(`${BASE}${path}`);
  if (!res.ok) throw new Error(`Request failed (${res.status})`);
  return res.json() as Promise<T>;
}

export const getProducts = () => getJson<Product[]>("/products");
export const getSummary = () => getJson<Summary>("/analytics/summary");

/** Never throws: returns the HTTP status (201 placed, 409 sold out, 0 = network error). */
export async function placeOrder(productId: number, quantity: number): Promise<OrderResult> {
  try {
    const res = await fetch(`${BASE}/orders`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ productId, quantity }),
    });
    if (res.status === 201) {
      const body = await res.json();
      return { status: 201, orderId: body.id };
    }
    return { status: res.status };
  } catch {
    return { status: 0 };
  }
}

export async function restock(productId: number, stock: number): Promise<Product> {
  const res = await fetch(`${BASE}/products/${productId}/restock`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ stock }),
  });
  if (!res.ok) throw new Error(`Restock failed (${res.status})`);
  return res.json();
}

export const money = (cents: number) =>
  (cents / 100).toLocaleString("en-US", { style: "currency", currency: "USD" });

// ---- Real event search (Ticketmaster Discovery API, called through our backend) ----

export type EventResult = {
  id: string;
  name: string;
  date: string | null;
  venue: string | null;
  city: string | null;
  imageUrl: string | null;
  url: string | null;
};

export async function searchEvents(keyword: string): Promise<EventResult[]> {
  const res = await fetch(`${BASE}/discovery/events?keyword=${encodeURIComponent(keyword)}`);
  if (!res.ok) {
    let message = `Search failed (${res.status})`;
    try {
      const body = await res.json();
      if (typeof body.detail === "string") message = body.detail;
      else if (typeof body.message === "string" && body.message) message = body.message;
    } catch {
      /* not JSON */
    }
    throw new Error(message);
  }
  return res.json();
}

export async function createProduct(name: string, priceCents: number, stock: number): Promise<Product> {
  const res = await fetch(`${BASE}/products`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ name, priceCents, stock }),
  });
  if (!res.ok) throw new Error(`Could not create flash sale (${res.status})`);
  return res.json();
}

// ---- Product catalog search (DummyJSON, called through our backend, no key needed) ----

export type CatalogItem = {
  id: number;
  name: string;
  brand: string | null;
  category: string | null;
  priceCents: number;
  imageUrl: string | null;
};

export async function searchCatalog(q: string): Promise<CatalogItem[]> {
  const res = await fetch(`${BASE}/catalog/search?q=${encodeURIComponent(q)}`);
  if (!res.ok) {
    let message = `Search failed (${res.status})`;
    try {
      const body = await res.json();
      if (typeof body.message === "string" && body.message) message = body.message;
    } catch {
      /* not JSON */
    }
    throw new Error(message);
  }
  return res.json();
}
