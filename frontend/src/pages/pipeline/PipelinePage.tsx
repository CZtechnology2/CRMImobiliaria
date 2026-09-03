import {
  DndContext,
  DragOverlay,
  PointerSensor,
  useDraggable,
  useDroppable,
  useSensor,
  useSensors,
  type DragEndEvent,
  type DragStartEvent,
} from '@dnd-kit/core'
import { useState, type CSSProperties } from 'react'
import { Link } from 'react-router-dom'
import { Badge } from '@/components/ui/badge'
import { DistributionRulesDialog } from '@/components/pipeline/DistributionRulesDialog'
import { PipelineSettingsDialog } from '@/components/pipeline/PipelineSettingsDialog'
import { useMoveLeadStage, usePipelineBoard, usePipelineRealtime } from '@/hooks/usePipeline'
import { useAuth } from '@/store/auth-store'
import type { LeadRecord } from '@/types/lead'
import type { PipelineColumn } from '@/types/pipeline'

function LeadCardView({ lead }: { lead: LeadRecord }) {
  return (
    // O card inteiro é clicável (não só o nome) — o dnd-kit só ativa o arrastar
    // depois de um `distance` mínimo de movimento (ver `activationConstraint` em
    // `PipelinePage`), então um clique parado continua navegando normalmente.
    <Link to={`/leads/${lead.id}`} className="block rounded-md border bg-card p-3 text-sm shadow-sm hover:bg-accent/30">
      <span className="font-medium hover:underline">{lead.name}</span>
      <div className="mt-1 text-xs text-muted-foreground">{lead.city ?? 'Sem cidade'}</div>
      {(lead.responsible ?? lead.tags.length > 0) && (
        <div className="mt-2 flex flex-wrap gap-1">
          {lead.responsible && <Badge variant="outline">{lead.responsible.label}</Badge>}
          {lead.tags.map((tag) => (
            <Badge key={tag.id} style={{ backgroundColor: tag.color, color: '#fff' }}>{tag.name}</Badge>
          ))}
        </div>
      )}
    </Link>
  )
}

function DraggableLeadCard({ lead }: { lead: LeadRecord }) {
  const { attributes, listeners, setNodeRef, transform, isDragging } = useDraggable({ id: lead.id })
  const style: CSSProperties | undefined = transform
    ? { transform: `translate3d(${transform.x}px, ${transform.y}px, 0)`, opacity: isDragging ? 0.4 : 1, zIndex: isDragging ? 10 : undefined }
    : undefined
  return (
    <div ref={setNodeRef} style={style} {...listeners} {...attributes} className="touch-none">
      <LeadCardView lead={lead} />
    </div>
  )
}

function Column({ column }: { column: PipelineColumn }) {
  const { setNodeRef, isOver } = useDroppable({ id: column.stageId })
  return (
    <div className="flex w-72 shrink-0 flex-col rounded-lg border bg-muted/30">
      <div className="flex items-center justify-between border-b px-3 py-2">
        <div className="flex items-center gap-2">
          <span className="size-2 rounded-full" style={{ backgroundColor: column.color }} />
          <span className="text-sm font-medium">{column.name}</span>
        </div>
        <Badge variant="secondary">{column.leads.length}</Badge>
      </div>
      <div
        ref={setNodeRef}
        className={`flex-1 space-y-2 overflow-y-auto p-2 transition-colors ${isOver ? 'bg-accent/50' : ''}`}
        style={{ minHeight: 140 }}
      >
        {column.leads.map((lead) => (
          <DraggableLeadCard key={lead.id} lead={lead} />
        ))}
      </div>
    </div>
  )
}

export function PipelinePage() {
  const { data: board, isPending } = usePipelineBoard()
  const moveLeadStage = useMoveLeadStage()
  usePipelineRealtime()
  const { hasPermission } = useAuth()
  const [activeLead, setActiveLead] = useState<LeadRecord | null>(null)

  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 8 } }))

  function handleDragStart(event: DragStartEvent) {
    const lead = board?.columns.flatMap((c) => c.leads).find((l) => l.id === event.active.id)
    setActiveLead(lead ?? null)
  }

  function handleDragEnd(event: DragEndEvent) {
    setActiveLead(null)
    const { active, over } = event
    if (!over || !board) return

    const stageId = String(over.id)
    const leadId = String(active.id)

    const sourceColumn = board.columns.find((c) => c.leads.some((l) => l.id === leadId))
    if (sourceColumn?.stageId === stageId) return

    const targetColumn = board.columns.find((c) => c.stageId === stageId)
    if (!targetColumn) return

    moveLeadStage.mutate({ leadId, stageId, position: targetColumn.leads.length })
  }

  return (
    <div className="flex h-full flex-col space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Pipeline</h1>
          <p className="text-sm text-muted-foreground">Arraste os cards entre as etapas para atualizar o funil.</p>
        </div>
        {hasPermission('PIPELINE_MANAGE') && (
          <div className="flex gap-2">
            <DistributionRulesDialog />
            <PipelineSettingsDialog />
          </div>
        )}
      </div>

      {isPending && <p className="text-sm text-muted-foreground">Carregando...</p>}

      {board && (
        <DndContext sensors={sensors} onDragStart={handleDragStart} onDragEnd={handleDragEnd}>
          <div className="flex flex-1 gap-3 overflow-x-auto pb-4">
            {board.columns.map((column) => (
              <Column key={column.stageId} column={column} />
            ))}
          </div>
          <DragOverlay>{activeLead ? <LeadCardView lead={activeLead} /> : null}</DragOverlay>
        </DndContext>
      )}
    </div>
  )
}
