import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  connectInstance,
  createAutoReplyRule,
  createBulkCampaign,
  createOptOut,
  createTemplate,
  deleteAutoReplyRule,
  deleteOptOut,
  deleteTemplate,
  disconnectInstance,
  fetchAutoReplyRules,
  fetchBulkCampaignDetail,
  fetchBulkCampaigns,
  fetchInstances,
  fetchOptOuts,
  fetchTemplates,
  refreshInstanceQrCode,
  setInstanceAiAgentEnabled,
  syncInstanceStatus,
  updateAutoReplyRule,
  updateTemplate,
} from '@/services/whatsapp.service'
import type {
  CreateBulkCampaignPayload,
  RegisterOptOutPayload,
  WhatsAppAutoReplyRulePayload,
  WhatsAppTemplatePayload,
} from '@/types/whatsapp'

const INSTANCES_KEY = ['whatsapp', 'instances']
const TEMPLATES_KEY = ['whatsapp', 'templates']
const AUTO_REPLY_KEY = ['whatsapp', 'auto-reply-rules']
const CAMPAIGNS_KEY = ['whatsapp', 'bulk-campaigns']
const campaignDetailKey = (id: string) => ['whatsapp', 'bulk-campaigns', id]
const optOutsKey = (phone?: string) => ['whatsapp', 'opt-outs', phone ?? '']

export function useWhatsAppInstances() {
  return useQuery({ queryKey: INSTANCES_KEY, queryFn: fetchInstances, refetchInterval: 8000 })
}

export function useConnectInstance() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ name, pairingPhoneNumber }: { name: string; pairingPhoneNumber?: string }) =>
      connectInstance(name, pairingPhoneNumber),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: INSTANCES_KEY }),
  })
}

export function useRefreshInstanceQrCode() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: refreshInstanceQrCode,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: INSTANCES_KEY }),
  })
}

export function useSyncInstanceStatus() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: syncInstanceStatus,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: INSTANCES_KEY }),
  })
}

export function useDisconnectInstance() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: disconnectInstance,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: INSTANCES_KEY }),
  })
}

export function useSetInstanceAiAgentEnabled() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) => setInstanceAiAgentEnabled(id, enabled),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: INSTANCES_KEY }),
  })
}

export function useWhatsAppTemplates() {
  return useQuery({ queryKey: TEMPLATES_KEY, queryFn: fetchTemplates })
}

export function useCreateTemplate() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createTemplate,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TEMPLATES_KEY }),
  })
}

export function useUpdateTemplate() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: WhatsAppTemplatePayload }) => updateTemplate(id, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TEMPLATES_KEY }),
  })
}

export function useDeleteTemplate() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteTemplate,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TEMPLATES_KEY }),
  })
}

export function useAutoReplyRules() {
  return useQuery({ queryKey: AUTO_REPLY_KEY, queryFn: fetchAutoReplyRules })
}

export function useCreateAutoReplyRule() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createAutoReplyRule,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: AUTO_REPLY_KEY }),
  })
}

export function useUpdateAutoReplyRule() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: WhatsAppAutoReplyRulePayload }) => updateAutoReplyRule(id, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: AUTO_REPLY_KEY }),
  })
}

export function useDeleteAutoReplyRule() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteAutoReplyRule,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: AUTO_REPLY_KEY }),
  })
}

export function useBulkCampaigns() {
  return useQuery({ queryKey: CAMPAIGNS_KEY, queryFn: fetchBulkCampaigns, refetchInterval: 5000 })
}

export function useBulkCampaignDetail(id: string | undefined) {
  return useQuery({
    queryKey: campaignDetailKey(id ?? ''),
    queryFn: () => fetchBulkCampaignDetail(id as string),
    enabled: !!id,
    refetchInterval: 3000,
  })
}

export function useCreateBulkCampaign() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (payload: CreateBulkCampaignPayload) => createBulkCampaign(payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CAMPAIGNS_KEY }),
  })
}

export function useOptOuts(phone?: string) {
  return useQuery({ queryKey: optOutsKey(phone), queryFn: () => fetchOptOuts(phone) })
}

export function useCreateOptOut() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (payload: RegisterOptOutPayload) => createOptOut(payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['whatsapp', 'opt-outs'] }),
  })
}

export function useDeleteOptOut() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteOptOut,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['whatsapp', 'opt-outs'] }),
  })
}
