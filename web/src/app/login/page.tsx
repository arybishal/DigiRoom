"use client";
import Link from "next/link";
import { Suspense, useState, type FormEvent } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { errorMessage } from "@/components/ui";

function LoginForm() {
  const { login } = useAuth();
  const router = useRouter();
  const params = useSearchParams();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null); setBusy(true);
    try {
      await login(email.trim(), password);
      router.replace(params.get("next") || "/dashboard");
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  return (
    <form className="auth-card" onSubmit={submit}>
      <div>
        <h2>Welcome back</h2>
        <p className="muted" style={{ marginTop: 6 }}>Sign in to your studio. Same account as the Android app.</p>
      </div>
      {error && <div className="form-error" role="alert">{error}</div>}
      <div className="field">
        <label htmlFor="email">Email</label>
        <input id="email" className="input" type="email" autoComplete="email" required
          value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@example.com" />
      </div>
      <div className="field">
        <label htmlFor="password">Password</label>
        <input id="password" className="input" type="password" autoComplete="current-password" required
          value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Your password" />
      </div>
      <button className="btn btn-black btn-block" disabled={busy}>{busy ? "Signing in…" : "Sign in"}</button>
      <p className="muted" style={{ textAlign: "center" }}>
        New here? <Link href="/register" style={{ fontWeight: 600, color: "var(--ink)" }}>Create an account</Link>
      </p>
    </form>
  );
}

export default function LoginPage() {
  return (
    <div className="auth-wrap">
      <section className="auth-brand">
        <div className="wordmark">Try-On <em>Studio</em></div>
        <div className="spacer" />
        <h1>Your model.<br />Your garment.<br /><em>One photograph.</em></h1>
        <p>Upload a person and a piece of clothing. Generate a photorealistic try-on with your own AI keys — identity and fabric detail preserved.</p>
      </section>
      <section className="auth-panel">
        <Suspense fallback={<p className="muted">Loading…</p>}><LoginForm /></Suspense>
      </section>
    </div>
  );
}
