import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  addLeadNote,
  addLeadTag,
  createLead,
  deleteLead,
  fetchLeadDetail,
  fetchLeads,
  generateLeadMessage,
  mergeLeads,
  removeLeadTag,
  updateLead,
  uploadLeadAttachment,
  type LeadFilters,
} from '@/services/lead.service'
import type { LeadPayload } from '@/types/lead'

const LEADS_QUERY_KEY = ['leads']
const leadDetailKey = (id: string) => ['leads', id]

export function useLeads(filters: LeadFilters) {
  return useQuery({ queryKey: [...LEADS_QUERY_KEY, filters], queryFn: () => fetchLeads(filters) })
}

export function useLeadDetail(id: string | undefined) {
  return useQuery({
    queryKey: leadDetailKey(id ?? ''),
    queryFn: () => fetchLeadDetail(id as string),
    enabled: !!id,
  })
}

export function useCreateLead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createLead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: LEADS_QUERY_KEY }),
  })
}

export function useUpdateLead(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (payload: LeadPayload) => updateLead(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: LEADS_QUERY_KEY })
      queryClient.invalidateQueries({ queryKey: leadDetailKey(id) })
    },
  })
}

export function useDeleteLead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteLead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: LEADS_QUERY_KEY }),
  })
}

export function useAddLeadNote(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (content: string) => addLeadNote(id, content),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: leadDetailKey(id) }),
  })
}

export function useLeadTagMutations(id: string) {
  const queryClient = useQueryClient()
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: leadDetailKey(id) })
    queryClient.invalidateQueries({ queryKey: LEADS_QUERY_KEY })
  }
  const add = useMutation({ mutationFn: (tagId: string) => addLeadTag(id, tagId), onSuccess: invalidate })
  const remove = useMutation({ mutationFn: (tagId: string) => removeLeadTag(id, tagId), onSuccess: invalidate })
  return { add, remove }
}

export function useUploadLeadAttachment(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (file: File) => uploadLeadAttachment(id, file),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: leadDetailKey(id) }),
  })
}

export function useMergeLeads() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ sourceId, targetId }: { sourceId: string; targetId: string }) => mergeLeads(sourceId, targetId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: LEADS_QUERY_KEY }),
  })
}

export function useGenerateLeadMessage(id: string) {
  return useMutation({
    mutationFn: (instruction?: string) => generateLeadMessage(id, instruction),
  })
}
