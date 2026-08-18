export type Role =
  | 'PLATFORM_ADMIN'
  | 'TENANT_ADMIN'
  | 'MANAGER'
  | 'COORDINATOR'
  | 'AGENT'
  | 'RECEPTIONIST'
  | 'SALES_ASSISTANT'

export type UserStatus = 'ACTIVE' | 'INACTIVE'

export interface UserRecord {
  id: string
  name: string
  email: string
  role: Role
  status: UserStatus
  city: string | null
  availableForDistribution: boolean
  createdAt: string
}

export interface CreateUserPayload {
  name: string
  email: string
  initialPassword: string
  role: Role
  city?: string
}

export const ASSIGNABLE_ROLES: { value: Role; label: string }[] = [
  { value: 'TENANT_ADMIN', label: 'Administrador da imobiliária' },
  { value: 'MANAGER', label: 'Gerente' },
  { value: 'COORDINATOR', label: 'Coordenador' },
  { value: 'AGENT', label: 'Corretor' },
  { value: 'RECEPTIONIST', label: 'Recepcionista' },
  { value: 'SALES_ASSISTANT', label: 'Assistente Comercial' },
]

export function roleLabel(role: Role): string {
  return ASSIGNABLE_ROLES.find((r) => r.value === role)?.label ?? role
}
