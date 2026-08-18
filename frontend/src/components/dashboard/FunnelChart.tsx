import type { FunnelStageCount } from '@/types/dashboard'

export function FunnelChart({ stages }: { stages: FunnelStageCount[] }) {
  if (stages.length === 0) {
    return <p className="py-6 text-center text-sm text-muted-foreground">Nenhuma etapa configurada.</p>
  }

  const max = Math.max(1, ...stages.map((s) => s.count))

  return (
    <div className="space-y-2.5">
      {stages.map((stage, i) => {
        const widthPct = Math.max((stage.count / max) * 100, stage.count > 0 ? 2 : 0)
        const mixPct = 35 + (i / Math.max(1, stages.length - 1)) * 55
        return (
          <div key={stage.stageId} className="space-y-1" title={`${stage.stageName}: ${stage.count}`}>
            <div className="flex items-center justify-between text-sm">
              <span>{stage.stageName}</span>
              <span className="tabular-nums text-muted-foreground">{stage.count}</span>
            </div>
            <div className="h-4 overflow-hidden rounded-sm bg-muted">
              <div
                className="h-full"
                style={{
                  width: `${widthPct}%`,
                  backgroundColor: `color-mix(in oklch, var(--chart-1) ${mixPct}%, var(--card))`,
                  borderTopRightRadius: 4,
                  borderBottomRightRadius: 4,
                }}
              />
            </div>
          </div>
        )
      })}
    </div>
  )
}
