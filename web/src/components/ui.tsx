"use client";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import type { ReactNode } from "react";
import { useAuth, useRequireAuth } from "@/lib/auth";
import { prettyEnum, type Job } from "@/lib/api";

const NAV = [
  { href: "/dashboard", label: "Home" },
  { href: "/models", label: "Models" },
  { href: "/products", label: "Products" },
  { href: "/try-on", label: "Try-On" },
  { href: "/gallery", label: "Gallery" },
  { href: "/projects", label: "Projects" },
  { href: "/providers", label: "Providers" },
  { href: "/settings", label: "Settings" },
];

export function Shell({ title, subtitle, actions, children }: {
  title: string; subtitle?: string; actions?: ReactNode; children: ReactNode;
}) {
  const checking = useRequireAuth();
  const { user, logout } = useAuth();
  const pathname = usePathname();
  const router = useRouter();
  if (checking) return <div className="center-screen"><p className="muted">Loading your studio…</p></div>;
  const initial = (user?.display_name || user?.email || "?").trim().charAt(0).toUpperCase();
  return (
    <div className="shell">
      <aside className="sidebar">
        <Link href="/dashboard" className="wordmark">Try-On <em>Studio</em></Link>
        <nav className="side-nav" aria-label="Primary">
          {NAV.map((item) => (
            <Link key={item.href} href={item.href}
              className={pathname.startsWith(item.href) ? "side-link active" : "side-link"}>
              {item.label}
            </Link>
          ))}
        </nav>
        <div className="side-user">
          <div className="avatar" aria-hidden>{initial}</div>
          <div className="side-user-meta">
            <div className="side-user-name">{user?.display_name}</div>
            <div className="side-user-email">{user?.email}</div>
          </div>
          <button className="btn btn-ghost btn-small" onClick={() => { logout(); router.replace("/login"); }}>
            Log out
          </button>
        </div>
      </aside>
      <div className="main-col">
        <header className="page-head">
          <div>
            <h1 className="page-title">{title}</h1>
            {subtitle && <p className="muted page-subtitle">{subtitle}</p>}
          </div>
          {actions && <div className="page-actions">{actions}</div>}
        </header>
        <main className="page-body">{children}</main>
      </div>
      <nav className="bottom-nav" aria-label="Primary">
        {NAV.slice(0, 5).map((item) => (
          <Link key={item.href} href={item.href}
            className={pathname.startsWith(item.href) ? "bottom-link active" : "bottom-link"}>
            {item.label}
          </Link>
        ))}
        <Link href="/settings" className={pathname.startsWith("/settings") ? "bottom-link active" : "bottom-link"}>More</Link>
      </nav>
    </div>
  );
}

export function Loading({ label = "Loading…" }: { label?: string }) {
  return <div className="state-box" role="status"><div className="spinner" aria-hidden /><p className="muted">{label}</p></div>;
}

export function ErrorBox({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="state-box error-box" role="alert">
      <p>{message}</p>
      {onRetry && <button className="btn btn-line" onClick={onRetry}>Try again</button>}
    </div>
  );
}

export function Empty({ title, hint, action }: { title: string; hint?: string; action?: ReactNode }) {
  return (
    <div className="state-box">
      <p className="empty-title">{title}</p>
      {hint && <p className="muted">{hint}</p>}
      {action}
    </div>
  );
}

export function StatusPill({ status }: { status: Job["status"] }) {
  return <span className={`pill pill-${status}`}>{prettyEnum(status)}</span>;
}

export function errorMessage(err: unknown): string {
  return err instanceof Error ? err.message : "Something went wrong. Please try again.";
}

/** Image with a quiet placeholder when no URL is available. */
export function Thumb({ src, alt, tall }: { src: string | null; alt: string; tall?: boolean }) {
  if (!src) return <div className={tall ? "thumb thumb-tall thumb-empty" : "thumb thumb-empty"} aria-label={alt}>No photo yet</div>;
  // Plain <img>: URLs are private/signed backend URLs, not optimised via CDN cache.
  // eslint-disable-next-line @next/next/no-img-element
  return <img className={tall ? "thumb thumb-tall" : "thumb"} src={src} alt={alt} loading="lazy" />;
}
