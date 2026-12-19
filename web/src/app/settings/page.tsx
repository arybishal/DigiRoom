"use client";
import Link from "next/link";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { ErrorBox, Loading, Shell, errorMessage } from "@/components/ui";
import { endpoints, prettyEnum } from "@/lib/api";
import { useAuth } from "@/lib/auth";

type Prefs = Record<string, unknown>;

function PrefField({ name, value, onChange }: {
  name: string; value: unknown; onChange: (v: unknown) => void;
}) {
  const label = prettyEnum(name);
  if (typeof value === "boolean") {
    return (
      <div className="li" style={{ padding: "12px 0" }}>
        <div className="grow"><div className="entity-name">{label}</div></div>
        <button type="button" role="switch" aria-checked={value} aria-label={label}
          className={value ? "switch on" : "switch"} onClick={() => onChange(!value)} />
      </div>
    );
  }
  if (name.includes("quality")) {
    return (
      <div className="field"><label htmlFor={`pref-${name}`}>{label}</label>
        <select id={`pref-${name}`} className="select" value={String(value ?? "high")}
          onChange={(e) => onChange(e.target.value)}>
          <option value="standard">Standard</option><option value="high">High</option><option value="max">Max</option>
        </select></div>
    );
  }
  if (name.includes("aspect")) {
    return (
      <div className="field"><label htmlFor={`pref-${name}`}>{label}</label>
        <select id={`pref-${name}`} className="select" value={String(value ?? "3:4")}
          onChange={(e) => onChange(e.target.value)}>
          {["3:4", "4:5", "1:1", "9:16", "16:9"].map((r) => <option key={r} value={r}>{r}</option>)}
        </select></div>
    );
  }
  return (
    <div className="field"><label htmlFor={`pref-${name}`}>{label}</label>
      <input id={`pref-${name}`} className="input"
        type={typeof value === "number" ? "number" : "text"}
        value={value == null ? "" : String(value)}
        onChange={(e) => onChange(typeof value === "number" ? Number(e.target.value) : e.target.value)} /></div>
  );
}

export default function SettingsPage() {
  const { user, logout } = useAuth();
  const router = useRouter();
  const [prefs, setPrefs] = useState<Prefs | null>(null);
  const [usage, setUsage] = useState<Record<string, unknown> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [p, u] = await Promise.all([
        endpoints.getPreferences().catch(() => ({})),
        endpoints.usage().catch(() => null),
      ]);
      setPrefs(p); setUsage(u);
    } catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  async function savePrefs(e: FormEvent) {
    e.preventDefault();
    if (!prefs) return;
    setBusy(true); setNotice(null);
    try {
      setPrefs(await endpoints.patchPreferences(prefs));
      setNotice("Preferences saved.");
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  async function deleteAccount() {
    if (!window.confirm("Delete your account? Models, products, results and stored provider keys will be removed. This cannot be undone.")) return;
    if (!window.confirm("Are you absolutely sure?")) return;
    setBusy(true);
    try {
      await endpoints.deleteMe();
      logout();
      router.replace("/register");
    } catch (err) { setError(errorMessage(err)); setBusy(false); }
  }

  const usageEntries = usage
    ? Object.entries(usage).filter(([, v]) => ["string", "number", "boolean"].includes(typeof v))
    : [];
  const prefEntries = prefs ? Object.entries(prefs) : [];

  return (
    <Shell title="Settings" subtitle="Account, generation defaults, usage and privacy.">
      {notice && <div className="form-ok" role="status">{notice}</div>}
      {error && <ErrorBox message={error} onRetry={load} />}

      <section className="card stack">
        <div className="entity-name">Account</div>
        <div className="kv">
          <div><div className="k">Name</div><div className="v">{user?.display_name}</div></div>
          <div><div className="k">Email</div><div className="v">{user?.email}</div></div>
        </div>
        <div className="row">
          <Link href="/providers" className="btn btn-line">AI providers</Link>
          <button className="btn btn-soft" onClick={() => { logout(); router.replace("/login"); }}>Log out</button>
        </div>
      </section>

      <section className="card stack">
        <div className="entity-name">Usage</div>
        {!usage && <p className="muted">Usage data is not available yet.</p>}
        {usage && usageEntries.length === 0 && <p className="muted">No usage recorded yet. Generate a try-on to see usage here.</p>}
        {usageEntries.length > 0 && (
          <div className="kv">
            {usageEntries.map(([k, v]) => (
              <div key={k}><div className="k">{prettyEnum(k)}</div>
                <div className="v">{typeof v === "number" && k.toLowerCase().includes("cost") ? `$${v.toFixed(4)}` : String(v)}</div></div>
            ))}
          </div>
        )}
        <p className="muted small">Estimated costs are labelled as estimates; confirmed provider charges may differ for token/compute-billed providers.</p>
      </section>

      <form className="card stack" onSubmit={savePrefs}>
        <div className="entity-name">Generation &amp; storage preferences</div>
        {!prefs && !error && <Loading label="Loading preferences…" />}
        {prefs && prefEntries.length === 0 && (
          <p className="muted">The backend returned no preference fields. Defaults from the Try-On Studio apply.</p>
        )}
        {prefEntries.length > 0 && (
          <div className="grid grid-2">
            {prefEntries.map(([k, v]) => (
              <PrefField key={k} name={k} value={v}
                onChange={(next) => setPrefs((prev) => ({ ...(prev ?? {}), [k]: next }))} />
            ))}
          </div>
        )}
        {prefEntries.length > 0 && (
          <div><button className="btn btn-black" disabled={busy}>{busy ? "Saving…" : "Save preferences"}</button></div>
        )}
      </form>

      <section className="card stack">
        <div className="entity-name">Privacy</div>
        <p className="muted">
          Human reference photos are private to your account. Provider API keys are encrypted on the
          server and never shown again. Deleting your account removes models, products, results and
          stored provider keys.
        </p>
        <div>
          <button className="btn btn-danger" disabled={busy} onClick={deleteAccount}>Delete my account</button>
        </div>
      </section>
    </Shell>
  );
}
