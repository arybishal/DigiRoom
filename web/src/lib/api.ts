// Shared-backend API client. No AI business logic lives in the web app:
// every operation below is a call to the shared FastAPI backend (/v1).
// Provider API keys are sent exactly once to the backend credential endpoint
// and are never stored in the browser.

export const API_BASE = (process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8000").replace(/\/$/, "");
const V1 = `${API_BASE}/v1`;

export interface User { id: string; email: string; display_name: string }
export interface AuthResponse { access_token: string; refresh_token: string; user: User }
export interface RefImage { id: string; kind: string; image_url?: string; url?: string; created_at?: string }
export interface HumanModel {
  id: string; name: string; description?: string | null; gender?: string | null;
  consent_confirmed?: boolean; images?: RefImage[]; cover_image_url?: string | null;
  created_at?: string; updated_at?: string;
}
export interface Product {
  id: string; name: string; description?: string | null; category: string; color?: string | null;
  images?: RefImage[]; cover_image_url?: string | null; created_at?: string; updated_at?: string;
}
export interface ProviderModel { model_id: string; display_name: string; task_types: string[]; lifecycle?: string }
export interface Provider {
  slug: string; name: string; description?: string; connected: boolean; enabled: boolean;
  key_last4?: string | null; default_model_id?: string | null; models: ProviderModel[];
}
export interface Project { id: string; name: string; description?: string | null; created_at?: string }
export type JobStatus = "queued" | "validating" | "running" | "provider_waiting" | "processing" | "succeeded" | "failed" | "cancelled" | "expired";
export interface Job {
  id: string; status: JobStatus; task_type: string; provider_slug: string; model_id: string;
  human_model_id?: string | null; product_id?: string | null; project_id?: string | null;
  instruction?: string | null; quality?: string; aspect_ratio?: string;
  progress_stage?: string | null; error_code?: string | null; error_message?: string | null;
  estimated_cost_usd?: number | null; cost_is_estimate?: boolean;
  result_image_url?: string | null; image_url?: string | null;
  created_at: string; updated_at: string;
}
export interface HomeData {
  stats: { generations: number; models: number; products: number };
  recent_jobs: Job[]; providers: Provider[];
}

export const PRODUCT_CATEGORIES = ["tshirt","shirt","jacket","sweater","hoodie","trousers","jeans","shorts","skirt","dress","suit","shoes","bag","accessory","jewelry","other"] as const;
export const MODEL_IMAGE_KINDS = ["full_body","half_body","portrait","other"] as const;
export const PRODUCT_IMAGE_KINDS = ["front","back","side","detail","other"] as const;
export const TASK_TYPES = [
  { value: "garment_try_on", label: "Garment Virtual Try-On" },
  { value: "product_to_model", label: "Product-to-Model" },
  { value: "model_editing", label: "Model Editing" },
  { value: "object_editing", label: "General Object Editing" },
  { value: "image_enhancement", label: "Image Enhancement" },
  { value: "background_editing", label: "Background Editing" },
] as const;
export const TERMINAL_STATUSES: JobStatus[] = ["succeeded", "failed", "cancelled", "expired"];

// --- token storage -------------------------------------------------------
// Access token lives in memory; the refresh token is kept in localStorage for
// this build so a page reload can restore the session.
// PRODUCTION NOTE: move the refresh token to an httpOnly, Secure,
// SameSite=Lax cookie set by the backend (or a BFF route handler), keep the
// access token in memory only, and CSRF-protect the refresh route — see
// docs/WEB_ARCHITECTURE.md §4. Provider keys are never stored client-side.
let accessToken: string | null = null;
const REFRESH_KEY = "tryon.refresh_token";

export function setTokens(auth: AuthResponse) {
  accessToken = auth.access_token;
  try { localStorage.setItem(REFRESH_KEY, auth.refresh_token); } catch { /* private mode */ }
}
export function clearTokens() {
  accessToken = null;
  try { localStorage.removeItem(REFRESH_KEY); } catch { /* ignore */ }
}
export function hasRefreshToken() {
  try { return !!localStorage.getItem(REFRESH_KEY); } catch { return false; }
}

export class ApiError extends Error {
  code: string; status: number;
  constructor(status: number, code: string, message: string) {
    super(message); this.status = status; this.code = code;
  }
}

async function parseError(res: Response): Promise<ApiError> {
  let code = "http_error"; let message = `Request failed (${res.status})`;
  try {
    const body = await res.json();
    if (body?.error) { code = body.error.code ?? code; message = body.error.message ?? message; }
    else if (typeof body?.detail === "string") message = body.detail;
  } catch { /* non-JSON error body */ }
  return new ApiError(res.status, code, message);
}

let refreshInFlight: Promise<boolean> | null = null;
async function tryRefresh(): Promise<boolean> {
  if (refreshInFlight) return refreshInFlight;
  refreshInFlight = (async () => {
    let refresh: string | null = null;
    try { refresh = localStorage.getItem(REFRESH_KEY); } catch { /* ignore */ }
    if (!refresh) return false;
    try {
      const res = await fetch(`${V1}/auth/refresh`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ refresh_token: refresh }),
      });
      if (!res.ok) { clearTokens(); return false; }
      const data = (await res.json()) as AuthResponse;
      setTokens(data);
      return true;
    } catch { return false; }
  })();
  try { return await refreshInFlight; } finally { refreshInFlight = null; }
}

