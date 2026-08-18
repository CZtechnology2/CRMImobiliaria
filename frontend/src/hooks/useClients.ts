import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { createClient, deleteClient, fetchClients, updateClient } from '@/services/client.service'
import type { ClientPayload } from '@/types/client'

const CLIENTS_QUERY_KEY = ['clients']

export function useClients() {
  return useQuery({ queryKey: CLIENTS_QUERY_KEY, queryFn: fetchClients })
}

export function useCreateClient() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createClient,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CLIENTS_QUERY_KEY }),
  })
}

export function useUpdateClient() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: ClientPayload }) => updateClient(id, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CLIENTS_QUERY_KEY }),
  })
}

export function useDeleteClient() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteClient,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CLIENTS_QUERY_KEY }),
  })
}
