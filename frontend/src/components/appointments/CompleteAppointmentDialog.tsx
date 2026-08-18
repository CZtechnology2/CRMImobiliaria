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
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { useCompleteAppointment } from '@/hooks/useAppointments'

export function CompleteAppointmentDialog({ appointmentId }: { appointmentId: string }) {
  const [open, setOpen] = useState(false)
  const [outcome, setOutcome] = useState('')
  const completeAppointment = useCompleteAppointment()

  async function handleSubmit() {
    if (!outcome.trim()) return
    await completeAppointment.mutateAsync({ id: appointmentId, outcome })
    setOutcome('')
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button size="sm" variant="outline">Concluir</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Registrar resultado</DialogTitle>
        </DialogHeader>
        <div className="space-y-2">
          <Label htmlFor="outcome">O que aconteceu?</Label>
          <Textarea id="outcome" rows={4} value={outcome} onChange={(e) => setOutcome(e.target.value)} />
        </div>
        <DialogFooter>
          <Button onClick={handleSubmit} disabled={!outcome.trim() || completeAppointment.isPending}>
            {completeAppointment.isPending ? 'Salvando...' : 'Concluir compromisso'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
