"use client";
import Link from "next/link";
import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { Empty, ErrorBox, Loading, Shell, Thumb, errorMessage } from "@/components/ui";
import { PRODUCT_CATEGORIES, coverUrl, endpoints, prettyEnum, type Product } from "@/lib/api";

export default function ProductsPage() {
  const router = useRouter();
  const [products, setProducts] = useState<Product[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [category, setCategory] = useState("all");
  const [showForm, setShowForm] = useState(false);
  const [name, setName] = useState("");
  const [newCategory, setNewCategory] = useState<string>("shirt");
  const [color, setColor] = useState("");
  const [description, setDescription] = useState("");
  const [busy, setBusy] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try { setProducts(await endpoints.listProducts()); }
    catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const visible = useMemo(() => (products ?? []).filter((p) =>
    (category === "all" || p.category === category) &&
    p.name.toLowerCase().includes(search.trim().toLowerCase())), [products, search, category]);

  async function create(e: FormEvent) {
    e.preventDefault(); setFormError(null); setBusy(true);
    try {
      const created = await endpoints.createProduct({
        name: name.trim(), category: newCategory,
        color: color.trim() || undefined, description: description.trim() || undefined,
      });
      router.push(`/products/${created.id}`);
    } catch (err) { setFormError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  return (
    <Shell title="Products" subtitle="Garments use Virtual Try-On. Bags, jewelry and objects use Object Editing."
      actions={<button className="btn btn-black" onClick={() => setShowForm((v) => !v)}>{showForm ? "Close" : "＋ Add product"}</button>}>
      {showForm && (
        <form className="card stack" onSubmit={create}>
          <div className="entity-name">New product</div>
          {formError && <div className="form-error" role="alert">{formError}</div>}
          <div className="grid grid-3">
            <div className="field">
              <label htmlFor="p-name">Name</label>
              <input id="p-name" className="input" required value={name} onChange={(e) => setName(e.target.value)} placeholder="Linen shirt" />
            </div>
            <div className="field">
              <label htmlFor="p-cat">Category</label>
              <select id="p-cat" className="select" value={newCategory} onChange={(e) => setNewCategory(e.target.value)}>
                {PRODUCT_CATEGORIES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
              </select>
            </div>
            <div className="field">
              <label htmlFor="p-color">Colour (optional)</label>
              <input id="p-color" className="input" value={color} onChange={(e) => setColor(e.target.value)} placeholder="Ivory" />
            </div>
          </div>
          <div className="field">
            <label htmlFor="p-desc">Description (optional)</label>
            <textarea id="p-desc" className="textarea" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Fabric, pattern, logo notes…" />
          </div>
          <div className="row">
            <button className="btn btn-black" disabled={busy}>{busy ? "Creating…" : "Create product"}</button>
            <span className="muted small">Upload front/back/side photos on the next screen.</span>
          </div>
        </form>
      )}

      <div className="toolbar">
        <input className="search" type="search" placeholder="Search products" aria-label="Search products"
          value={search} onChange={(e) => setSearch(e.target.value)} />
        <select className="select" style={{ width: "auto" }} aria-label="Filter by category"
          value={category} onChange={(e) => setCategory(e.target.value)}>
          <option value="all">All categories</option>
          {PRODUCT_CATEGORIES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
        </select>
      </div>

      {error && <ErrorBox message={error} onRetry={load} />}
      {!products && !error && <Loading label="Loading products…" />}
      {products && visible.length === 0 && (
        <Empty title={search || category !== "all" ? "No products match" : "No products yet"}
          hint="Add a garment or object, then upload reference photos."
          action={!search && category === "all" ? <button className="btn btn-black" onClick={() => setShowForm(true)}>＋ Add product</button> : undefined} />
      )}
      {visible.length > 0 && (
        <div className="grid grid-4">
          {visible.map((p) => (
            <Link key={p.id} href={`/products/${p.id}`} className="entity-card">
              <Thumb src={coverUrl(p)} alt={`${p.name} photo`} />
              <div className="entity-meta">
                <span className="entity-name">{p.name}</span>
                <span className="muted small">{prettyEnum(p.category)}{p.color ? ` · ${p.color}` : ""} · {p.images?.length ?? 0} photo{(p.images?.length ?? 0) === 1 ? "" : "s"}</span>
              </div>
            </Link>
          ))}
        </div>
      )}
    </Shell>
  );
}
