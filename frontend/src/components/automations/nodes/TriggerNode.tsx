import { Handle, Position, type NodeProps } from '@xyflow/react'
import { Zap } from 'lucide-react'
import { AUTOMATION_TRIGGER_LABELS, type AutomationTriggerType } from '@/types/automation'
import type { AutomationFlowNodeType } from './types'

export function TriggerNode({ data, selected }: NodeProps<AutomationFlowNodeType>) {
  const trigger = data.kind as AutomationTriggerType | null

  return (
    <div
      className={`min-w-48 rounded-lg border-2 bg-card px-3 py-2 shadow-sm ${selected ? 'border-primary' : 'border-emerald-500/60'}`}
    >
      <div className="flex items-center gap-1.5 text-xs font-medium text-emerald-600 dark:text-emerald-400">
        <Zap className="size-3.5" />
        Gatilho
      </div>
      <p className="mt-1 text-sm font-medium">{trigger ? AUTOMATION_TRIGGER_LABELS[trigger] : 'Selecione o gatilho'}</p>
      <Handle type="source" position={Position.Bottom} />
    </div>
  )
}