interface RequestOptions { method?: string; body?: unknown; form?: FormData; auth?: boolean }

export async function api<T>(path: string, opts: RequestOptions = {}): Promise<T> {
  const doFetch = () => {
    const headers: Record<string, string> = {};
    if (!opts.form) headers["Content-Type"] = "application/json";
    if (opts.auth !== false && accessToken) headers["Authorization"] = `Bearer ${accessToken}`;
    return fetch(`${V1}${path}`, {
      method: opts.method ?? "GET", headers,
      body: opts.form ?? (opts.body !== undefined ? JSON.stringify(opts.body) : undefined),
    });
  };
  let res: Response;
  try { res = await doFetch(); }
  catch { throw new ApiError(0, "network_error", "Cannot reach the backend. Check that it is running and NEXT_PUBLIC_API_BASE_URL is correct."); }
  if (res.status === 401 && opts.auth !== false && (await tryRefresh())) {
    res = await doFetch();
  }
  if (!res.ok) throw await parseError(res);
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}

/** Accept either a bare array or a paginated {items:[...]} envelope. */
export function asList<T>(data: T[] | { items?: T[]; results?: T[] } | null | undefined): T[] {
  if (Array.isArray(data)) return data;
  return data?.items ?? data?.results ?? [];
}

/** Resolve a possibly-relative image URL against the API base. */
export function resolveImageUrl(url?: string | null): string | null {
  if (!url) return null;
  if (/^(https?:|data:|blob:)/i.test(url)) return url;
  return `${API_BASE}${url.startsWith("/") ? "" : "/"}${url}`;
}

export function coverUrl(entity: { images?: RefImage[]; cover_image_url?: string | null }): string | null {
  return resolveImageUrl(entity.cover_image_url ?? entity.images?.[0]?.image_url ?? entity.images?.[0]?.url);
}

export function prettyEnum(value?: string | null): string {
  if (!value) return "—";
  return value.replace(/_/g, " ").replace(/\b\w/g, (c) => c.toUpperCase());
}

export function formatDate(iso?: string): string {
  if (!iso) return "";
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}

