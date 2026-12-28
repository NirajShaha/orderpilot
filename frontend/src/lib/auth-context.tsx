"use client";
/* eslint-disable react-hooks/set-state-in-effect -- session is hydrated from localStorage after mount */

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import {
  ApiError,
  apiGet,
  apiPost,
  clearStoredSession,
  readStoredSession,
  UNAUTHORIZED_EVENT,
  writeStoredSession,
} from "@/lib/api";
import type { AuthResponse, User } from "@/lib/types";

interface RegisterInput {
  email: string;
  password: string;
  fullName: string;
}

interface AuthContextValue {
  user: User | null;
  token: string | null;
  ready: boolean;
  login: (email: string, password: string) => Promise<User>;
  register: (input: RegisterInput) => Promise<User>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    const stored = readStoredSession();
    if (stored.token && stored.user) {
      setToken(stored.token);
      setUser(stored.user);
    }
    setReady(true);

    if (!stored.token) {
      return;
    }
    let cancelled = false;
    apiGet<User>("/auth/me", { token: stored.token })
      .then((me) => {
        if (cancelled || !stored.token) {
          return;
        }
        setUser(me);
        writeStoredSession(stored.token, me);
      })
      .catch((err) => {
        if (cancelled) {
          return;
        }
        if (err instanceof ApiError && err.status === 401) {
          clearStoredSession();
          setToken(null);
          setUser(null);
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    const onUnauthorized = () => {
      clearStoredSession();
      setToken(null);
      setUser(null);
    };
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    const res = await apiPost<AuthResponse>("/auth/login", { email, password });
    writeStoredSession(res.accessToken, res.user);
    setToken(res.accessToken);
    setUser(res.user);
    return res.user;
  }, []);

  const register = useCallback(
    async (input: RegisterInput) => {
      await apiPost<User>("/auth/register", input);
      return login(input.email, input.password);
    },
    [login],
  );

  const logout = useCallback(() => {
    clearStoredSession();
    setToken(null);
    setUser(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({ user, token, ready, login, register, logout }),
    [user, token, ready, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return context;
}
