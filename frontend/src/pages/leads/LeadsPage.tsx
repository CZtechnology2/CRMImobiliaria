import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { ImportLeadsDialog } from '@/components/leads/ImportLeadsDialog'
import { LeadDialog } from '@/components/leads/LeadDialog'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useLeads } from '@/hooks/useLeads'
import { useAuth } from '@/store/auth-store'
import { LEAD_SOURCE_LABELS, LEAD_STATUS_LABELS, type LeadStatus } from '@/types/lead'

const STATUS_OPTIONS = Object.keys(LEAD_STATUS_LABELS) as LeadStatus[]

export function LeadsPage() {
  const [status, setStatus] = useState<string>('all')
  const [search, setSearch] = useState('')
  const { data: leads, isPending } = useLeads({
    status: status === 'all' ? undefined : (status as LeadStatus),
    search: search || undefined,
  })
  const { hasPermission } = useAuth()

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Leads</h1>
          <p className="text-sm text-muted-foreground">Todos os leads da sua imobiliária.</p>
        </div>
        {hasPermission('LEAD_CREATE') && (
          <div className="flex gap-2">
            <ImportLeadsDialog />
            <LeadDialog />
          </div>
        )}
      </div>

      <div className="flex gap-3">
        <Input placeholder="Buscar por nome, e-mail ou telefone..." value={search} onChange={(e) => setSearch(e.target.value)} className="max-w-xs" />
        <Select value={status} onValueChange={(value) => setStatus(value ?? 'all')}>
          <SelectTrigger className="w-48"><SelectValue placeholder="Status" /></SelectTrigger>
          <SelectContent>
            <SelectItem value="all">Todos os status</SelectItem>
            {STATUS_OPTIONS.map((s) => (
              <SelectItem key={s} value={s}>{LEAD_STATUS_LABELS[s]}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Nome</TableHead>
            <TableHead>Status</TableHead>
            <TableHead>Origem</TableHead>
            <TableHead>Responsável</TableHead>
            <TableHead>Cidade</TableHead>
            <TableHead>Etiquetas</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={6} className="text-center text-muted-foreground">Carregando...</TableCell>
            </TableRow>
          )}
          {!isPending && leads?.length === 0 && (
            <TableRow>
              <TableCell colSpan={6} className="text-center text-muted-foreground">
                Nenhum lead encontrado{search || status !== 'all' ? ' para esse filtro' : ''}.
              </TableCell>
            </TableRow>
          )}
          {leads?.map((lead) => (
            <TableRow key={lead.id} className="cursor-pointer hover:bg-accent/50">
              <TableCell>
                <Link to={`/leads/${lead.id}`} className="font-medium hover:underline">{lead.name}</Link>
              </TableCell>
              <TableCell><Badge variant="outline">{LEAD_STATUS_LABELS[lead.status]}</Badge></TableCell>
              <TableCell>{LEAD_SOURCE_LABELS[lead.source]}</TableCell>
              <TableCell>{lead.responsible?.label ?? '—'}</TableCell>
              <TableCell>{lead.city ?? '—'}</TableCell>
              <TableCell className="flex gap-1">
                {lead.tags.map((tag) => (
                  <Badge key={tag.id} style={{ backgroundColor: tag.color, color: '#fff' }}>{tag.name}</Badge>
                ))}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  )
}
