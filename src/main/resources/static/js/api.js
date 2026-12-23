// One place for HTTP: JSON in/out, the bearer token, and problem+json errors turned into ApiError.

export class ApiError extends Error {
  constructor(status, problem) {
    super(problem?.detail || `Request failed (${status})`);
    this.status = status;
    this.problem = problem;
  }
}

export async function api(path, { method = 'GET', body, token } = {}) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await response.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = null; }
  if (!response.ok) throw new ApiError(response.status, data);
  return data;
}

/** Human text for an error: every field message for validation errors, else the server's detail. */
export function errorText(e) {
  const fields = e?.problem?.errors;
  if (fields) return Object.entries(fields).map(([field, msg]) => `${field}: ${msg}`).join(' · ');
  return e instanceof ApiError ? e.message : 'Network problem. Try again.';
}
