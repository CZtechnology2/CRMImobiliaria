import { createContext, use, useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { connectRealtime, disconnectRealtime } from '@/lib/realtimeClient'
import { api, refreshAccessToken, setAccessToken } from '@/services/api'
import { login as loginRequest, logout as logoutRequest, registerTenant as registerTenantRequest } from '@/services/auth.service'
import type { AuthenticatedUser, LoginPayload, RegisterTenantPayload } from '@/types/auth'

interface AuthContextValue {
  user: AuthenticatedUser | null
  isLoading: boolean
  login: (payload: LoginPayload) => Promise<void>
  registerTenant: (payload: RegisterTenantPayload) => Promise<void>
  logout: () => Promise<void>
  hasPermission: (permission: string) => boolean
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthenticatedUser | null>(null)
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    restoreSession()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  async function restoreSession() {
    const token = await refreshAccessToken()
    if (!token) {
      setIsLoading(false)
      return
    }
    try {
      const { data } = await api.get<AuthenticatedUser>('/auth/me')
      setUser(data)
      connectRealtime()
    } catch {
      setAccessToken(null)
    } finally {
      setIsLoading(false)
    }
  }

  const login = useCallback(async (payload: LoginPayload) => {
    const result = await loginRequest(payload)
    setAccessToken(result.accessToken)
    setUser(result.user)
    connectRealtime()
  }, [])

  const registerTenant = useCallback(async (payload: RegisterTenantPayload) => {
    const result = await registerTenantRequest(payload)
    setAccessToken(result.accessToken)
    setUser(result.user)
    connectRealtime()
  }, [])

  const logout = useCallback(async () => {
    await logoutRequest().catch(() => undefined)
    setAccessToken(null)
    setUser(null)
    disconnectRealtime()
  }, [])

  const hasPermission = useCallback(
    (permission: string) => user?.permissions.includes(permission) ?? false,
    [user],
  )

  const value = useMemo<AuthContextValue>(
    () => ({ user, isLoading, login, registerTenant, logout, hasPermission }),
    [user, isLoading, login, registerTenant, logout, hasPermission],
  )

  return <AuthContext value={value}>{children}</AuthContext>
}

export function useAuth(): AuthContextValue {
  const context = use(AuthContext)
  if (!context) throw new Error('useAuth deve ser usado dentro de AuthProvider')
  return context
}
