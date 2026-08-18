import { Check, Square } from 'lucide-react'
import { useState } from 'react'
import { TaskDialog } from '@/components/tasks/TaskDialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useCompleteTask, useTasks, useToggleChecklistItem } from '@/hooks/useTasks'
import { TASK_STATUS_LABELS, type TaskStatus } from '@/types/task'
import { formatDateTime } from '@/utils/format'

const STATUS_OPTIONS = Object.keys(TASK_STATUS_LABELS) as TaskStatus[]

export function TasksPage() {
  const [status, setStatus] = useState<string>('PENDING')
  const { data: tasks, isPending } = useTasks({ status: status === 'all' ? undefined : (status as TaskStatus) })
  const toggleChecklistItem = useToggleChecklistItem()
  const completeTask = useCompleteTask()

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Tarefas</h1>
          <p className="text-sm text-muted-foreground">Follow-ups, checklists e pendências do dia a dia.</p>
        </div>
        <TaskDialog />
      </div>

      <Select value={status} onValueChange={(value) => setStatus(value ?? 'all')}>
        <SelectTrigger className="w-48"><SelectValue placeholder="Status" /></SelectTrigger>
        <SelectContent>
          <SelectItem value="all">Todos os status</SelectItem>
          {STATUS_OPTIONS.map((s) => (
            <SelectItem key={s} value={s}>{TASK_STATUS_LABELS[s]}</SelectItem>
          ))}
        </SelectContent>
      </Select>

      {isPending && <p className="text-sm text-muted-foreground">Carregando...</p>}
      {!isPending && tasks?.length === 0 && <p className="text-sm text-muted-foreground">Nenhuma tarefa encontrada.</p>}

      <div className="space-y-3">
        {tasks?.map((task) => (
          <div key={task.id} className="space-y-3 rounded-md border p-4">
            <div className="flex items-start justify-between gap-3">
              <div>
                <p className="font-medium">{task.title}</p>
                <p className="text-xs text-muted-foreground">
                  {task.dueAt ? `Prazo: ${formatDateTime(task.dueAt)}` : 'Sem prazo'}
                  {task.lead ? ` · Lead: ${task.lead.label}` : ''}
                  {` · Responsável: ${task.assignedTo.label}`}
                </p>
              </div>
              <div className="flex items-center gap-2">
                <Badge variant={task.status === 'DONE' ? 'default' : 'secondary'}>{TASK_STATUS_LABELS[task.status]}</Badge>
                {task.status === 'PENDING' && (
                  <Button size="sm" variant="outline" onClick={() => completeTask.mutate(task.id)}>
                    Concluir
                  </Button>
                )}
              </div>
            </div>

            {task.checklist.length > 0 && (
              <ul className="space-y-1">
                {task.checklist.map((item) => (
                  <li key={item.id}>
                    <button
                      type="button"
                      className="flex w-full items-center gap-2 rounded-md px-2 py-1 text-left text-sm hover:bg-accent/50"
                      onClick={() => toggleChecklistItem.mutate({ taskId: task.id, itemId: item.id })}
                    >
                      {item.done ? <Check className="size-3.5 text-primary" /> : <Square className="size-3.5 text-muted-foreground" />}
                      <span className={item.done ? 'text-muted-foreground line-through' : ''}>{item.text}</span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        ))}
      </div>
    </div>
  )
}
