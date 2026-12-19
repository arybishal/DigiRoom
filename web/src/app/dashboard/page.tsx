"use client";
import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { Empty, ErrorBox, Loading, Shell, StatusPill, Thumb, errorMessage } from "@/components/ui";
import { endpoints, formatDate, prettyEnum, resolveImageUrl, type HomeData } from "@/lib/api";
import { useAuth } from "@/lib/auth";

export default function DashboardPage() {
  const { user } = useAuth();
  const [data, setData] = useState<HomeData | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try { setData(await endpoints.home()); }
    catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const firstName = (user?.display_name || "").trim().split(" ")[0];
  return (
    <Shell title={firstName ? `Hello, ${firstName}` : "Studio"}
      subtitle="What are we fitting today?"
      actions={<Link href="/try-on" className="btn btn-black">＋ New try-on</Link>}>
      {error && <ErrorBox message={error} onRetry={load} />}
      {!data && !error && <Loading label="Loading your studio…" />}
      {data && (
        <>
          <div className="stat-row" role="group" aria-label="Studio statistics">
            <div className="stat"><div className="n">{data.stats.generations}</div><div className="l">Generations</div></div>
            <div className="stat"><div className="n">{data.stats.models}</div><div className="l">Models</div></div>
            <div className="stat"><div className="n">{data.stats.products}</div><div className="l">Products</div></div>
          </div>

          <section>
            <div className="section-head">
              <span className="t">Recent generations</span>
              <Link href="/gallery" className="a">See all</Link>
            </div>
            {data.recent_jobs.length === 0 ? (
              <Empty title="No generations yet"
                hint="Add a model and a garment, connect a provider, and create your first try-on."
                action={<Link href="/try-on" className="btn btn-black">Start a try-on</Link>} />
            ) : (
              <div className="grid grid-4">
                {data.recent_jobs.slice(0, 8).map((job) => (
                  <article key={job.id} className="entity-card">
                    <Thumb src={resolveImageUrl(job.result_image_url ?? job.image_url)} alt={`${prettyEnum(job.task_type)} result`} />
                    <div className="entity-meta">
                      <div className="row" style={{ justifyContent: "space-between" }}>
                        <span className="entity-name">{prettyEnum(job.task_type)}</span>
                        <StatusPill status={job.status} />
                      </div>
                      <span className="muted small">{prettyEnum(job.provider_slug)} · {formatDate(job.created_at)}</span>
                      {job.status === "failed" && job.error_message && (
                        <span className="small" style={{ color: "var(--danger)" }}>{job.error_message}</span>
                      )}
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>

          <section>
            <div className="section-head">
              <span className="t">Connected providers</span>
              <Link href="/providers" className="a">Manage</Link>
            </div>
            <div className="chips">
              {data.providers.filter((p) => p.connected).map((p) => (
                <span key={p.slug} className="chip on"><span className="dot-live" /> {p.name}</span>
              ))}
              <Link href="/providers" className="chip">＋ Add provider</Link>
            </div>
            {data.providers.every((p) => !p.connected) && (
              <p className="muted" style={{ marginTop: 12 }}>
                No provider connected yet. Generation uses your own API keys — connect one to get started.
              </p>
            )}
          </section>

          <section className="grid grid-3">
            <Link href="/models" className="card"><div className="micro">Library</div><p className="entity-name" style={{ marginTop: 8 }}>Model Studio</p><p className="muted small" style={{ marginTop: 4 }}>Manage human model references.</p></Link>
            <Link href="/products" className="card"><div className="micro">Library</div><p className="entity-name" style={{ marginTop: 8 }}>Product Studio</p><p className="muted small" style={{ marginTop: 4 }}>Garments, shoes, bags and objects.</p></Link>
            <Link href="/projects" className="card"><div className="micro">Organise</div><p className="entity-name" style={{ marginTop: 8 }}>Projects</p><p className="muted small" style={{ marginTop: 4 }}>Group generations into collections.</p></Link>
          </section>
        </>
      )}
    </Shell>
  );
}
