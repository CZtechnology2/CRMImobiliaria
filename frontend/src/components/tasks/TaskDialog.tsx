import { Plus, X } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useCreateTask } from '@/hooks/useTasks'
import { useLeads } from '@/hooks/useLeads'
import { useUsers } from '@/hooks/useUsers'

export function TaskDialog() {
  const [open, setOpen] = useState(false)
  const [title, setTitle] = useState('')
  const [dueAt, setDueAt] = useState('')
  const [leadId, setLeadId] = useState('')
  const [assignedUserId, setAssignedUserId] = useState('')
  const [checklist, setChecklist] = useState<string[]>([])
  const [checklistDraft, setChecklistDraft] = useState('')

  const createTask = useCreateTask()
  const { data: leads } = useLeads({})
  const { data: users } = useUsers()

  function addChecklistItem() {
    if (!checklistDraft.trim()) return
    setChecklist((current) => [...current, checklistDraft.trim()])
    setChecklistDraft('')
  }

  function removeChecklistItem(index: number) {
    setChecklist((current) => current.filter((_, i) => i !== index))
  }

  function resetForm() {
    setTitle('')
    setDueAt('')
    setLeadId('')
    setAssignedUserId('')
    setChecklist([])
    setChecklistDraft('')
  }

  const isValid = title.trim().length > 0 && dueAt.length > 0

  async function handleSubmit() {
    if (!isValid) return
    await createTask.mutateAsync({
      title,
      dueAt: new Date(dueAt).toISOString(),
      leadId: leadId || undefined,
      assignedUserId: assignedUserId || undefined,
      checklistItems: checklist.length > 0 ? checklist : undefined,
    })
    resetForm()
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button>Nova tarefa</Button>} />
      <DialogContent className="max-h-[85vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Nova tarefa</DialogTitle>
        </DialogHeader>
        <div className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="task-title">Título *</Label>
            <Input id="task-title" required value={title} onChange={(e) => setTitle(e.target.value)} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="task-due">Prazo *</Label>
            <Input id="task-due" type="datetime-local" required value={dueAt} onChange={(e) => setDueAt(e.target.value)} />
          </div>

          <div className="space-y-2">
            <Label>Lead vinculado</Label>
            <Select value={leadId} onValueChange={(value) => setLeadId(value ?? '')}>
              <SelectTrigger className="w-full"><SelectValue placeholder="Nenhum" /></SelectTrigger>
              <SelectContent>
                {leads?.map((lead) => (
                  <SelectItem key={lead.id} value={lead.id}>{lead.name}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="space-y-2">
            <Label>Responsável</Label>
            <Select value={assignedUserId} onValueChange={(value) => setAssignedUserId(value ?? '')}>
              <SelectTrigger className="w-full"><SelectValue placeholder="Eu mesmo" /></SelectTrigger>
              <SelectContent>
                {users?.map((u) => (
                  <SelectItem key={u.id} value={u.id}>{u.name}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="space-y-2">
            <Label>Checklist</Label>
            <div className="flex gap-2">
              <Input
                value={checklistDraft}
                onChange={(e) => setChecklistDraft(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault()
                    addChecklistItem()
                  }
                }}
                placeholder="Adicionar item..."
              />
              <Button type="button" variant="outline" size="icon" onClick={addChecklistItem}>
                <Plus className="size-4" />
              </Button>
            </div>
            {checklist.length > 0 && (
              <ul className="space-y-1">
                {checklist.map((item, index) => (
                  <li key={index} className="flex items-center justify-between rounded-md border px-2 py-1 text-sm">
                    {item}
                    <Button type="button" variant="ghost" size="sm" onClick={() => removeChecklistItem(index)}>
                      <X className="size-3.5" />
                    </Button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>

        <DialogFooter>
          <Button onClick={handleSubmit} disabled={!isValid || createTask.isPending}>
            {createTask.isPending ? 'Criando...' : 'Criar tarefa'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
