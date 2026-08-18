import type { AgentPerformance } from '@/types/dashboard'
import { formatPercent } from '@/utils/format'

export function RankingList({ items }: { items: AgentPerformance[] }) {
  if (items.length === 0) {
    return <p className="py-6 text-center text-sm text-muted-foreground">Sem dados no período.</p>
  }

  return (
    <ol className="space-y-2">
      {items.slice(0, 10).map((agent, i) => (
        <li key={agent.userId} className="flex items-center justify-between rounded-md border px-3 py-2 text-sm">
          <span className="flex items-center gap-2">
            <span className="flex size-6 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-medium">
              {i + 1}
            </span>
            {agent.userName}
          </span>
          <span className="flex items-center gap-3 text-xs text-muted-foreground">
            <span>{agent.won} ganhos</span>
            {agent.conversionRatePercent !== null && <span>{formatPercent(agent.conversionRatePercent)} conversão</span>}
          </span>
        </li>
      ))}
    </ol>
  )
}
