import { useMemo, useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useAudit, useAuditActions } from '@/hooks/useAudit'
import { useUsers } from '@/hooks/useUsers'
import type { AuditFilters, AuditLogEntry } from '@/types/audit'
import { formatDateTime } from '@/utils/format'

const EMPTY: AuditFilters = {}

export function AuditPage() {
  const [draft, setDraft] = useState<AuditFilters>(EMPTY)
  const [filters, setFilters] = useState<AuditFilters>(EMPTY)
  const [expanded, setExpanded] = useState<string | null>(null)

  const { data, isPending, fetchNextPage, hasNextPage, isFetchingNextPage } = useAudit(filters)
  const { data: actions } = useAuditActions()
  const { data: users } = useUsers()

  const rows = useMemo(() => data?.pages.flatMap((p) => p.items) ?? [], [data])

  function apply() {
    setFilters(draft)
  }

  function reset() {
    setDraft(EMPTY)
    setFilters(EMPTY)
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Auditoria</h1>
        <p className="text-sm text-muted-foreground">
          Trilha imutável de quem fez o quê. Cada linha carrega o ator, o request&nbsp;id e o diff dos campos alterados.
        </p>
      </div>

      <div className="grid gap-3 rounded-lg border p-4 md:grid-cols-5">
        <select
          className="h-9 rounded-md border bg-transparent px-2 text-sm"
          value={draft.actorUserId ?? ''}
          onChange={(e) => setDraft({ ...draft, actorUserId: e.target.value || undefined })}
        >
          <option value="">Qualquer ator</option>
          {users?.map((u) => (
            <option key={u.id} value={u.id}>
              {u.name}
            </option>
          ))}
        </select>

        <select
          className="h-9 rounded-md border bg-transparent px-2 text-sm"
          value={draft.action ?? ''}
          onChange={(e) => setDraft({ ...draft, action: e.target.value || undefined })}
        >
          <option value="">Qualquer ação</option>
          {actions?.map((a) => (
            <option key={a.code} value={a.code}>
              {a.code}
            </option>
          ))}
        </select>

        <Input
          placeholder="Tipo de recurso (ex.: lead)"
          value={draft.resourceType ?? ''}
          onChange={(e) => setDraft({ ...draft, resourceType: e.target.value || undefined })}
        />

        <Input
          type="datetime-local"
          value={draft.from ?? ''}
          onChange={(e) => setDraft({ ...draft, from: e.target.value || undefined })}
        />
        <Input
          type="datetime-local"
          value={draft.to ?? ''}
          onChange={(e) => setDraft({ ...draft, to: e.target.value || undefined })}
        />

        <Input
          className="md:col-span-3"
          placeholder="request_id"
          value={draft.requestId ?? ''}
          onChange={(e) => setDraft({ ...draft, requestId: e.target.value || undefined })}
        />
        <div className="flex gap-2 md:col-span-2">
          <Button onClick={apply}>Filtrar</Button>
          <Button variant="ghost" onClick={reset}>
            Limpar
          </Button>
        </div>
      </div>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Quando</TableHead>
            <TableHead>Ator</TableHead>
            <TableHead>Ação</TableHead>
            <TableHead>Recurso</TableHead>
            <TableHead>Resumo</TableHead>
            <TableHead>request_id</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={6} className="text-center text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {!isPending && rows.length === 0 && (
            <TableRow>
              <TableCell colSpan={6} className="text-center text-muted-foreground">
                Nenhum evento para os filtros atuais.
              </TableCell>
            </TableRow>
          )}
          {rows.map((row) => (
            <AuditRow
              key={row.id}
              row={row}
              open={expanded === row.id}
              onToggle={() => setExpanded(expanded === row.id ? null : row.id)}
              onFilterRequestId={() => {
                const next = { ...filters, requestId: row.requestId ?? undefined }
                setDraft(next)
                setFilters(next)
              }}
            />
          ))}
        </TableBody>
      </Table>

      {hasNextPage && (
        <div className="flex justify-center">
          <Button variant="outline" onClick={() => fetchNextPage()} disabled={isFetchingNextPage}>
            {isFetchingNextPage ? 'Carregando...' : 'Carregar mais'}
          </Button>
        </div>
      )}
    </div>
  )
}

function AuditRow({
  row,
  open,
  onToggle,
  onFilterRequestId,
}: {
  row: AuditLogEntry
  open: boolean
  onToggle: () => void
  onFilterRequestId: () => void
}) {
  return (
    <>
      <TableRow className="cursor-pointer" onClick={onToggle}>
        <TableCell className="whitespace-nowrap">{formatDateTime(row.createdAt)}</TableCell>
        <TableCell>
          <div className="flex items-center gap-2">
            <span>{row.actorName ?? '—'}</span>
            <Badge variant={row.actingAsPlatformAdmin ? 'default' : 'secondary'}>{row.actorRole}</Badge>
          </div>
        </TableCell>
        <TableCell className="font-mono text-xs">{row.action}</TableCell>
        <TableCell className="text-xs text-muted-foreground">{row.resourceType}</TableCell>
        <TableCell>{row.summary}</TableCell>
        <TableCell>
          <button
            className="font-mono text-xs text-primary hover:underline"
            onClick={(e) => {
              e.stopPropagation()
              onFilterRequestId()
            }}
            title="Filtrar por este request_id"
          >
            {row.requestId?.slice(0, 12) ?? '—'}
          </button>
        </TableCell>
      </TableRow>
      {open && (
        <TableRow>
          <TableCell colSpan={6} className="bg-muted/40">
            <div className="grid gap-4 p-2 text-xs md:grid-cols-2">
              <DiffBlock title="Antes" value={row.before} />
              <DiffBlock title="Depois" value={row.after} />
              {!!row.metadata && <DiffBlock title="Metadata" value={row.metadata} />}
              <div className="space-y-1 text-muted-foreground md:col-span-2">
                <div>request_id: <span className="font-mono">{row.requestId ?? '—'}</span></div>
                <div>IP: {row.ip ?? '—'}</div>
                <div>User-Agent: {row.userAgent ?? '—'}</div>
              </div>
            </div>
          </TableCell>
        </TableRow>
      )}
    </>
  )
}

function DiffBlock({ title, value }: { title: string; value: unknown }) {
  return (
    <div>
      <div className="mb-1 font-semibold">{title}</div>
      <pre className="overflow-x-auto rounded bg-background p-2">
        {value == null ? '—' : JSON.stringify(value, null, 2)}
      </pre>
    </div>
  )
}
