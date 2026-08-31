import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import type { LoginResponse } from '@/types/auth'

const baseURL = import.meta.env.VITE_API_URL ?? '/api/v1'

// Endpoints públicos de auth: nunca disparam o fluxo de refresh-e-repetir em
// um 401 (evitaria loop ou não faz sentido "repetir" um login que falhou).
const NO_REFRESH_RETRY_PATHS = ['/auth/login', '/auth/register-tenant', '/auth/refresh', '/auth/logout']

export const api = axios.create({ baseURL, withCredentials: true, timeout: 10_000 })

let accessToken: string | null = null
let refreshPromise: Promise<string | null> | null = null

export function setAccessToken(token: string | null) {
  accessToken = token
}

export function getAccessToken(): string | null {
  return accessToken
}

api.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.set('Authorization', `Bearer ${accessToken}`)
  }
  // Correlação ponta a ponta: o mesmo id aparece no header da resposta, nos
  // logs do backend e na tela de Auditoria (coluna request_id).
  config.headers.set('X-Request-Id', crypto.randomUUID())
  return config
})

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retry?: boolean }) | undefined
    const shouldSkip = !original || NO_REFRESH_RETRY_PATHS.some((path) => original.url?.includes(path))

    if (error.response?.status === 401 && !shouldSkip && !original._retry) {
      original._retry = true
      const newToken = await refreshAccessToken()
      if (newToken) {
        original.headers.set('Authorization', `Bearer ${newToken}`)
        return api(original)
      }
    }
    return Promise.reject(error)
  },
)

export function refreshAccessToken(): Promise<string | null> {
  if (!refreshPromise) {
    refreshPromise = axios
      .post<LoginResponse>(`${baseURL}/auth/refresh`, null, { withCredentials: true })
      .then((response) => {
        setAccessToken(response.data.accessToken)
        return response.data.accessToken
      })
      .catch(() => {
        setAccessToken(null)
        return null
      })
      .finally(() => {
        refreshPromise = null
      })
  }
  return refreshPromise
}
