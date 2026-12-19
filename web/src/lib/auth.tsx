"use client";
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { usePathname, useRouter } from "next/navigation";
import { clearTokens, endpoints, hasRefreshToken, setTokens, type User } from "./api";

interface AuthState {
  user: User | null;
  ready: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (email: string, password: string, name: string) => Promise<void>;
  logout: () => void;
  refreshUser: () => Promise<void>;
}
const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);

  const refreshUser = useCallback(async () => {
    try { setUser(await endpoints.me()); }
    catch { setUser(null); }
  }, []);

  useEffect(() => {
    (async () => {
      if (hasRefreshToken()) await refreshUser();
      setReady(true);
    })();
  }, [refreshUser]);

  const login = useCallback(async (email: string, password: string) => {
    const auth = await endpoints.login(email, password);
    setTokens(auth); setUser(auth.user);
  }, []);
  const register = useCallback(async (email: string, password: string, name: string) => {
    const auth = await endpoints.register(email, password, name);
    setTokens(auth); setUser(auth.user);
  }, []);
  const logout = useCallback(() => { clearTokens(); setUser(null); }, []);

  return (
    <AuthContext.Provider value={{ user, ready, login, register, logout, refreshUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside AuthProvider");
  return ctx;
}

/** Redirect to /login when there is no session. Returns true while checking. */
export function useRequireAuth(): boolean {
  const { user, ready } = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  useEffect(() => {
    if (ready && !user) router.replace(`/login?next=${encodeURIComponent(pathname)}`);
  }, [ready, user, router, pathname]);
  return !ready || !user;
}
