import { FormEvent, useCallback, useEffect, useState } from "react";
import {
  createProduct, getProducts, getSummary, money, placeOrder, restock, searchCatalog,
  CatalogItem, Product, Summary,
} from "./api";

const GITHUB_URL = "https://github.com/naveen64221/flashcart";
const RESTOCK_TO = 100;
const SHOPPERS = 300;
const STACK = ["Java 21", "Spring Boot", "PostgreSQL", "Redis", "Kafka", "Python", "React", "Docker", "k6", "DummyJSON API"];

type SaleRun = { running: boolean; placed: number; soldOut: number; errors: number; ms: number };
const EMPTY_RUN: SaleRun = { running: false, placed: 0, soldOut: 0, errors: 0, ms: 0 };

export default function App() {
  const [products, setProducts] = useState<Product[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [summary, setSummary] = useState<Summary | null>(null);
  const [offline, setOffline] = useState(false);
  const [qty, setQty] = useState(1);
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const [run, setRun] = useState<SaleRun>(EMPTY_RUN);

  const [keyword, setKeyword] = useState("");
  const [results, setResults] = useState<CatalogItem[]>([]);
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState("");
  const [searched, setSearched] = useState(false);

  const product = products.find((p) => p.id === selectedId) ?? products[0] ?? null;

  const refresh = useCallback(async () => {
    try {
      const [list, s] = await Promise.all([getProducts(), getSummary()]);
      setProducts(list);
      setSummary(s);
      setOffline(false);
    } catch {
      setOffline(true);
    }
  }, []);

  // Live updates: refresh stock and sales every second.
  useEffect(() => {
    refresh();
    const timer = setInterval(refresh, 1000);
    return () => clearInterval(timer);
  }, [refresh]);

  function select(id: number) {
    setSelectedId(id);
    setRun(EMPTY_RUN);
    setMessage(null);
  }

  async function buy() {
    if (!product) return;
    const result = await placeOrder(product.id, qty);
    if (result.status === 201) setMessage({ ok: true, text: `Order #${result.orderId} placed for ${qty} × ${product.name}` });
    else if (result.status === 409) setMessage({ ok: false, text: "Sold out. Every unit has been sold." });
    else setMessage({ ok: false, text: `Could not place order (status ${result.status})` });
    refresh();
  }

  async function doRestock() {
    if (!product) return;
    await restock(product.id, RESTOCK_TO);
    setRun(EMPTY_RUN);
    setMessage({ ok: true, text: `Restocked to ${RESTOCK_TO} units` });
    refresh();
  }

  /** Sends SHOPPERS orders at the same time, like a real flash sale. */
  async function simulateFlashSale() {
    if (!product) return;
    const start = performance.now();
    setRun({ ...EMPTY_RUN, running: true });
    const results = await Promise.all(Array.from({ length: SHOPPERS }, () => placeOrder(product.id, 1)));
    setRun({
      running: false,
      placed: results.filter((r) => r.status === 201).length,
      soldOut: results.filter((r) => r.status === 409).length,
      errors: results.filter((r) => r.status !== 201 && r.status !== 409).length,
      ms: Math.round(performance.now() - start),
    });
    refresh();
  }

  async function onSearch(e: FormEvent) {
    e.preventDefault();
    const q = keyword.trim();
    if (!q) return;
    setSearching(true);
    setSearchError("");
    try {
      setResults(await searchCatalog(q));
    } catch (err) {
      setResults([]);
      setSearchError((err as Error).message);
    } finally {
      setSearching(false);
      setSearched(true);
    }
  }

  /** Turns a catalog product into a FlashCart flash sale with 100 units. */
  async function startSaleFor(item: CatalogItem) {
    try {
      const created = await createProduct(item.name.slice(0, 200), item.priceCents, RESTOCK_TO);
      await refresh();
      select(created.id);
      setMessage({ ok: true, text: `Flash sale created: ${RESTOCK_TO} units of ${item.name}` });
      window.scrollTo({ top: document.getElementById("store")?.offsetTop ?? 0, behavior: "smooth" });
    } catch (err) {
      setMessage({ ok: false, text: (err as Error).message });
    }
  }

  const stockPct = product ? Math.min(100, (product.dbStock / RESTOCK_TO) * 100) : 0;
  const inSync = product && product.redisStock === product.dbStock;
  const maxUnits = Math.max(1, ...(summary?.perMinute.map((m) => m.units) ?? [1]));

  return (
    <div className="page">
      <header className="top">
        <div className="brand">
          <span className="logo">⚡</span>
          <div>
            <h1>FlashCart</h1>
            <p>A flash-sale store that never oversells, even with hundreds of shoppers at once.</p>
          </div>
        </div>
        <a className="gh" href={GITHUB_URL} target="_blank" rel="noreferrer">View source on GitHub →</a>
      </header>

      {offline && (
        <div className="banner">Cannot reach the backend. Start it with <code>./mvnw spring-boot:run</code>.</div>
      )}

      {/* Product catalog search */}
      <section className="card">
        <div className="label">Find products · DummyJSON catalog API</div>
        <form className="search" onSubmit={onSearch}>
          <input
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="Search products… e.g. phone, laptop, watch, perfume"
            aria-label="Search products"
          />
          <button className="primary" type="submit" disabled={searching || !keyword.trim()}>
            {searching ? "Searching…" : "Search"}
          </button>
        </form>
        {searchError && <div className="msg bad">{searchError}</div>}
        {searched && !searchError && results.length === 0 && !searching && (
          <p className="muted">No products found. Try phone, laptop, watch or shoes.</p>
        )}
        {results.length > 0 && (
          <div className="events">
            {results.map((item) => (
              <div className="event" key={item.id}>
                {item.imageUrl ? <img src={item.imageUrl} alt="" loading="lazy" /> : <div className="noimg">🛍️</div>}
                <div className="event-body">
                  <div className="event-name" title={item.name}>{item.name}</div>
                  <div className="muted small">
                    {[item.brand, item.category].filter(Boolean).join(" · ")}
                  </div>
                  <div className="event-price">{money(item.priceCents)}</div>
                  <div className="event-actions">
                    <button className="ghost small-btn" onClick={() => startSaleFor(item)}>
                      Create flash sale ({RESTOCK_TO} units)
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
        <p className="muted small">
          Catalog data comes from the public DummyJSON API. Purchases in FlashCart are simulated, for demonstrating the order engine.
        </p>
      </section>

      {/* Product picker */}
      {products.length > 1 && (
        <div className="picker" id="store">
          {products.map((p) => (
            <button
              key={p.id}
              className={`chip ${product?.id === p.id ? "active" : ""}`}
              onClick={() => select(p.id)}
              title={p.name}
            >
              {p.name}
              <span className="chip-stock">{p.dbStock}</span>
            </button>
          ))}
        </div>
      )}

      <div className="grid" id={products.length > 1 ? undefined : "store"}>
        {/* Product */}
        <section className="card">
          <div className="label">Today's deal</div>
          {product ? (
            <>
              <h2>{product.name}</h2>
              <div className="price">{money(product.priceCents)}</div>

              <div className="stock-row">
                <span className={`stock ${product.dbStock === 0 ? "out" : ""}`}>
                  {product.dbStock === 0 ? "Sold out" : `${product.dbStock} left`}
                </span>
                <span className={`sync ${inSync ? "ok" : "warn"}`}>
                  Redis {product.redisStock ?? "–"} · PostgreSQL {product.dbStock} {inSync ? "✓ in sync" : "⚠ out of sync"}
                </span>
              </div>
              <div className="bar"><div style={{ width: `${stockPct}%` }} /></div>

              <div className="buy">
                <select value={qty} onChange={(e) => setQty(Number(e.target.value))} aria-label="Quantity">
                  {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n}</option>)}
                </select>
                <button className="primary" onClick={buy} disabled={product.dbStock === 0}>Buy now</button>
                <button className="ghost" onClick={doRestock}>Restock to {RESTOCK_TO}</button>
              </div>
              {message && <div className={`msg ${message.ok ? "ok" : "bad"}`}>{message.text}</div>}
            </>
          ) : (
            <p className="muted">Loading product…</p>
          )}
        </section>

        {/* Flash sale simulator */}
        <section className="card">
          <div className="label">Flash sale simulator</div>
          <h2>{SHOPPERS} shoppers, one button</h2>
          <p className="muted">
            Sends {SHOPPERS} orders at the same time for the selected item. Redis reserves stock in one
            atomic step, so successful orders can never exceed the stock.
          </p>
          <button className="primary wide" onClick={simulateFlashSale} disabled={run.running || !product}>
            {run.running ? "Shoppers are buying…" : `Start flash sale (${SHOPPERS} shoppers)`}
          </button>

          <div className="tiles four">
            <div className="tile"><span>{run.placed}</span>Orders placed</div>
            <div className="tile"><span>{run.soldOut}</span>Sold out (409)</div>
            <div className="tile"><span>{run.errors}</span>Errors</div>
            <div className="tile"><span>{run.ms ? `${(run.ms / 1000).toFixed(1)}s` : "–"}</span>Duration</div>
          </div>
          <p className="muted small">Tip: restock first, then start. Placed orders will equal the stock exactly.</p>
        </section>
      </div>

      {/* Analytics from the data pipeline */}
      <section className="card">
        <div className="label">Sales analytics · built by the Kafka → Python → PostgreSQL pipeline</div>
        {summary && !summary.pipelineConnected ? (
          <p className="muted">
            No sales data yet. Start the pipeline with <code>python pipeline.py</code> in the <code>pipeline</code> folder.
          </p>
        ) : (
          <>
            <div className="tiles">
              <div className="tile"><span>{money(summary?.revenueCents ?? 0)}</span>Revenue</div>
              <div className="tile"><span>{summary?.units ?? 0}</span>Units sold</div>
              <div className="tile"><span>{summary?.orders ?? 0}</span>Orders</div>
            </div>
            <div className="chart" aria-label="Units sold per minute">
              {summary?.perMinute.map((m) => (
                <div className="col" key={m.minute} title={`${m.minute} UTC: ${m.units} units, ${money(m.revenueCents)}`}>
                  <div className="fill" style={{ height: `${(m.units / maxUnits) * 100}%` }} />
                  <div className="tick">{m.minute.slice(11)}</div>
                </div>
              ))}
            </div>
            <div className="muted small">Units sold per minute (UTC), all products. Hover a bar for details.</div>
          </>
        )}
      </section>

      <footer className="stack">
        {STACK.map((s) => <span key={s} className="badge">{s}</span>)}
      </footer>
    </div>
  );
}
