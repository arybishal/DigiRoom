"use client";
import { useCallback, useEffect, useState } from "react";
import { Empty, ErrorBox, Loading, Shell, errorMessage } from "@/components/ui";
import { endpoints, prettyEnum, type Provider } from "@/lib/api";

function ProviderCard({ provider, onChanged }: { provider: Provider; onChanged: () => Promise<void> }) {
  const [apiKey, setApiKey] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function run(fn: () => Promise<string>) {
    setBusy(true); setError(null); setMessage(null);
    try { setMessage(await fn()); await onChanged(); }
    catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  return (
    <article className="card stack">
      <div className="li" style={{ borderBottom: "none", padding: 0 }}>
        <div className="badge" aria-hidden>{provider.name.charAt(0).toUpperCase()}</div>
        <div className="grow">
          <div className="entity-name">{provider.name}</div>
          <div className="muted small">
            {provider.connected
              ? <><span className="dot-live" /> Connected{provider.key_last4 ? ` · Key ••••${provider.key_last4}` : ""}</>
              : "Not connected"}
          </div>
          {provider.description && <div className="muted small" style={{ marginTop: 4 }}>{provider.description}</div>}
        </div>
        <button type="button" role="switch" aria-checked={provider.enabled}
          aria-label={`${provider.name} enabled`}
          className={provider.enabled ? "switch on" : "switch"} disabled={busy || !provider.connected}
          onClick={() => run(async () => {
            await endpoints.setProviderEnabled(provider.slug, !provider.enabled);
            return provider.enabled ? `${provider.name} disabled.` : `${provider.name} enabled.`;
          })} />
      </div>

      {message && <div className="form-ok" role="status">{message}</div>}
      {error && <div className="form-error" role="alert">{error}</div>}

      <div className="field">
        <label htmlFor={`key-${provider.slug}`}>{provider.connected ? "Replace API key" : "API key"}</label>
        <div className="row">
          <input id={`key-${provider.slug}`} className="input" style={{ flex: 1, minWidth: 220 }}
            type="password" autoComplete="off" value={apiKey}
            onChange={(e) => setApiKey(e.target.value)} placeholder="Paste your provider API key" />
          <button className="btn btn-black" disabled={busy || apiKey.trim().length < 8}
            onClick={() => run(async () => {
              await endpoints.setCredential(provider.slug, apiKey.trim());
              setApiKey("");
              return "Key saved. It is encrypted on the server and never shown again.";
            })}>
            Save key
          </button>
        </div>
        <span className="muted small">Sent once to the backend over the API and encrypted at rest. Never stored in this browser.</span>
      </div>

      {provider.models.length > 0 && (
        <div className="field">
          <label htmlFor={`model-${provider.slug}`}>Default model</label>
          <select id={`model-${provider.slug}`} className="select"
            value={provider.default_model_id ?? ""} disabled={busy || !provider.connected}
            onChange={(e) => run(async () => {
              await endpoints.setDefaultModel(provider.slug, e.target.value);
              return "Default model updated.";
            })}>
            <option value="" disabled>Select default model</option>
            {provider.models.map((m) => (
              <option key={m.model_id} value={m.model_id}>
                {m.display_name}{m.lifecycle ? ` · ${prettyEnum(m.lifecycle)}` : ""}
                {m.task_types?.length ? ` · ${m.task_types.map(prettyEnum).join(", ")}` : ""}
              </option>
            ))}
          </select>
        </div>
      )}

      <div className="row">
        <button className="btn btn-line" disabled={busy || !provider.connected}
          onClick={() => run(async () => {
            const res = await endpoints.testProvider(provider.slug);
            if (res.ok === false) throw new Error(res.message ?? "Connection test failed.");
            return res.message ?? "Connection test passed.";
          })}>
          {busy ? "Working…" : "Test connection"}
        </button>
        {provider.connected && (
          <button className="btn btn-danger" disabled={busy}
            onClick={() => {
              if (!window.confirm(`Remove your ${provider.name} API key? Generation with this provider will stop.`)) return;
              void run(async () => {
                await endpoints.deleteCredential(provider.slug);
                return `${provider.name} key removed.`;
              });
            }}>
            Remove key
          </button>
        )}
      </div>
    </article>
  );
}

export default function ProvidersPage() {
  const [providers, setProviders] = useState<Provider[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try { setProviders(await endpoints.listProviders()); }
    catch (err) { setError(errorMessage(err)); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  return (
    <Shell title="AI Providers" subtitle="Bring your own keys. Encrypted on the server, never shown again, never sent from the app to providers.">
      {error && <ErrorBox message={error} onRetry={load} />}
      {!providers && !error && <Loading label="Loading providers…" />}
      {providers && providers.length === 0 && (
        <Empty title="No providers available" hint="The backend returned no provider catalogue. Check the backend configuration." />
      )}
      {providers && providers.length > 0 && (
        <div className="grid grid-2">
          {providers.map((p) => <ProviderCard key={p.slug} provider={p} onChanged={load} />)}
        </div>
      )}
      <p className="muted small">
        Only capabilities a provider actually supports are exposed. Dedicated garment try-on, general
        image editing and object editing are labelled separately in the Try-On Studio.
      </p>
    </Shell>
  );
}
