"use client";
import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import { Empty, ErrorBox, Loading, Shell, StatusPill, Thumb, errorMessage } from "@/components/ui";
import {
  TASK_TYPES, endpoints, formatDate, prettyEnum, resolveImageUrl,
  type Job, type Project,
} from "@/lib/api";

export default function GalleryPage() {
  const [jobs, setJobs] = useState<Job[] | null>(null);
  const [projects, setProjects] = useState<Project[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("all");
  const [task, setTask] = useState("all");
  const [projectId, setProjectId] = useState("all");
  const [busyId, setBusyId] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [g, p] = await Promise.all([
        endpoints.gallery(), endpoints.listProjects().catch(() => []),
      ]);
      setJobs(g); setProjects(p);
    } catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const visible = useMemo(() => (jobs ?? []).filter((j) => {
    const q = search.trim().toLowerCase();
    return (status === "all" || j.status === status)
      && (task === "all" || j.task_type === task)
      && (projectId === "all" || j.project_id === projectId)
      && (!q || [j.provider_slug, j.model_id, j.task_type, j.instruction ?? ""]
        .join(" ").toLowerCase().includes(q));
  }), [jobs, search, status, task, projectId]);

  async function regenerate(job: Job) {
    setBusyId(job.id); setNotice(null);
    try {
      await endpoints.regenerateJob(job.id);
      setNotice("Regeneration submitted. Refresh in a moment to see the new job.");
      await load();
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusyId(null); }
  }

  return (
    <Shell title="Gallery" subtitle="Every generation, with its model, product, provider and cost metadata."
      actions={<Link href="/try-on" className="btn btn-black">＋ New try-on</Link>}>
      <div className="toolbar">
        <input className="search" type="search" placeholder="Search provider, model, instruction…"
          aria-label="Search gallery" value={search} onChange={(e) => setSearch(e.target.value)} />
        <select className="select" style={{ width: "auto" }} aria-label="Filter by status"
          value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="all">All statuses</option>
          {["queued","validating","running","provider_waiting","processing","succeeded","failed","cancelled","expired"]
            .map((s) => <option key={s} value={s}>{prettyEnum(s)}</option>)}
        </select>
        <select className="select" style={{ width: "auto" }} aria-label="Filter by task"
          value={task} onChange={(e) => setTask(e.target.value)}>
          <option value="all">All tasks</option>
          {TASK_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
        </select>
        <select className="select" style={{ width: "auto" }} aria-label="Filter by project"
          value={projectId} onChange={(e) => setProjectId(e.target.value)}>
          <option value="all">All projects</option>
          {projects.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
        </select>
      </div>

      {notice && <div className="form-ok" role="status">{notice}</div>}
      {error && <ErrorBox message={error} onRetry={load} />}
      {!jobs && !error && <Loading label="Loading gallery…" />}
      {jobs && visible.length === 0 && (
        <Empty title={jobs.length === 0 ? "No generations yet" : "Nothing matches these filters"}
          hint={jobs.length === 0 ? "Your generated results will appear here." : "Try a different search or filter."}
          action={jobs.length === 0 ? <Link href="/try-on" className="btn btn-black">Start a try-on</Link> : undefined} />
      )}
      {visible.length > 0 && (
        <div className="grid grid-gallery">
          {visible.map((job) => {
            const url = resolveImageUrl(job.result_image_url ?? job.image_url);
            return (
              <article key={job.id} className="entity-card">
                <Thumb src={url} alt={`${prettyEnum(job.task_type)} result`} tall />
                <div className="entity-meta">
                  <div className="row" style={{ justifyContent: "space-between" }}>
                    <span className="entity-name">{prettyEnum(job.task_type)}</span>
                    <StatusPill status={job.status} />
                  </div>
                  <span className="muted small">{prettyEnum(job.provider_slug)} · {job.model_id}</span>
                  <span className="muted small">{formatDate(job.created_at)}
                    {job.estimated_cost_usd != null
                      ? ` · ${job.cost_is_estimate ? "est. " : ""}$${Number(job.estimated_cost_usd).toFixed(4)}` : ""}</span>
                  {job.status === "failed" && job.error_message && (
                    <span className="small" style={{ color: "var(--danger)" }}>{job.error_message}</span>
                  )}
                  <div className="row" style={{ marginTop: 6 }}>
                    {url && <a className="btn btn-line btn-small" href={url} target="_blank" rel="noopener noreferrer">Open</a>}
                    <button className="btn btn-soft btn-small" disabled={busyId === job.id}
                      onClick={() => regenerate(job)}>
                      {busyId === job.id ? "Submitting…" : "Regenerate"}
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </Shell>
  );
}