// --- endpoint helpers ------------------------------------------------------
export const endpoints = {
  register: (email: string, password: string, display_name: string) =>
    api<AuthResponse>("/auth/register", { method: "POST", auth: false, body: { email, password, display_name } }),
  login: (email: string, password: string) =>
    api<AuthResponse>("/auth/login", { method: "POST", auth: false, body: { email, password } }),
  me: () => api<User>("/me"),
  deleteMe: () => api<void>("/me", { method: "DELETE" }),
  home: () => api<HomeData>("/home"),

  listModels: async () => asList(await api<HumanModel[] | { items: HumanModel[] }>("/models")),
  getModel: (id: string) => api<HumanModel>(`/models/${id}`),
  createModel: (body: { name: string; description?: string; gender?: string; consent_confirmed: boolean }) =>
    api<HumanModel>("/models", { method: "POST", body }),
  updateModel: (id: string, body: Partial<HumanModel>) => api<HumanModel>(`/models/${id}`, { method: "PATCH", body }),
  deleteModel: (id: string) => api<void>(`/models/${id}`, { method: "DELETE" }),
  uploadModelImage: (id: string, file: File, kind: string) => {
    const form = new FormData(); form.append("file", file); form.append("kind", kind);
    return api<RefImage>(`/models/${id}/images`, { method: "POST", form });
  },
  deleteModelImage: (id: string, imageId: string) => api<void>(`/models/${id}/images/${imageId}`, { method: "DELETE" }),

  listProducts: async () => asList(await api<Product[] | { items: Product[] }>("/products")),
  getProduct: (id: string) => api<Product>(`/products/${id}`),
  createProduct: (body: { name: string; description?: string; category: string; color?: string }) =>
    api<Product>("/products", { method: "POST", body }),
  updateProduct: (id: string, body: Partial<Product>) => api<Product>(`/products/${id}`, { method: "PATCH", body }),
  deleteProduct: (id: string) => api<void>(`/products/${id}`, { method: "DELETE" }),
  uploadProductImage: (id: string, file: File, kind: string) => {
    const form = new FormData(); form.append("file", file); form.append("kind", kind);
    return api<RefImage>(`/products/${id}/images`, { method: "POST", form });
  },
  deleteProductImage: (id: string, imageId: string) => api<void>(`/products/${id}/images/${imageId}`, { method: "DELETE" }),

  listProviders: async () => asList(await api<Provider[] | { items: Provider[] }>("/providers")),
  setCredential: (slug: string, api_key: string) => api<Provider>(`/providers/${slug}/credentials`, { method: "POST", body: { api_key } }),
  deleteCredential: (slug: string) => api<void>(`/providers/${slug}/credentials`, { method: "DELETE" }),
  testProvider: (slug: string) => api<{ ok?: boolean; status?: string; message?: string }>(`/providers/${slug}/test`, { method: "POST", body: {} }),
  setDefaultModel: (slug: string, model_id: string) => api<Provider>(`/providers/${slug}/default-model`, { method: "PUT", body: { model_id } }),
  setProviderEnabled: (slug: string, enabled: boolean) => api<Provider>(`/providers/${slug}`, { method: "PATCH", body: { enabled } }),

  listProjects: async () => asList(await api<Project[] | { items: Project[] }>("/projects")),
  createProject: (name: string, description?: string) => api<Project>("/projects", { method: "POST", body: { name, description } }),
  deleteProject: (id: string) => api<void>(`/projects/${id}`, { method: "DELETE" }),

  createJob: (body: Record<string, unknown>) => api<Job>("/generation-jobs", { method: "POST", body }),
  listJobs: async () => asList(await api<Job[] | { items: Job[] }>("/generation-jobs")),
  getJob: (id: string) => api<Job>(`/generation-jobs/${id}`),
  cancelJob: (id: string) => api<Job>(`/generation-jobs/${id}/cancel`, { method: "POST", body: {} }),
  regenerateJob: (id: string) => api<Job>(`/generation-jobs/${id}/regenerate`, { method: "POST", body: {} }),

  gallery: async () => asList(await api<Job[] | { items: Job[] }>("/gallery")),
  usage: () => api<Record<string, unknown>>("/usage"),
  getPreferences: () => api<Record<string, unknown>>("/settings/preferences"),
  patchPreferences: (body: Record<string, unknown>) => api<Record<string, unknown>>("/settings/preferences", { method: "PATCH", body }),
};
