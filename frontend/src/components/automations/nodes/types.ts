import type { Node } from '@xyflow/react'

/** Payload que cada node custom do editor carrega em `data` — `onEdit`/`onDelete` são injetados pelo FlowCanvas ao montar os nodes. */
export interface AutomationNodeData extends Record<string, unknown> {
  kind: string | null
  config: Record<string, unknown>
  onEdit: () => void
  onDelete: () => void
}

export type AutomationFlowNodeType = Node<AutomationNodeData>
