import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { completeTask, createTask, deleteTask, fetchTasks, toggleChecklistItem, updateTask } from '@/services/task.service'
import type { TaskFilters, TaskPayload } from '@/types/task'

const TASKS_QUERY_KEY = ['tasks']

export function useTasks(filters: TaskFilters = {}) {
  return useQuery({ queryKey: [...TASKS_QUERY_KEY, filters], queryFn: () => fetchTasks(filters) })
}

export function useCreateTask() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createTask,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TASKS_QUERY_KEY }),
  })
}

export function useUpdateTask(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (payload: TaskPayload) => updateTask(id, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TASKS_QUERY_KEY }),
  })
}

export function useToggleChecklistItem() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ taskId, itemId }: { taskId: string; itemId: string }) => toggleChecklistItem(taskId, itemId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TASKS_QUERY_KEY }),
  })
}

export function useCompleteTask() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: completeTask,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TASKS_QUERY_KEY }),
  })
}

export function useDeleteTask() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteTask,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: TASKS_QUERY_KEY }),
  })
}
