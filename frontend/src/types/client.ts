export interface ClientRecord {
  id: string
  name: string
  email: string | null
  phone: string | null
  document: string | null
  favoriteAgentId: string | null
  createdAt: string
}

export interface ClientPayload {
  name: string
  email?: string
  phone?: string
  document?: string
  favoriteAgentId?: string
}
