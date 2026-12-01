let csrfToken = ''

export class ApiClientError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code: string,
    readonly details: Record<string, unknown> = {}
  ) {
    super(message)
    this.name = 'ApiClientError'
  }
}

interface ApiErrorBody {
  code?: string
  message?: string
  details?: Record<string, unknown>
}

export async function ensureCsrf(force = false): Promise<string> {
  if (csrfToken && !force) {
    return csrfToken
  }
  const response = await fetch('/api/auth/csrf', {
    credentials: 'include',
    headers: { Accept: 'application/json' }
  })
  if (!response.ok) {
    throw new ApiClientError('无法初始化安全会话', response.status, 'CSRF_INIT_FAILED')
  }
  const body = (await response.json()) as { token: string }
  csrfToken = body.token
  return csrfToken
}

export async function api<T>(
  path: string,
  init: RequestInit = {}
): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase()
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  if (method !== 'GET' && method !== 'HEAD') {
    headers.set('X-XSRF-TOKEN', await ensureCsrf())
  }

  const response = await fetch(path, {
    ...init,
    method,
    credentials: 'include',
    headers
  })

  if (response.status === 204) {
    return undefined as T
  }

  const text = await response.text()
  let body: unknown = null
  if (text) {
    try {
      body = JSON.parse(text)
    } catch {
      body = null
    }
  }
  if (!response.ok) {
    const error = (body ?? {}) as ApiErrorBody
    throw new ApiClientError(
      error.message ?? '请求失败',
      response.status,
      error.code ?? 'REQUEST_FAILED',
      error.details ?? {}
    )
  }
  return body as T
}

export function resetCsrfToken() {
  csrfToken = ''
}
