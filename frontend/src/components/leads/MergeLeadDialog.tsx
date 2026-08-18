import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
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
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useLeads, useMergeLeads } from '@/hooks/useLeads'

export function MergeLeadDialog({ leadId }: { leadId: string }) {
  const [open, setOpen] = useState(false)
  const [targetId, setTargetId] = useState('')
  const { data: leads } = useLeads({})
  const mergeLeads = useMergeLeads()
  const navigate = useNavigate()

  const candidates = (leads ?? []).filter((lead) => lead.id !== leadId && lead.status !== 'MERGED')

  async function handleMerge() {
    if (!targetId) return
    await mergeLeads.mutateAsync({ sourceId: leadId, targetId })
    setOpen(false)
    navigate(`/leads/${targetId}`, { replace: true })
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button variant="outline" size="sm">Mesclar duplicado</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Mesclar lead duplicado</DialogTitle>
          <DialogDescription>
            Este lead será marcado como mesclado e suas notas, anexos e etiquetas serão movidos para o lead escolhido.
          </DialogDescription>
        </DialogHeader>
        <Select value={targetId} onValueChange={(value) => setTargetId(value ?? '')}>
          <SelectTrigger className="w-full"><SelectValue placeholder="Selecione o lead principal" /></SelectTrigger>
          <SelectContent>
            {candidates.map((lead) => (
              <SelectItem key={lead.id} value={lead.id}>{lead.name}</SelectItem>
            ))}
          </SelectContent>
        </Select>
        <DialogFooter>
          <Button onClick={handleMerge} disabled={!targetId || mergeLeads.isPending}>
            {mergeLeads.isPending ? 'Mesclando...' : 'Mesclar'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
