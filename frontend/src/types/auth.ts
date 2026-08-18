export interface AuthenticatedUser {
  id: string
  name: string
  email: string
  role: string
  tenantId: string | null
  permissions: string[]
  calendarToken: string | null
}

export interface LoginResponse {
  accessToken: string
  user: AuthenticatedUser
}

export interface RegisterTenantPayload {
  tenantName: string
  adminName: string
  adminEmail: string
  adminPassword: string
}

export interface LoginPayload {
  email: string
  password: string
}
