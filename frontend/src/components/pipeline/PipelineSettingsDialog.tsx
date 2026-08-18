import { ArrowDown, ArrowUp, Settings2, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import {
  useCreatePipelineStage,
  useDeletePipelineStage,
  usePipelineStages,
  useReorderPipelineStages,
  useUpdatePipelineStage,
} from '@/hooks/usePipeline'
import type { PipelineStage } from '@/types/pipeline'

export function PipelineSettingsDialog() {
  const [open, setOpen] = useState(false)
  const { data: stages } = usePipelineStages()
  const createStage = useCreatePipelineStage()
  const updateStage = useUpdatePipelineStage()
  const reorderStages = useReorderPipelineStages()
  const deleteStage = useDeletePipelineStage()

  const [newName, setNewName] = useState('')
  const [deleteTarget, setDeleteTarget] = useState<PipelineStage | null>(null)
  const [reassignTo, setReassignTo] = useState('')

  async function handleAdd() {
    if (!newName.trim()) return
    await createStage.mutateAsync({ name: newName.trim() })
    setNewName('')
  }

  function move(index: number, direction: -1 | 1) {
    if (!stages) return
    const target = index + direction
    if (target < 0 || target >= stages.length) return
    const ordered = [...stages]
    const [item] = ordered.splice(index, 1)
    ordered.splice(target, 0, item)
    reorderStages.mutate(ordered.map((s) => s.id))
  }

  function toggleFlag(stage: PipelineStage, flag: 'isWon' | 'isLost' | 'isDefault') {
    updateStage.mutate({
      id: stage.id,
      payload: {
        name: stage.name,
        color: stage.color,
        isWon: flag === 'isWon' ? !stage.isWon : stage.isWon,
        isLost: flag === 'isLost' ? !stage.isLost : stage.isLost,
        isDefault: flag === 'isDefault' ? !stage.isDefault : stage.isDefault,
      },
    })
  }

  async function confirmDelete() {
    if (!deleteTarget || !reassignTo) return
    await deleteStage.mutateAsync({ id: deleteTarget.id, targetStageId: reassignTo })
    setDeleteTarget(null)
    setReassignTo('')
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button variant="outline"><Settings2 className="mr-1.5 size-4" />Etapas</Button>} />
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>Etapas do pipeline</DialogTitle>
          <DialogDescription>
            Marque uma etapa como "Ganho" ou "Perdido" para sincronizar automaticamente o status do lead ao movê-lo para lá.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-2">
          {stages?.map((stage, index) => (
            <div key={stage.id} className="flex flex-wrap items-center gap-2 rounded-md border p-2">
              <span className="size-3 shrink-0 rounded-full" style={{ backgroundColor: stage.color }} />
              <span className="min-w-0 flex-1 truncate text-sm font-medium">{stage.name}</span>
              {stage.isDefault && <span className="text-xs text-muted-foreground">Padrão</span>}
              <Button
                variant={stage.isWon ? 'default' : 'ghost'}
                size="sm"
                onClick={() => toggleFlag(stage, 'isWon')}
              >
                Ganho
              </Button>
              <Button
                variant={stage.isLost ? 'default' : 'ghost'}
                size="sm"
                onClick={() => toggleFlag(stage, 'isLost')}
              >
                Perdido
              </Button>
              <Button variant="ghost" size="icon" disabled={index === 0} onClick={() => move(index, -1)}>
                <ArrowUp className="size-4" />
              </Button>
              <Button variant="ghost" size="icon" disabled={index === stages.length - 1} onClick={() => move(index, 1)}>
                <ArrowDown className="size-4" />
              </Button>
              <Button variant="ghost" size="icon" onClick={() => setDeleteTarget(stage)}>
                <Trash2 className="size-4" />
              </Button>
            </div>
          ))}
        </div>

        <div className="flex items-end gap-2 border-t pt-4">
          <div className="flex-1 space-y-2">
            <Label htmlFor="newStageName">Nova etapa</Label>
            <Input id="newStageName" value={newName} onChange={(e) => setNewName(e.target.value)} placeholder="Ex.: Documentação" />
          </div>
          <Button onClick={handleAdd} disabled={createStage.isPending || !newName.trim()}>Adicionar</Button>
        </div>

        {deleteTarget && stages && (
          <div className="space-y-2 rounded-md border border-destructive/40 p-3">
            <p className="text-sm">Mova os leads de "{deleteTarget.name}" para outra etapa antes de excluí-la:</p>
            <Select value={reassignTo} onValueChange={(value) => setReassignTo(value ?? '')}>
              <SelectTrigger className="w-full"><SelectValue placeholder="Selecione a etapa de destino" /></SelectTrigger>
              <SelectContent>
                {stages.filter((s) => s.id !== deleteTarget.id).map((s) => (
                  <SelectItem key={s.id} value={s.id}>{s.name}</SelectItem>
                ))}
              </SelectContent>
            </Select>
            <div className="flex justify-end gap-2">
              <Button variant="ghost" size="sm" onClick={() => setDeleteTarget(null)}>Cancelar</Button>
              <Button variant="destructive" size="sm" disabled={!reassignTo} onClick={confirmDelete}>Excluir etapa</Button>
            </div>
          </div>
        )}

        <DialogFooter>
          <Button variant="outline" onClick={() => setOpen(false)}>Fechar</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
