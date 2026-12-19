"use client";
import Link from "next/link";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Empty, ErrorBox, Loading, Shell, errorMessage } from "@/components/ui";
import { endpoints, formatDate, type Project } from "@/lib/api";

export default function ProjectsPage() {
  const [projects, setProjects] = useState<Project[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try { setProjects(await endpoints.listProjects()); }
    catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  async function create(e: FormEvent) {
    e.preventDefault(); setBusy(true); setNotice(null);
    try {
      await endpoints.createProject(name.trim(), description.trim() || undefined);
      setName(""); setDescription(""); setNotice("Project created.");
      await load();
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function remove(project: Project) {
    if (!window.confirm(`Delete project “${project.name}”? Generations in it are kept in your gallery.`)) return;
    setBusy(true);
    try { await endpoints.deleteProject(project.id); setNotice("Project deleted."); await load(); }
    catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  return (
    <Shell title="Projects" subtitle="Group generations into catalogues and collections.">
      <form className="card stack" onSubmit={create}>
        <div className="entity-name">New project</div>
        <div className="grid grid-2">
          <div className="field">
            <label htmlFor="name">Name</label>
            <input id="name" className="input" required value={name}
              onChange={(e) => setName(e.target.value)} placeholder="Spring catalogue" />
          </div>
          <div className="field">
            <label htmlFor="desc">Description (optional)</label>
            <input id="desc" className="input" value={description}
              onChange={(e) => setDescription(e.target.value)} placeholder="What is this collection for?" />
          </div>
        </div>
        <div><button className="btn btn-black" disabled={busy}>{busy ? "Creating…" : "Create project"}</button></div>
      </form>

      {notice && <div className="form-ok" role="status">{notice}</div>}
      {error && <ErrorBox message={error} onRetry={load} />}
      {!projects && !error && <Loading label="Loading projects…" />}
      {projects && projects.length === 0 && (
        <Empty title="No projects yet" hint="Create one above, then choose it when generating in the Try-On Studio." />
      )}
      {projects && projects.length > 0 && (
        <div className="card" style={{ paddingTop: 6, paddingBottom: 6 }}>
          <div className="list" style={{ borderTop: "none" }}>
            {projects.map((p) => (
              <div key={p.id} className="li">
                <div className="grow">
                  <div className="entity-name">{p.name}</div>
                  <div className="muted small">
                    {p.description ? `${p.description} · ` : ""}{formatDate(p.created_at)}
                  </div>
                </div>
                <Link href="/gallery" className="btn btn-line btn-small">View in gallery</Link>
                <Link href="/try-on" className="btn btn-soft btn-small">New try-on</Link>
                <button className="btn btn-danger btn-small" disabled={busy} onClick={() => remove(p)}>Delete</button>
              </div>
            ))}
          </div>
        </div>
      )}
    </Shell>
  );
}
