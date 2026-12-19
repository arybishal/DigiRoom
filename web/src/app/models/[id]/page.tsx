"use client";
import Link from "next/link";
import { use, useCallback, useEffect, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { Empty, ErrorBox, Loading, Shell, Thumb, errorMessage } from "@/components/ui";
import { MODEL_IMAGE_KINDS, endpoints, prettyEnum, resolveImageUrl, type HumanModel } from "@/lib/api";

export default function ModelDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const router = useRouter();
  const [model, setModel] = useState<HumanModel | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [gender, setGender] = useState("");
  const [kind, setKind] = useState<string>("full_body");
  const [file, setFile] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const m = await endpoints.getModel(id);
      setModel(m); setName(m.name); setDescription(m.description ?? ""); setGender(m.gender ?? "");
    } catch (err) { setError(errorMessage(err)); }
  }, [id]);
  useEffect(() => { void load(); }, [load]);

  async function save(e: FormEvent) {
    e.preventDefault(); setBusy(true); setNotice(null);
    try {
      const m = await endpoints.updateModel(id, { name: name.trim(), description: description.trim(), gender: gender || undefined });
      setModel(m); setNotice("Model details saved.");
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function upload(e: FormEvent) {
    e.preventDefault();
    if (!file) { setError("Choose a photo to upload first."); return; }
    setBusy(true); setNotice(null);
    try {
      await endpoints.uploadModelImage(id, file, kind);
      setFile(null); setNotice("Reference photo uploaded.");
      await load();
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function removeImage(imageId: string) {
    if (!window.confirm("Delete this reference photo?")) return;
    setBusy(true);
    try { await endpoints.deleteModelImage(id, imageId); await load(); }
    catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function removeModel() {
    if (!window.confirm(`Delete model “${model?.name}” and all reference photos? This cannot be undone.`)) return;
    setBusy(true);
    try { await endpoints.deleteModel(id); router.replace("/models"); }
    catch (err) { setError(errorMessage(err)); setBusy(false); }
  }

  return (
    <Shell title={model?.name ?? "Model"} subtitle="Reference photographs and details."
      actions={<Link href="/models" className="btn btn-line">← All models</Link>}>
      {error && <ErrorBox message={error} onRetry={load} />}
      {notice && <div className="form-ok" role="status">{notice}</div>}
      {!model && !error && <Loading label="Loading model…" />}
      {model && (
        <>
          <section>
            <div className="section-head"><span className="t">Reference photos</span>
              <Link href={`/try-on?model=${model.id}`} className="a">Use in try-on →</Link></div>
            {(model.images?.length ?? 0) === 0 ? (
              <Empty title="No reference photos yet" hint="Upload a clear full-body photo for the best try-on results." />
            ) : (
              <div className="grid grid-4">
                {model.images!.map((img) => (
                  <article key={img.id} className="entity-card">
                    <Thumb src={resolveImageUrl(img.image_url ?? img.url)} alt={`${model.name} ${prettyEnum(img.kind)} reference`} tall />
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
            <div className="entity-name">Upload reference photo</div>
            <div className="grid grid-2">
              <div className="field">
                <label htmlFor="kind">Photo type</label>
                <select id="kind" className="select" value={kind} onChange={(e) => setKind(e.target.value)}>
                  {MODEL_IMAGE_KINDS.map((k) => <option key={k} value={k}>{prettyEnum(k)}</option>)}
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
            <div className="grid grid-2">
              <div className="field">
                <label htmlFor="name">Name</label>
                <input id="name" className="input" required value={name} onChange={(e) => setName(e.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="gender">Gender</label>
                <select id="gender" className="select" value={gender} onChange={(e) => setGender(e.target.value)}>
                  <option value="">Not specified</option>
                  <option value="female">Female</option>
                  <option value="male">Male</option>
                  <option value="other">Other</option>
                </select>
              </div>
            </div>
            <div className="field">
              <label htmlFor="desc">Description</label>
              <textarea id="desc" className="textarea" value={description} onChange={(e) => setDescription(e.target.value)} />
            </div>
            <div className="row">
              <button className="btn btn-black" disabled={busy}>{busy ? "Saving…" : "Save details"}</button>
              <button type="button" className="btn btn-danger" disabled={busy} onClick={removeModel}>Delete model</button>
            </div>
          </form>
        </>
      )}
    </Shell>
  );
}
