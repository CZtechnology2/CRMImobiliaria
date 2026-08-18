import { useMemo, useRef, useState } from 'react'
import { ArrowLeft } from 'lucide-react'
import { useNavigate, useParams } from 'react-router-dom'
import { ExecutionLogPanel } from '@/components/automations/ExecutionLogPanel'
import { FlowCanvas } from '@/components/automations/FlowCanvas'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useActivateAutomationFlow, useAutomationFlow, useDeactivateAutomationFlow, useUpdateAutomationFlow } from '@/hooks/useAutomations'
import { useAuth } from '@/store/auth-store'
import { AUTOMATION_TRIGGER_LABELS, type AutomationFlow, type AutomationFlowDefinition, type AutomationTriggerType } from '@/types/automation'

const TRIGGER_TYPES = Object.keys(AUTOMATION_TRIGGER_LABELS) as AutomationTriggerType[]
const EMPTY_DEFINITION: AutomationFlowDefinition = { nodes: [], edges: [] }

function parseDefinition(raw: string): AutomationFlowDefinition {
  try {
    const parsed = JSON.parse(raw)
    return { nodes: parsed.nodes ?? [], edges: parsed.edges ?? [] }
  } catch {
    return EMPTY_DEFINITION
  }
}

export function AutomationEditorPage() {
  const { id } = useParams<{ id: string }>()
  const { data: flow, isPending } = useAutomationFlow(id)

  if (isPending || !flow) {
    return <p className="text-sm text-muted-foreground">Carregando...</p>
  }

  return <AutomationEditorForm key={flow.id} flow={flow} />
}

function AutomationEditorForm({ flow }: { flow: AutomationFlow }) {
  const navigate = useNavigate()
  const { hasPermission } = useAuth()
  const canManage = hasPermission('AUTOMATION_MANAGE')

  const [name, setName] = useState(flow.name)
  const [triggerType, setTriggerType] = useState<AutomationTriggerType>(flow.triggerType)
  const initialDefinition = useMemo(() => parseDefinition(flow.definition), [flow.definition])
  const definitionRef = useRef<AutomationFlowDefinition>(initialDefinition)

  const updateFlow = useUpdateAutomationFlow(flow.id)
  const activate = useActivateAutomationFlow(flow.id)
  const deactivate = useDeactivateAutomationFlow(flow.id)

  async function handleSave() {
    await updateFlow.mutateAsync({
      name,
      description: flow.description ?? undefined,
      triggerType,
      definition: JSON.stringify(definitionRef.current),
    })
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-3">
          <Button variant="ghost" size="sm" onClick={() => navigate('/automations')}>
            <ArrowLeft className="mr-1.5 size-4" />
            Voltar
          </Button>
          <Input value={name} onChange={(e) => setName(e.target.value)} className="w-64" disabled={!canManage} />
          <Select value={triggerType} onValueChange={(value) => setTriggerType(value as AutomationTriggerType)} disabled={!canManage}>
            <SelectTrigger className="w-56">
              <SelectValue>{(value: AutomationTriggerType) => AUTOMATION_TRIGGER_LABELS[value]}</SelectValue>
            </SelectTrigger>
            <SelectContent>
              {TRIGGER_TYPES.map((t) => (
                <SelectItem key={t} value={t}>
                  {AUTOMATION_TRIGGER_LABELS[t]}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        {canManage && (
          <div className="flex gap-2">
            <Button
              variant={flow.active ? 'outline' : 'default'}
              onClick={() => (flow.active ? deactivate.mutate() : activate.mutate())}
              disabled={activate.isPending || deactivate.isPending}
            >
              {flow.active ? 'Desativar' : 'Ativar'}
            </Button>
            <Button onClick={handleSave} disabled={updateFlow.isPending}>
              Salvar
            </Button>
          </div>
        )}
      </div>

      <FlowCanvas
        initialDefinition={initialDefinition}
        triggerType={triggerType}
        onDefinitionChange={(definition) => {
          definitionRef.current = definition
        }}
      />

      <ExecutionLogPanel flowId={flow.id} />
    </div>
  )
}
