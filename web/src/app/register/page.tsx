"use client";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { errorMessage } from "@/components/ui";

export default function RegisterPage() {
  const { register } = useAuth();
  const router = useRouter();
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (password.length < 8) { setError("Password must be at least 8 characters."); return; }
    setBusy(true);
    try {
      await register(email.trim(), password, name.trim());
      router.replace("/dashboard");
    } catch (err) { setError(errorMessage(err)); }
    finally { setBusy(false); }
  }

  return (
    <div className="auth-wrap">
      <section className="auth-brand">
        <div className="wordmark">Try-On <em>Studio</em></div>
        <div className="spacer" />
        <h1>Your model.<br />Your garment.<br /><em>One photograph.</em></h1>
        <p>Bring your own AI provider keys. Your photos, models and results stay private to your account.</p>
      </section>
      <section className="auth-panel">
        <form className="auth-card" onSubmit={submit}>
          <div>
            <h2>Create your studio</h2>
            <p className="muted" style={{ marginTop: 6 }}>One account for Android and Web.</p>
          </div>
          {error && <div className="form-error" role="alert">{error}</div>}
          <div className="field">
            <label htmlFor="name">Display name</label>
            <input id="name" className="input" autoComplete="name" required
              value={name} onChange={(e) => setName(e.target.value)} placeholder="Your name" />
          </div>
          <div className="field">
            <label htmlFor="email">Email</label>
            <input id="email" className="input" type="email" autoComplete="email" required
              value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@example.com" />
          </div>
          <div className="field">
            <label htmlFor="password">Password</label>
            <input id="password" className="input" type="password" autoComplete="new-password" required minLength={8}
              value={password} onChange={(e) => setPassword(e.target.value)} placeholder="At least 8 characters" />
          </div>
          <button className="btn btn-black btn-block" disabled={busy}>{busy ? "Creating…" : "Create account"}</button>
          <p className="muted" style={{ textAlign: "center" }}>
            Already have an account? <Link href="/login" style={{ fontWeight: 600, color: "var(--ink)" }}>Sign in</Link>
          </p>
        </form>
      </section>
    </div>
  );
}
