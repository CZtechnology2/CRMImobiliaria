import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { fetchAudit, fetchAuditActions } from '@/services/audit.service'
import type { AuditFilters } from '@/types/audit'

export function useAudit(filters: AuditFilters) {
  return useInfiniteQuery({
    queryKey: ['audit', filters],
    queryFn: ({ pageParam }) => fetchAudit(filters, pageParam as string | null),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
  })
}

export function useAuditActions() {
  return useQuery({ queryKey: ['audit-actions'], queryFn: fetchAuditActions, staleTime: Infinity })
}
