import { Handle, Position, type NodeProps } from '@xyflow/react'
import { GitBranch, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { AUTOMATION_OPERATOR_LABELS, type AutomationConditionOperator } from '@/types/automation'
import type { AutomationFlowNodeType } from './types'

export function ConditionNode({ data, selected }: NodeProps<AutomationFlowNodeType>) {
  const field = data.config.field as string | undefined
  const operator = data.config.operator as AutomationConditionOperator | undefined
  const value = data.config.value as string | undefined

  return (
    <div
      className={`group relative min-w-52 cursor-pointer rounded-lg border-2 bg-card px-3 py-2 shadow-sm ${selected ? 'border-primary' : 'border-amber-500/60'}`}
      onClick={data.onEdit}
    >
      <Button
        variant="ghost"
        size="icon-xs"
        className="absolute top-1 right-1 opacity-0 group-hover:opacity-100"
        onClick={(e) => {
          e.stopPropagation()
          data.onDelete()
        }}
      >
        <X className="size-3" />
      </Button>
      <div className="flex items-center gap-1.5 text-xs font-medium text-amber-600 dark:text-amber-400">
        <GitBranch className="size-3.5" />
        Condição
      </div>
      <p className="mt-1 text-sm">
        {field ? (
          <>
            <span className="font-medium">{field}</span> {operator ? AUTOMATION_OPERATOR_LABELS[operator] : '?'}{' '}
            {value !== undefined && value !== '' && <span className="font-medium">"{value}"</span>}
          </>
        ) : (
          'Clique para configurar'
        )}
      </p>
      <Handle type="target" position={Position.Top} />
      <Handle type="source" position={Position.Bottom} id="true" style={{ left: '30%' }} />
      <Handle type="source" position={Position.Bottom} id="false" style={{ left: '70%' }} />
      <div className="mt-1 flex justify-between px-1 text-[10px] text-muted-foreground">
        <span>Sim</span>
        <span>Não</span>
      </div>
    </div>
  )
}
