import { tokenStore } from './tokenStore';

/** Base path of the public API; nginx (and the Vite dev server) proxy it to Spring Boot. */
export const API_BASE = '/api/v1';

/** Error body of the API (Spring ProblemDetail + a stable `code`). */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly errors: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

const NETWORK_ERROR = 'Nu ne putem conecta la server. Verifică conexiunea.';

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json');
  const token = tokenStore.get();
  if (token) headers.set('Authorization', `Bearer ${token}`);
  if (init.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  let response: Response;
  try {
    response = await fetch(API_BASE + path, { ...init, headers });
  } catch {
    throw new ApiError(0, 'NETWORK', NETWORK_ERROR);
  }

  // An expired or revoked token: drop the session, the guard sends the user to S01.
  if (response.status === 401 && token) tokenStore.set(null);
  if (!response.ok) throw await toApiError(response);
  if (response.status === 204) return undefined as T;
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** JSON body helper: `api(path, json('POST', body))`. */
export function json(method: string, body?: unknown): RequestInit {
  return { method, body: body === undefined ? undefined : JSON.stringify(body) };
}

async function toApiError(response: Response): Promise<ApiError> {
  try {
    const problem = await response.json();
    return new ApiError(
      response.status,
      problem.code ?? `HTTP_${response.status}`,
      problem.detail ?? defaultMessage(response.status),
      problem.errors ?? {},
    );
  } catch {
    return new ApiError(response.status, `HTTP_${response.status}`, defaultMessage(response.status));
  }
}

function defaultMessage(status: number): string {
  if (status === 401) return 'Trebuie să te autentifici.';
  if (status === 403) return 'Nu ai acces la această acțiune.';
  if (status === 404) return 'Nu am găsit ce căutai.';
  if (status === 413) return 'Fișierul este prea mare.';
  if (status === 429) return 'Prea multe cereri. Încearcă din nou peste un minut.';
  return 'A apărut o eroare. Încearcă din nou.';
}
