import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  createProperty,
  deleteProperty,
  fetchProperties,
  fetchProperty,
  updateProperty,
  uploadPropertyMedia,
  type PropertyFilters,
} from '@/services/property.service'
import type { MediaType } from '@/types/attachment'
import type { PropertyPayload } from '@/types/property'

const PROPERTIES_QUERY_KEY = ['properties']

export function useProperties(filters: PropertyFilters) {
  return useQuery({ queryKey: [...PROPERTIES_QUERY_KEY, filters], queryFn: () => fetchProperties(filters) })
}

export function useProperty(id: string | undefined) {
  return useQuery({
    queryKey: [...PROPERTIES_QUERY_KEY, id],
    queryFn: () => fetchProperty(id as string),
    enabled: !!id,
  })
}

export function useCreateProperty() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createProperty,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: PROPERTIES_QUERY_KEY }),
  })
}

export function useUpdateProperty() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: PropertyPayload }) => updateProperty(id, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: PROPERTIES_QUERY_KEY }),
  })
}

export function useDeleteProperty() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteProperty,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: PROPERTIES_QUERY_KEY }),
  })
}

export function useUploadPropertyMedia() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, file, mediaType }: { id: string; file: File; mediaType: MediaType }) =>
      uploadPropertyMedia(id, file, mediaType),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: PROPERTIES_QUERY_KEY }),
  })
}
