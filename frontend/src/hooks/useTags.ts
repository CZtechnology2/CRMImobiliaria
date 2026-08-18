import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { createTag, fetchTags } from '@/services/tag.service'

const TAGS_QUERY_KEY = ['tags']

export function useTags() {
  return useQuery({ queryKey: TAGS_QUERY_KEY, queryFn: fetchTags })
}

export function useCreateTag() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ name, color }: { name: string; color?: string }) => createTag(name, color),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TAGS_QUERY_KEY }),
  })
}
