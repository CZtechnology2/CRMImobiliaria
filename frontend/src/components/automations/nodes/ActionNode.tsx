import { Handle, Position, type NodeProps } from '@xyflow/react'
import { PlayCircle, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { AUTOMATION_ACTION_LABELS, type AutomationActionKind } from '@/types/automation'
import type { AutomationFlowNodeType } from './types'

function summarize(kind: AutomationActionKind, config: Record<string, unknown>): string | null {
  switch (kind) {
    case 'CREATE_TASK':
      return (config.title as string) || null
    case 'SEND_EMAIL':
      return (config.subject as string) || null
    case 'SEND_WHATSAPP':
    case 'RUN_AI':
      return (config.message as string) || (config.prompt as string) || null
    case 'WEBHOOK':
      return (config.url as string) || null
    case 'WAIT': {
      const parts: string[] = []
      if (config.hours) parts.push(`${config.hours}h`)
      if (config.minutes) parts.push(`${config.minutes}min`)
      if (config.seconds) parts.push(`${config.seconds}s`)
      return parts.length ? parts.join(' ') : null
    }
    default:
      return null
  }
}

export function ActionNode({ data, selected }: NodeProps<AutomationFlowNodeType>) {
  const kind = data.kind as AutomationActionKind | null
  const summary = kind ? summarize(kind, data.config) : null

  return (
    <div
      className={`group relative min-w-52 cursor-pointer rounded-lg border-2 bg-card px-3 py-2 shadow-sm ${selected ? 'border-primary' : 'border-sky-500/60'}`}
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
      <div className="flex items-center gap-1.5 text-xs font-medium text-sky-600 dark:text-sky-400">
        <PlayCircle className="size-3.5" />
        Ação
      </div>
      <p className="mt-1 text-sm font-medium">{kind ? AUTOMATION_ACTION_LABELS[kind] : 'Clique para configurar'}</p>
      {summary && <p className="truncate text-xs text-muted-foreground">{summary}</p>}
      <Handle type="target" position={Position.Top} />
      <Handle type="source" position={Position.Bottom} />
    </div>
  )
}
