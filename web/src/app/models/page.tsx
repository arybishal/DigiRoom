"use client";
import Link from "next/link";
import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { Empty, ErrorBox, Loading, Shell, Thumb, errorMessage } from "@/components/ui";
import { coverUrl, endpoints, prettyEnum, type HumanModel } from "@/lib/api";

export default function ModelsPage() {
  const router = useRouter();
  const [models, setModels] = useState<HumanModel[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [showForm, setShowForm] = useState(false);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [gender, setGender] = useState("");
  const [consent, setConsent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try { setModels(await endpoints.listModels()); }
    catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const visible = useMemo(
    () => (models ?? []).filter((m) => m.name.toLowerCase().includes(search.trim().toLowerCase())),
    [models, search],
  );

  async function create(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!consent) { setFormError("Please confirm you have the model's consent to use these photos."); return; }
    setBusy(true);
    try {
      const created = await endpoints.createModel({
        name: name.trim(), description: description.trim() || undefined,
        gender: gender || undefined, consent_confirmed: true,
      });
      router.push(`/models/${created.id}`);
    } catch (err) { setFormError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  return (
    <Shell title="Models" subtitle="Human reference photographs, private to your account."
      actions={<button className="btn btn-black" onClick={() => setShowForm((v) => !v)}>{showForm ? "Close" : "＋ Add model"}</button>}>
      {showForm && (
        <form className="card stack" onSubmit={create}>
          <div className="entity-name">New model</div>
          {formError && <div className="form-error" role="alert">{formError}</div>}
          <div className="grid grid-2">
            <div className="field">
              <label htmlFor="m-name">Name</label>
              <input id="m-name" className="input" required value={name} onChange={(e) => setName(e.target.value)} placeholder="Model name" />
            </div>
            <div className="field">
              <label htmlFor="m-gender">Gender (optional)</label>
              <select id="m-gender" className="select" value={gender} onChange={(e) => setGender(e.target.value)}>
                <option value="">Not specified</option>
                <option value="female">Female</option>
                <option value="male">Male</option>
                <option value="other">Other</option>
              </select>
            </div>
          </div>
          <div className="field">
            <label htmlFor="m-desc">Description (optional)</label>
            <textarea id="m-desc" className="textarea" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Notes about this model" />
          </div>
          <label className="check-row">
            <input type="checkbox" checked={consent} onChange={(e) => setConsent(e.target.checked)} />
            <span>I confirm this is an adult and I have their consent (or it is me) to use these photographs for virtual try-on generation.</span>
          </label>
          <div className="row">
            <button className="btn btn-black" disabled={busy}>{busy ? "Creating…" : "Create model"}</button>
            <span className="muted small">You can upload reference photos on the next screen.</span>
          </div>
        </form>
      )}

      <div className="toolbar">
        <input className="search" type="search" placeholder="Search models" aria-label="Search models"
          value={search} onChange={(e) => setSearch(e.target.value)} />
      </div>

      {error && <ErrorBox message={error} onRetry={load} />}
      {!models && !error && <Loading label="Loading models…" />}
      {models && visible.length === 0 && (
        <Empty title={search ? "No models match your search" : "No models yet"}
          hint="Add a model, then upload full-body, half-body or portrait references."
          action={!search ? <button className="btn btn-black" onClick={() => setShowForm(true)}>＋ Add model</button> : undefined} />
      )}
      {visible.length > 0 && (
        <div className="grid grid-4">
          {visible.map((m) => (
            <Link key={m.id} href={`/models/${m.id}`} className="entity-card">
              <Thumb src={coverUrl(m)} alt={`${m.name} reference photo`} tall />
              <div className="entity-meta">
                <span className="entity-name">{m.name}</span>
                <span className="muted small">
                  {m.gender ? `${prettyEnum(m.gender)} · ` : ""}{m.images?.length ?? 0} reference{(m.images?.length ?? 0) === 1 ? "" : "s"}
                </span>
              </div>
            </Link>
          ))}
        </div>
      )}
    </Shell>
  );
}
