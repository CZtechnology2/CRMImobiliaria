import { useState } from 'react'
import { ChevronDown, ChevronRight } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { useAutomationExecutions, useAutomationExecutionsRealtime } from '@/hooks/useAutomations'
import { AUTOMATION_EXECUTION_STATUS_LABELS, type AutomationExecution, type AutomationExecutionStatus } from '@/types/automation'
import { formatDateTime } from '@/utils/format'

const STATUS_VARIANT: Record<AutomationExecutionStatus, 'default' | 'secondary' | 'destructive' | 'outline'> = {
  RUNNING: 'secondary',
  WAITING: 'outline',
  COMPLETED: 'default',
  FAILED: 'destructive',
}

export function ExecutionLogPanel({ flowId }: { flowId: string | undefined }) {
  const { data: executions, isPending } = useAutomationExecutions(flowId)
  useAutomationExecutionsRealtime(flowId)
  const [expandedId, setExpandedId] = useState<string | null>(null)

  return (
    <div className="space-y-2">
      <h2 className="text-sm font-medium">Log de execuções</h2>
      {isPending && <p className="text-sm text-muted-foreground">Carregando...</p>}
      {executions?.length === 0 && (
        <p className="text-sm text-muted-foreground">Nenhuma execução ainda — ative o fluxo e dispare o gatilho configurado.</p>
      )}
      <div className="space-y-1.5">
        {executions?.map((execution) => (
          <ExecutionRow
            key={execution.id}
            execution={execution}
            expanded={expandedId === execution.id}
            onToggle={() => setExpandedId((current) => (current === execution.id ? null : execution.id))}
          />
        ))}
      </div>
    </div>
  )
}

function ExecutionRow({ execution, expanded, onToggle }: { execution: AutomationExecution; expanded: boolean; onToggle: () => void }) {
  return (
    <div className="rounded-md border">
      <button type="button" className="flex w-full items-center gap-2 px-3 py-2 text-left text-sm" onClick={onToggle}>
        {expanded ? <ChevronDown className="size-4 shrink-0" /> : <ChevronRight className="size-4 shrink-0" />}
        <Badge variant={STATUS_VARIANT[execution.status]}>{AUTOMATION_EXECUTION_STATUS_LABELS[execution.status]}</Badge>
        <span className="text-muted-foreground">{formatDateTime(execution.startedAt)}</span>
        {execution.error && <span className="truncate text-xs text-destructive">{execution.error}</span>}
      </button>
      {expanded && (
        <div className="space-y-1.5 border-t px-3 py-2">
          {execution.steps.length === 0 && <p className="text-xs text-muted-foreground">Nenhum node executado ainda.</p>}
          {execution.steps.map((step) => (
            <div key={step.id} className="flex items-start gap-2 text-xs">
              <Badge variant={step.status === 'COMPLETED' ? 'default' : 'destructive'} className="shrink-0">
                {step.nodeType}
              </Badge>
              <div className="min-w-0 flex-1">
                <p className="truncate text-muted-foreground">node: {step.nodeId}</p>
                {step.output && <p className="truncate">saída: {step.output}</p>}
                {step.error && <p className="truncate text-destructive">erro: {step.error}</p>}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
