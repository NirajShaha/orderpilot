import type { User } from "@/lib/types";

export const UNAUTHORIZED_EVENT = "orderpilot:unauthorized";

const TOKEN_KEY = "orderpilot.token";
const USER_KEY = "orderpilot.user";

export class ApiError extends Error {
  status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

interface ApiOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  token?: string | null;
  signal?: AbortSignal;
}

export async function apiFetch<T>(path: string, options: ApiOptions = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: "application/json" };
  let body: string | undefined;

  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(options.body);
  }
  if (options.token) {
    headers.Authorization = `Bearer ${options.token}`;
  }

  let res: Response;
  try {
    res = await fetch(`/api${path}`, {
      method: options.method ?? "GET",
      headers,
      body,
      signal: options.signal,
      cache: "no-store",
    });
  } catch (err) {
    if (err instanceof Error && err.name === "AbortError") {
      throw err;
    }
    throw new ApiError(
      "Cannot reach the OrderPilot API. Make sure the gateway is running on port 8080.",
      0,
    );
  }

  if (!res.ok) {
    const text = await res.text();
    let payload: unknown = null;
    if (text) {
      try {
        payload = JSON.parse(text);
      } catch {
        payload = text;
      }
    }
    if (res.status === 401 && options.token && typeof window !== "undefined") {
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    }
    throw new ApiError(extractMessage(payload, res.status), res.status);
  }

  if (res.status === 204) {
    return undefined as T;
  }
  const text = await res.text();
  if (!text) {
    return undefined as T;
  }
  try {
    return JSON.parse(text) as T;
  } catch {
    throw new ApiError("Unexpected response from the server.", res.status);
  }
}

export function apiGet<T>(path: string, options: Omit<ApiOptions, "method" | "body"> = {}): Promise<T> {
  return apiFetch<T>(path, { ...options, method: "GET" });
}

export function apiPost<T>(
  path: string,
  body: unknown,
  options: Omit<ApiOptions, "method" | "body"> = {},
): Promise<T> {
  return apiFetch<T>(path, { ...options, method: "POST", body });
}

export function apiPut<T>(
  path: string,
  body: unknown,
  options: Omit<ApiOptions, "method" | "body"> = {},
): Promise<T> {
  return apiFetch<T>(path, { ...options, method: "PUT", body });
}

export function errorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    return err.message;
  }
  if (err instanceof Error) {
    return err.message;
  }
  return "Something went wrong. Please try again.";
}

function extractMessage(payload: unknown, status: number): string {
  if (payload && typeof payload === "object") {
    const body = payload as Record<string, unknown>;
    for (const key of ["message", "detail", "error"]) {
      const value = body[key];
      if (typeof value === "string" && value.trim() && !isGeneric(value)) {
        return cleanMessage(value);
      }
    }
  }
  return defaultMessage(status);
}

function isGeneric(value: string): boolean {
  return /^(Bad Request|Unauthorized|Forbidden|Not Found|Conflict|Service Unavailable|Internal Server Error|Gateway Timeout)$/i.test(
    value.trim(),
  );
}

function cleanMessage(raw: string): string {
  const match = raw.match(/^\d{3}\s+[A-Z_]+\s+"([\s\S]*)"/);
  const text = (match ? match[1] : raw).trim();
  if (/^Validation failed/i.test(text)) {
    return "Please check the values you entered and try again.";
  }
  if (/^Required request body is missing/i.test(text)) {
    return "Request body is missing.";
  }
  return text;
}

function defaultMessage(status: number): string {
  switch (status) {
    case 400:
      return "The request was not valid. Please check the details and try again.";
    case 401:
      return "Your session has expired. Please sign in again.";
    case 403:
      return "You do not have permission to do that.";
    case 404:
      return "We could not find what you were looking for.";
    case 409:
      return "That action conflicts with the current state. Please refresh and try again.";
    case 429:
      return "Too many requests. Please wait a moment and try again.";
    case 502:
    case 503:
    case 504:
      return "A backend service is not available right now. Please try again shortly.";
    default:
      return `Request failed (HTTP ${status}).`;
  }
}

export function readStoredSession(): { token: string | null; user: User | null } {
  if (typeof window === "undefined") {
    return { token: null, user: null };
  }
  try {
    const token = window.localStorage.getItem(TOKEN_KEY);
    const rawUser = window.localStorage.getItem(USER_KEY);
    if (!token || !rawUser) {
      return { token: null, user: null };
    }
    return { token, user: JSON.parse(rawUser) as User };
  } catch {
    return { token: null, user: null };
  }
}

export function writeStoredSession(token: string, user: User): void {
  if (typeof window === "undefined") {
    return;
  }
  try {
    window.localStorage.setItem(TOKEN_KEY, token);
    window.localStorage.setItem(USER_KEY, JSON.stringify(user));
  } catch {
    // Storage can be unavailable in private mode; the in-memory session still works.
  }
}

export function clearStoredSession(): void {
  if (typeof window === "undefined") {
    return;
  }
  try {
    window.localStorage.removeItem(TOKEN_KEY);
    window.localStorage.removeItem(USER_KEY);
  } catch {
    // Ignore storage failures.
  }
}
