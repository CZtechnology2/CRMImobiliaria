import { Check, Copy, X } from 'lucide-react'
import { useState } from 'react'
import { AppointmentDialog } from '@/components/appointments/AppointmentDialog'
import { CompleteAppointmentDialog } from '@/components/appointments/CompleteAppointmentDialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useAppointments, useCancelAppointment } from '@/hooks/useAppointments'
import { useAuth } from '@/store/auth-store'
import { APPOINTMENT_STATUS_LABELS, APPOINTMENT_TYPE_LABELS, type AppointmentStatus } from '@/types/appointment'
import { formatDateTime } from '@/utils/format'

const STATUS_OPTIONS = Object.keys(APPOINTMENT_STATUS_LABELS) as AppointmentStatus[]
const API_BASE_URL = (import.meta.env.VITE_API_URL as string | undefined) ?? `${window.location.origin}/api/v1`

const STATUS_VARIANT: Record<AppointmentStatus, 'default' | 'secondary' | 'destructive' | 'outline'> = {
  SCHEDULED: 'secondary',
  COMPLETED: 'default',
  CANCELED: 'destructive',
}

export function AgendaPage() {
  const [status, setStatus] = useState<string>('SCHEDULED')
  const { data: appointments, isPending } = useAppointments({ status: status === 'all' ? undefined : (status as AppointmentStatus) })
  const cancelAppointment = useCancelAppointment()
  const { user } = useAuth()
  const [copied, setCopied] = useState(false)

  const calendarUrl = user?.calendarToken ? `${API_BASE_URL}/appointments/calendar/${user.calendarToken}.ics` : null

  async function handleCopy() {
    if (!calendarUrl) return
    await navigator.clipboard.writeText(calendarUrl)
    setCopied(true)
    setTimeout(() => setCopied(false), 1500)
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Agenda</h1>
          <p className="text-sm text-muted-foreground">Visitas, ligações, reuniões e propostas.</p>
        </div>
        <AppointmentDialog />
      </div>

      {calendarUrl && (
        <Card>
          <CardHeader>
            <CardTitle className="text-sm">Assinar no Google Calendar / Outlook</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="flex items-center justify-between gap-2 rounded-md border p-3">
              <code className="truncate text-xs">{calendarUrl}</code>
              <Button variant="ghost" size="sm" onClick={handleCopy}>
                {copied ? <Check className="mr-1.5 size-3.5" /> : <Copy className="mr-1.5 size-3.5" />}
                {copied ? 'Copiado' : 'Copiar'}
              </Button>
            </div>
          </CardContent>
        </Card>
      )}

      <Select value={status} onValueChange={(value) => setStatus(value ?? 'all')}>
        <SelectTrigger className="w-48"><SelectValue placeholder="Status" /></SelectTrigger>
        <SelectContent>
          <SelectItem value="all">Todos os status</SelectItem>
          {STATUS_OPTIONS.map((s) => (
            <SelectItem key={s} value={s}>{APPOINTMENT_STATUS_LABELS[s]}</SelectItem>
          ))}
        </SelectContent>
      </Select>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Quando</TableHead>
            <TableHead>Tipo</TableHead>
            <TableHead>Título</TableHead>
            <TableHead>Lead</TableHead>
            <TableHead>Responsável</TableHead>
            <TableHead>Status</TableHead>
            <TableHead>Ações</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={7} className="text-center text-muted-foreground">Carregando...</TableCell>
            </TableRow>
          )}
          {!isPending && appointments?.length === 0 && (
            <TableRow>
              <TableCell colSpan={7} className="text-center text-muted-foreground">Nenhum compromisso encontrado.</TableCell>
            </TableRow>
          )}
          {appointments?.map((appointment) => (
            <TableRow key={appointment.id}>
              <TableCell>{formatDateTime(appointment.startAt)}</TableCell>
              <TableCell>{APPOINTMENT_TYPE_LABELS[appointment.type]}</TableCell>
              <TableCell className="font-medium">{appointment.title}</TableCell>
              <TableCell>{appointment.lead?.label ?? '—'}</TableCell>
              <TableCell>{appointment.responsible.label}</TableCell>
              <TableCell><Badge variant={STATUS_VARIANT[appointment.status]}>{APPOINTMENT_STATUS_LABELS[appointment.status]}</Badge></TableCell>
              <TableCell>
                {appointment.status === 'SCHEDULED' && (
                  <div className="flex gap-2">
                    <CompleteAppointmentDialog appointmentId={appointment.id} />
                    <Button size="sm" variant="ghost" onClick={() => cancelAppointment.mutate(appointment.id)}>
                      <X className="size-3.5" />
                    </Button>
                  </div>
                )}
                {appointment.status === 'COMPLETED' && appointment.outcome && (
                  <span className="text-xs text-muted-foreground">{appointment.outcome}</span>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  )
}
