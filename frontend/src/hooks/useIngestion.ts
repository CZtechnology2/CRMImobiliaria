import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  fetchIngestionLogs,
  fetchWebhookConfig,
  importLeadsFile,
  previewImportFile,
  regenerateWebhookToken,
} from '@/services/ingestion.service'
import type { ImportMapping } from '@/types/ingestion'

export function useWebhookConfig() {
  return useQuery({ queryKey: ['webhooks', 'config'], queryFn: fetchWebhookConfig })
}

export function useRegenerateWebhookToken() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: regenerateWebhookToken,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['webhooks', 'config'] }),
  })
}

export function useIngestionLogs() {
  return useQuery({ queryKey: ['webhooks', 'logs'], queryFn: fetchIngestionLogs, refetchInterval: 5000 })
}

export function usePreviewImport() {
  return useMutation({ mutationFn: previewImportFile })
}

export function useImportLeads() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ file, mapping }: { file: File; mapping: ImportMapping }) => importLeadsFile(file, mapping),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['leads'] })
      queryClient.invalidateQueries({ queryKey: ['webhooks', 'logs'] })
    },
  })
}
