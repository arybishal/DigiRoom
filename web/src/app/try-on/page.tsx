"use client";
import Link from "next/link";
import { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useSearchParams } from "next/navigation";
import { Empty, ErrorBox, Loading, Shell, StatusPill, Thumb, errorMessage } from "@/components/ui";
import {
  TASK_TYPES, TERMINAL_STATUSES, coverUrl, endpoints, prettyEnum, resolveImageUrl,
  type HumanModel, type Job, type Product, type Project, type Provider,
} from "@/lib/api";

const STATUS_PROGRESS: Record<string, number> = {
  queued: 8, validating: 22, running: 45, provider_waiting: 68, processing: 88,
  succeeded: 100, failed: 100, cancelled: 100, expired: 100,
};

function TryOnStudio() {
  const params = useSearchParams();
  const [models, setModels] = useState<HumanModel[] | null>(null);
  const [products, setProducts] = useState<Product[] | null>(null);
  const [providers, setProviders] = useState<Provider[] | null>(null);
  const [projects, setProjects] = useState<Project[]>([]);
  const [error, setError] = useState<string | null>(null);

  const [taskType, setTaskType] = useState<string>("garment_try_on");
  const [modelId, setModelId] = useState(params.get("model") ?? "");
  const [productId, setProductId] = useState(params.get("product") ?? "");
  const [providerSlug, setProviderSlug] = useState("");
  const [providerModelId, setProviderModelId] = useState("");
  const [quality, setQuality] = useState("high");
  const [aspectRatio, setAspectRatio] = useState("3:4");
  const [instruction, setInstruction] = useState("");
  const [projectId, setProjectId] = useState("");

  const [job, setJob] = useState<Job | null>(null);
  const [busy, setBusy] = useState(false);
  const [compare, setCompare] = useState(50);
  const pollRef = useRef<ReturnType<typeof setInterval> | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [m, p, prov, proj] = await Promise.all([
        endpoints.listModels(), endpoints.listProducts(),
        endpoints.listProviders(), endpoints.listProjects().catch(() => []),
      ]);
      setModels(m); setProducts(p); setProviders(prov); setProjects(proj);
      const connected = prov.filter((x) => x.connected && x.enabled);
      if (connected.length > 0) {
        setProviderSlug((prev) => prev || connected[0].slug);
      }
    } catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const provider = useMemo(
    () => providers?.find((p) => p.slug === providerSlug) ?? null, [providers, providerSlug]);
  const providerModels = useMemo(() => {
    if (!provider) return [];
    const matching = provider.models.filter(
      (m) => !m.task_types?.length || m.task_types.includes(taskType));
    return matching.length > 0 ? matching : provider.models;
  }, [provider, taskType]);

  useEffect(() => {
    if (!provider) { setProviderModelId(""); return; }
    const preferred = providerModels.find((m) => m.model_id === provider.default_model_id)
      ?? providerModels[0];
    setProviderModelId(preferred?.model_id ?? "");
  }, [provider, providerModels]);

  const selectedModel = models?.find((m) => m.id === modelId) ?? null;
  const selectedProduct = products?.find((p) => p.id === productId) ?? null;
  const connectedProviders = (providers ?? []).filter((p) => p.connected);
  const needsModel = taskType !== "object_editing";
  const needsProduct = taskType !== "model_editing" && taskType !== "background_editing" && taskType !== "image_enhancement";

  const validation = useMemo(() => {
    const problems: string[] = [];
    if (needsModel && !modelId) problems.push("Select a human model.");
    if (needsModel && selectedModel && (selectedModel.images?.length ?? 0) === 0)
      problems.push("The selected model has no reference photo yet.");
    if (needsProduct && !productId) problems.push("Select a garment or product.");
    if (needsProduct && selectedProduct && (selectedProduct.images?.length ?? 0) === 0)
      problems.push("The selected product has no photo yet.");
    if (!providerSlug) problems.push("Connect and select an AI provider.");
    else if (provider && !provider.connected) problems.push(`${provider.name} is not connected. Add your API key in Providers.`);
    else if (provider && !provider.enabled) problems.push(`${provider.name} is disabled. Enable it in Providers.`);
    if (providerSlug && !providerModelId) problems.push("Select a provider model.");
    return problems;
  }, [needsModel, needsProduct, modelId, productId, selectedModel, selectedProduct, providerSlug, provider, providerModelId]);

  const stopPolling = useCallback(() => {
    if (pollRef.current) { clearInterval(pollRef.current); pollRef.current = null; }
  }, []);
  useEffect(() => stopPolling, [stopPolling]);

  const pollJob = useCallback((jobId: string) => {
    stopPolling();
    pollRef.current = setInterval(async () => {
      try {
        const fresh = await endpoints.getJob(jobId);
        setJob(fresh);
        if (TERMINAL_STATUSES.includes(fresh.status)) stopPolling();
      } catch { /* keep polling; transient network errors are expected */ }
    }, 2500);
  }, [stopPolling]);

  async function generate() {
    if (validation.length > 0) { setError(validation.join(" ")); return; }
    setError(null); setBusy(true); setJob(null);
    try {
      const created = await endpoints.createJob({
        task_type: taskType,
        human_model_id: modelId || null,
        product_id: productId || null,
        provider_slug: providerSlug,
        model_id: providerModelId,
        instruction: instruction.trim() || null,
        quality, aspect_ratio: aspectRatio,
        project_id: projectId || null,
      });
      setJob(created);
      if (!TERMINAL_STATUSES.includes(created.status)) pollJob(created.id);
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function cancel() {
    if (!job) return;
    setBusy(true);
    try { setJob(await endpoints.cancelJob(job.id)); stopPolling(); }
    catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function regenerate() {
    if (!job) return;
    setBusy(true); setError(null);
    try {
      const created = await endpoints.regenerateJob(job.id);
      setJob(created);
      if (!TERMINAL_STATUSES.includes(created.status)) pollJob(created.id);
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function download() {
    const url = resolveImageUrl(job?.result_image_url ?? job?.image_url);
    if (!url) return;
    try {
      const res = await fetch(url);
      if (!res.ok) throw new Error("download failed");
      const blob = await res.blob();
      const objectUrl = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = objectUrl; a.download = `tryon-${job!.id}.jpg`;
      document.body.appendChild(a); a.click(); a.remove();
      URL.revokeObjectURL(objectUrl);
    } catch { window.open(url, "_blank", "noopener"); }
  }

  const loading = !models || !products || !providers;
  const resultUrl = resolveImageUrl(job?.result_image_url ?? job?.image_url);
  const beforeUrl = selectedModel ? coverUrl(selectedModel) : null;

  return (
    <Shell title="Try-On Studio" subtitle="Model + garment, generated with your own provider key.">
      {error && <ErrorBox message={error} onRetry={loading ? load : undefined} />}
      {loading && !error && <Loading label="Loading studio…" />}
      {!loading && (
        <>
          <section className="card stack">
            <div className="field">
              <label htmlFor="task">Task</label>
              <select id="task" className="select" value={taskType} onChange={(e) => setTaskType(e.target.value)}>
                {TASK_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
              </select>
              <span className="muted small">
                Garments use dedicated Virtual Try-On where the provider supports it. Bags, jewelry and
                objects are General Object Editing — results differ by category.
              </span>
            </div>

            <div>
              <div className="micro" style={{ marginBottom: 10 }}>01 · Model</div>
              {(models?.length ?? 0) === 0 ? (
                <Empty title="No models yet" hint="Add a human model with reference photos first."
                  action={<Link href="/models" className="btn btn-black">Add a model</Link>} />
              ) : (
                <div className="pick-grid" role="listbox" aria-label="Select model">
                  {models!.map((m) => (
                    <button key={m.id} type="button" role="option" aria-selected={modelId === m.id}
                      className={modelId === m.id ? "pick selected" : "pick"} onClick={() => setModelId(m.id)}>
                      <Thumb src={coverUrl(m)} alt={`${m.name} reference`} />
                      <div className="pick-meta">{m.name}</div>
                    </button>
                  ))}
                </div>
              )}
            </div>

            <div>
              <div className="micro" style={{ marginBottom: 10 }}>02 · Garment / product</div>
              {(products?.length ?? 0) === 0 ? (
                <Empty title="No products yet" hint="Add a garment or object with reference photos first."
                  action={<Link href="/products" className="btn btn-black">Add a product</Link>} />
              ) : (
                <div className="pick-grid" role="listbox" aria-label="Select product">
                  {products!.map((p) => (
                    <button key={p.id} type="button" role="option" aria-selected={productId === p.id}
                      className={productId === p.id ? "pick selected" : "pick"} onClick={() => setProductId(p.id)}>
                      <Thumb src={coverUrl(p)} alt={`${p.name} photo`} />
                      <div className="pick-meta">{p.name}<div className="muted small">{prettyEnum(p.category)}</div></div>
                    </button>
                  ))}
                </div>
              )}
            </div>

            <div>
              <div className="micro" style={{ marginBottom: 10 }}>03 · Provider &amp; model</div>
              {connectedProviders.length === 0 && (
                <div className="form-error" role="alert" style={{ marginBottom: 12 }}>
                  No AI provider is connected. Generation uses your own API key —{" "}
                  <Link href="/providers" style={{ fontWeight: 700, textDecoration: "underline" }}>connect a provider</Link>{" "}
                  to continue. No result is faked without one.
                </div>
              )}
              <div className="grid grid-2">
                <div className="field">
                  <label htmlFor="provider">Provider</label>
                  <select id="provider" className="select" value={providerSlug}
                    onChange={(e) => setProviderSlug(e.target.value)}>
                    <option value="">Select provider</option>
                    {(providers ?? []).map((p) => (
                      <option key={p.slug} value={p.slug} disabled={!p.connected}>
                        {p.name}{p.connected ? "" : " (not connected)"}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label htmlFor="pmodel">Model</label>
                  <select id="pmodel" className="select" value={providerModelId}
                    onChange={(e) => setProviderModelId(e.target.value)} disabled={!provider}>
                    <option value="">Select model</option>
                    {providerModels.map((m) => (
                      <option key={m.model_id} value={m.model_id}>
                        {m.display_name}{m.lifecycle ? ` · ${prettyEnum(m.lifecycle)}` : ""}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
            </div>

            <div className="grid grid-3">
              <div className="field">
                <label htmlFor="quality">Quality</label>
                <select id="quality" className="select" value={quality} onChange={(e) => setQuality(e.target.value)}>
                  <option value="standard">Standard</option>
                  <option value="high">High</option>
                  <option value="max">Max</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="ratio">Aspect ratio</label>
                <select id="ratio" className="select" value={aspectRatio} onChange={(e) => setAspectRatio(e.target.value)}>
                  {["3:4", "4:5", "1:1", "9:16", "16:9"].map((r) => <option key={r} value={r}>{r}</option>)}
                </select>
              </div>
              <div className="field">
                <label htmlFor="project">Project (optional)</label>
                <select id="project" className="select" value={projectId} onChange={(e) => setProjectId(e.target.value)}>
                  <option value="">No project</option>
                  {projects.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
                </select>
              </div>
            </div>

            <div className="field">
              <label htmlFor="instruction">Instruction (optional)</label>
              <input id="instruction" className="input" value={instruction}
                onChange={(e) => setInstruction(e.target.value)}
                placeholder="Studio light, plain backdrop" maxLength={500} />
            </div>

            {validation.length > 0 && (
              <ul className="muted small" style={{ paddingLeft: 18 }}>
                {validation.map((v) => <li key={v}>{v}</li>)}
              </ul>
            )}
            <div className="row">
              <button className="btn btn-black" disabled={busy || validation.length > 0} onClick={generate}>
                {busy ? "Submitting…" : "Generate"}
              </button>
              <span className="muted small">Estimated cost is recorded on the job; token/compute-billed providers are estimates, not exact charges.</span>
            </div>
          </section>

          {job && (
            <section className="card stack" aria-live="polite">
              <div className="row" style={{ justifyContent: "space-between" }}>
                <span className="entity-name">Generation</span>
                <StatusPill status={job.status} />
              </div>
              {!TERMINAL_STATUSES.includes(job.status) && (
                <>
                  <div className="progress-track" role="progressbar"
                    aria-valuenow={STATUS_PROGRESS[job.status]} aria-valuemin={0} aria-valuemax={100}>
                    <div className="progress-fill" style={{ width: `${STATUS_PROGRESS[job.status]}%` }} />
                  </div>
                  <p className="muted">
                    {job.progress_stage ? prettyEnum(job.progress_stage) : prettyEnum(job.status)} — you can
                    leave this page; the job continues and appears in your Gallery.
                  </p>
                  <div><button className="btn btn-soft" disabled={busy} onClick={cancel}>Cancel generation</button></div>
                </>
              )}
              {job.status === "failed" && (
                <div className="form-error" role="alert">
                  Generation failed{job.error_code ? ` (${job.error_code})` : ""}: {job.error_message ?? "The provider could not complete this job."}
                </div>
              )}
              {(job.status === "cancelled" || job.status === "expired") && (
                <p className="muted">This generation was {job.status}. You can generate again with the same selections.</p>
              )}
              {job.status === "succeeded" && resultUrl && (
                <>
                  {beforeUrl ? (
                    <div className="compare">
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img src={beforeUrl} alt="Original model reference" />
                      <div className="after" style={{ clipPath: `inset(0 0 0 ${compare}%)` }}>
                        {/* eslint-disable-next-line @next/next/no-img-element */}
                        <img src={resultUrl} alt="Generated try-on result" />
                      </div>
                      <span className="tag" style={{ left: 12 }}>BEFORE</span>
                      <span className="tag" style={{ right: 12 }}>AFTER</span>
                      <div className="bar" style={{ left: `${compare}%` }} />
                      <input type="range" min={0} max={100} value={compare}
                        aria-label="Compare before and after"
                        onChange={(e) => setCompare(Number(e.target.value))} />
                    </div>
                  ) : (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img className="result-img" src={resultUrl} alt="Generated try-on result" />
                  )}
                  <div className="kv">
                    <div><div className="k">Provider</div><div className="v">{prettyEnum(job.provider_slug)}</div></div>
                    <div><div className="k">Model</div><div className="v">{job.model_id}</div></div>
                    <div><div className="k">Quality · Ratio</div><div className="v">{prettyEnum(job.quality)} · {job.aspect_ratio ?? "—"}</div></div>
                    <div><div className="k">{job.cost_is_estimate ? "Estimated cost" : "Cost"}</div>
                      <div className="v">{job.estimated_cost_usd != null ? `$${Number(job.estimated_cost_usd).toFixed(4)}` : "—"}</div></div>
                  </div>
                  <div className="row">
                    <button className="btn btn-black" onClick={download}>Download result</button>
                    <button className="btn btn-line" disabled={busy} onClick={regenerate}>Regenerate</button>
                    <Link href="/gallery" className="btn btn-ghost">Open gallery</Link>
                  </div>
                  <p className="muted small">Identity and garment fidelity depend on the provider and inputs — check the result before commercial use.</p>
                </>
              )}
              {job.status === "succeeded" && !resultUrl && (
                <p className="muted">Generation succeeded but no result image URL was returned. Check the Gallery or regenerate.</p>
              )}
            </section>
          )}
        </>
      )}
    </Shell>
  );
}

export default function TryOnPage() {
  return (
    <Suspense fallback={<div className="center-screen"><p className="muted">Loading studio…</p></div>}>
      <TryOnStudio />
    </Suspense>
  );
}
