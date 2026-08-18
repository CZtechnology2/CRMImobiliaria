import { api } from '@/services/api'
import type { LoginPayload, LoginResponse, RegisterTenantPayload } from '@/types/auth'

export async function login(payload: LoginPayload): Promise<LoginResponse> {
  const { data } = await api.post<LoginResponse>('/auth/login', payload)
  return data
}

export async function registerTenant(payload: RegisterTenantPayload): Promise<LoginResponse> {
  const { data } = await api.post<LoginResponse>('/auth/register-tenant', payload)
  return data
}

export async function logout(): Promise<void> {
  await api.post('/auth/logout')
}
