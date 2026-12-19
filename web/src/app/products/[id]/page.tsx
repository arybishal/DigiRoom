"use client";
import Link from "next/link";
import { use, useCallback, useEffect, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { Empty, ErrorBox, Loading, Shell, Thumb, errorMessage } from "@/components/ui";
import { PRODUCT_CATEGORIES, PRODUCT_IMAGE_KINDS, endpoints, prettyEnum, resolveImageUrl, type Product } from "@/lib/api";

export default function ProductDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const router = useRouter();
  const [product, setProduct] = useState<Product | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [category, setCategory] = useState("other");
  const [color, setColor] = useState("");
  const [description, setDescription] = useState("");
  const [kind, setKind] = useState<string>("front");
  const [file, setFile] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const p = await endpoints.getProduct(id);
      setProduct(p); setName(p.name); setCategory(p.category);
      setColor(p.color ?? ""); setDescription(p.description ?? "");
    } catch (err) { setError(errorMessage(err)); }
  }, [id]);
  useEffect(() => { void load(); }, [load]);

  async function save(e: FormEvent) {
    e.preventDefault(); setBusy(true); setNotice(null);
    try {
      const p = await endpoints.updateProduct(id, { name: name.trim(), category, color: color.trim(), description: description.trim() });
      setProduct(p); setNotice("Product details saved.");
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function upload(e: FormEvent) {
    e.preventDefault();
    if (!file) { setError("Choose a photo to upload first."); return; }
    setBusy(true); setNotice(null);
    try {
      await endpoints.uploadProductImage(id, file, kind);
      setFile(null); setNotice("Product photo uploaded.");
      await load();
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function removeImage(imageId: string) {
    if (!window.confirm("Delete this product photo?")) return;
    setBusy(true);
    try { await endpoints.deleteProductImage(id, imageId); await load(); }
    catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function removeProduct() {
    if (!window.confirm(`Delete product “${product?.name}” and all its photos? This cannot be undone.`)) return;
    setBusy(true);
    try { await endpoints.deleteProduct(id); router.replace("/products"); }
    catch (err) { setError(errorMessage(err)); setBusy(false); }
  }

  return (
    <Shell title={product?.name ?? "Product"} subtitle="Reference photographs and details."
      actions={<Link href="/products" className="btn btn-line">← All products</Link>}>
      {error && <ErrorBox message={error} onRetry={load} />}
      {notice && <div className="form-ok" role="status">{notice}</div>}
      {!product && !error && <Loading label="Loading product…" />}
      {product && (
        <>
          <section>
            <div className="section-head"><span className="t">Reference photos</span>
              <Link href={`/try-on?product=${product.id}`} className="a">Use in try-on →</Link></div>
            {(product.images?.length ?? 0) === 0 ? (
              <Empty title="No product photos yet" hint="Upload a clear front photo on a plain background for the best results." />
            ) : (
              <div className="grid grid-4">
                {product.images!.map((img) => (
                  <article key={img.id} className="entity-card">
                    <Thumb src={resolveImageUrl(img.image_url ?? img.url)} alt={`${product.name} ${prettyEnum(img.kind)} photo`} />
                    <div className="entity-meta">
                      <span className="entity-name">{prettyEnum(img.kind)}</span>
                      <button className="btn btn-danger btn-small" disabled={busy} onClick={() => removeImage(img.id)}>Delete photo</button>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>

          <form className="card stack" onSubmit={upload}>
            <div className="entity-name">Upload product photo</div>
            <div className="grid grid-2">
              <div className="field">
                <label htmlFor="kind">View</label>
                <select id="kind" className="select" value={kind} onChange={(e) => setKind(e.target.value)}>
                  {PRODUCT_IMAGE_KINDS.map((k) => <option key={k} value={k}>{prettyEnum(k)}</option>)}
                </select>
              </div>
              <div className="field">
                <label htmlFor="file">Photo</label>
                <input id="file" className="input" type="file" accept="image/*"
                  onChange={(e) => setFile(e.target.files?.[0] ?? null)} />
              </div>
            </div>
            <div><button className="btn btn-black" disabled={busy || !file}>{busy ? "Uploading…" : "Upload photo"}</button></div>
          </form>

          <form className="card stack" onSubmit={save}>
            <div className="entity-name">Details</div>
            <div className="grid grid-3">
              <div className="field">
                <label htmlFor="name">Name</label>
                <input id="name" className="input" required value={name} onChange={(e) => setName(e.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="cat">Category</label>
                <select id="cat" className="select" value={category} onChange={(e) => setCategory(e.target.value)}>
                  {PRODUCT_CATEGORIES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
                </select>
              </div>
              <div className="field">
                <label htmlFor="color">Colour</label>
                <input id="color" className="input" value={color} onChange={(e) => setColor(e.target.value)} />
              </div>
            </div>
            <div className="field">
              <label htmlFor="desc">Description</label>
              <textarea id="desc" className="textarea" value={description} onChange={(e) => setDescription(e.target.value)} />
            </div>
            <div className="row">
              <button className="btn btn-black" disabled={busy}>{busy ? "Saving…" : "Save details"}</button>
              <button type="button" className="btn btn-danger" disabled={busy} onClick={removeProduct}>Delete product</button>
            </div>
          </form>
        </>
      )}
    </Shell>
  );
}
