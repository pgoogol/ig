// Jedyne miejsce, które woła `fetch`. Zamienia odpowiedź błędu na typowany wyjątek i dokłada
// token CSRF, który serwer podaje w ciasteczku.

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message)
  }
}

function csrfToken(): string {
  const cookie = document.cookie.split('; ').find((entry) => entry.startsWith('XSRF-TOKEN='))
  return cookie?.split('=')[1] ?? ''
}

async function toError(response: Response): Promise<ApiError> {
  const body = await response.json().catch(() => null)
  return new ApiError(body?.message ?? 'Serwer nie odpowiada', response.status)
}

export async function send(url: string, init?: RequestInit): Promise<Response> {
  const response = await fetch(url, init).catch(() => {
    throw new ApiError('Brak połączenia z serwerem', 0)
  })
  if (!response.ok) throw await toError(response)
  return response
}

export async function getJson<T>(url: string): Promise<T> {
  const response = await send(url)
  return response.json()
}

export async function mutate(
  method: 'POST' | 'DELETE',
  url: string,
  body?: unknown,
): Promise<Response> {
  return send(url, {
    method,
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}
