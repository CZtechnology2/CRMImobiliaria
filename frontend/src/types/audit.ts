export interface AuditLogEntry {
  id: string
  tenantId: string
  actorUserId: string | null
  actorName: string | null
  actorRole: string
  actingAsPlatformAdmin: boolean
  action: string
  resourceType: string
  resourceId: string | null
  summary: string
  before: unknown
  after: unknown
  metadata: unknown
  requestId: string | null
  ip: string | null
  userAgent: string | null
  createdAt: string
}

export interface AuditPage {
  items: AuditLogEntry[]
  nextCursor: string | null
}

export interface AuditActionOption {
  code: string
  resourceType: string
}

export interface AuditFilters {
  actorUserId?: string
  resourceType?: string
  action?: string
  requestId?: string
  from?: string
  to?: string
}
