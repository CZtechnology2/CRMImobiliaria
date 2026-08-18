import { Plus } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import {
  useActivateAutomationFlow,
  useAutomationFlows,
  useCreateAutomationFlow,
  useDeactivateAutomationFlow,
  useDeleteAutomationFlow,
} from '@/hooks/useAutomations'
import { useAuth } from '@/store/auth-store'
import { AUTOMATION_TRIGGER_LABELS, type AutomationFlow } from '@/types/automation'
import { formatDateTime } from '@/utils/format'

const BLANK_FLOW_DEFINITION = JSON.stringify({
  nodes: [{ id: 't1', type: 'TRIGGER', kind: 'LEAD_CREATED', config: {}, position: { x: 250, y: 40 } }],
  edges: [],
})

export function AutomationsListPage() {
  const navigate = useNavigate()
  const { data: flows, isPending } = useAutomationFlows()
  const createFlow = useCreateAutomationFlow()
  const deleteFlow = useDeleteAutomationFlow()
  const { hasPermission } = useAuth()

  async function handleCreate() {
    const flow = await createFlow.mutateAsync({
      name: 'Novo fluxo',
      triggerType: 'LEAD_CREATED',
      definition: BLANK_FLOW_DEFINITION,
    })
    navigate(`/automations/${flow.id}`)
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Automações</h1>
          <p className="text-sm text-muted-foreground">Fluxos visuais gatilho → condição → ação, executados automaticamente.</p>
        </div>
        {hasPermission('AUTOMATION_MANAGE') && (
          <Button onClick={handleCreate} disabled={createFlow.isPending}>
            <Plus className="mr-1.5 size-4" />
            Novo fluxo
          </Button>
        )}
      </div>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Nome</TableHead>
            <TableHead>Gatilho</TableHead>
            <TableHead>Status</TableHead>
            <TableHead>Criado em</TableHead>
            <TableHead className="text-right">Ações</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={5} className="text-center text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {flows?.length === 0 && (
            <TableRow>
              <TableCell colSpan={5} className="text-center text-muted-foreground">
                Nenhum fluxo criado ainda.
              </TableCell>
            </TableRow>
          )}
          {flows?.map((flow) => (
            <FlowRow key={flow.id} flow={flow} onDelete={() => deleteFlow.mutate(flow.id)} onOpen={() => navigate(`/automations/${flow.id}`)} />
          ))}
        </TableBody>
      </Table>
    </div>
  )
}

function FlowRow({ flow, onDelete, onOpen }: { flow: AutomationFlow; onDelete: () => void; onOpen: () => void }) {
  const activate = useActivateAutomationFlow(flow.id)
  const deactivate = useDeactivateAutomationFlow(flow.id)
  const { hasPermission } = useAuth()
  const canManage = hasPermission('AUTOMATION_MANAGE')

  return (
    <TableRow className="cursor-pointer" onClick={onOpen}>
      <TableCell className="font-medium">{flow.name}</TableCell>
      <TableCell>{AUTOMATION_TRIGGER_LABELS[flow.triggerType]}</TableCell>
      <TableCell onClick={(e) => e.stopPropagation()}>
        <Badge
          variant={flow.active ? 'default' : 'secondary'}
          className={canManage ? 'cursor-pointer' : undefined}
          onClick={() => canManage && (flow.active ? deactivate.mutate() : activate.mutate())}
        >
          {flow.active ? 'Ativo' : 'Inativo'}
        </Badge>
      </TableCell>
      <TableCell>{formatDateTime(flow.createdAt)}</TableCell>
      <TableCell className="text-right" onClick={(e) => e.stopPropagation()}>
        {canManage && (
          <Button variant="ghost" size="sm" onClick={onDelete}>
            Excluir
          </Button>
        )}
      </TableCell>
    </TableRow>
  )
}
