import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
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
import { useCreateAppointment } from '@/hooks/useAppointments'
import { useLeads } from '@/hooks/useLeads'
import { useUsers } from '@/hooks/useUsers'
import { APPOINTMENT_TYPE_LABELS, type AppointmentType } from '@/types/appointment'

const APPOINTMENT_TYPES = Object.keys(APPOINTMENT_TYPE_LABELS) as AppointmentType[]

/** Formata "agora" no formato que <input type="datetime-local"> espera (fuso local, sem segundos). */
function nowAsDatetimeLocal(): string {
  const now = new Date()
  const tzOffsetMs = now.getTimezoneOffset() * 60_000
  return new Date(now.getTime() - tzOffsetMs).toISOString().slice(0, 16)
}

const schema = z.object({
  type: z.enum(APPOINTMENT_TYPES as [string, ...string[]], { message: 'Selecione o tipo' }),
  title: z.string().min(2, 'Informe o título'),
  startAt: z.string().min(1, 'Informe data e hora')
    .refine((v) => new Date(v).getTime() >= Date.now(), 'Não pode ser no passado'),
  location: z.string().optional(),
  leadId: z.string().optional(),
  responsibleUserId: z.string().optional(),
  reminderMinutesBefore: z.string().optional(),
})

type FormValues = z.infer<typeof schema>

export function AppointmentDialog() {
  const [open, setOpen] = useState(false)
  const createAppointment = useCreateAppointment()
  const { data: leads } = useLeads({})
  const { data: users } = useUsers()

  const { register, control, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { reminderMinutesBefore: '30' },
  })

  async function onSubmit(values: FormValues) {
    await createAppointment.mutateAsync({
      type: values.type as AppointmentType,
      title: values.title,
      startAt: new Date(values.startAt).toISOString(),
      location: values.location || undefined,
      leadId: values.leadId || undefined,
      responsibleUserId: values.responsibleUserId || undefined,
      reminderMinutesBefore: values.reminderMinutesBefore ? Number(values.reminderMinutesBefore) : undefined,
    })
    reset()
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button>Novo compromisso</Button>} />
      <DialogContent className="max-h-[85vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Novo compromisso</DialogTitle>
        </DialogHeader>
        <form className="space-y-4" onSubmit={handleSubmit(onSubmit)}>
          <div className="space-y-2">
            <Label>Tipo</Label>
            <Controller
              control={control}
              name="type"
              render={({ field }) => (
                <Select value={field.value} onValueChange={field.onChange}>
                  <SelectTrigger className="w-full"><SelectValue placeholder="Selecione o tipo" /></SelectTrigger>
                  <SelectContent>
                    {APPOINTMENT_TYPES.map((type) => (
                      <SelectItem key={type} value={type}>{APPOINTMENT_TYPE_LABELS[type]}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
            />
            {errors.type && <p className="text-sm text-destructive">{errors.type.message}</p>}
          </div>

          <div className="space-y-2">
            <Label htmlFor="title">Título</Label>
            <Input id="title" placeholder="Ex.: Visita ao apartamento" {...register('title')} />
            {errors.title && <p className="text-sm text-destructive">{errors.title.message}</p>}
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div className="space-y-2">
              <Label htmlFor="startAt">Data e hora</Label>
              <Input id="startAt" type="datetime-local" min={nowAsDatetimeLocal()} {...register('startAt')} />
              {errors.startAt && <p className="text-sm text-destructive">{errors.startAt.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="reminderMinutesBefore">Lembrete (min. antes)</Label>
              <Input id="reminderMinutesBefore" type="number" min={0} {...register('reminderMinutesBefore')} />
            </div>
          </div>

          <div className="space-y-2">
            <Label htmlFor="location">Local</Label>
            <Input id="location" {...register('location')} />
          </div>

          <div className="space-y-2">
            <Label>Lead vinculado</Label>
            <Controller
              control={control}
              name="leadId"
              render={({ field }) => (
                <Select value={field.value} onValueChange={field.onChange}>
                  <SelectTrigger className="w-full"><SelectValue placeholder="Nenhum" /></SelectTrigger>
                  <SelectContent>
                    {leads?.map((lead) => (
                      <SelectItem key={lead.id} value={lead.id}>{lead.name}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
            />
          </div>

          <div className="space-y-2">
            <Label>Responsável</Label>
            <Controller
              control={control}
              name="responsibleUserId"
              render={({ field }) => (
                <Select value={field.value} onValueChange={field.onChange}>
                  <SelectTrigger className="w-full"><SelectValue placeholder="Eu mesmo" /></SelectTrigger>
                  <SelectContent>
                    {users?.map((u) => (
                      <SelectItem key={u.id} value={u.id}>{u.name}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
            />
          </div>

          <DialogFooter>
            <Button type="submit" disabled={isSubmitting}>
              {isSubmitting ? 'Agendando...' : 'Agendar'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
