import type { LeadActivityRecord } from '@/types/lead'
import { formatDateTime } from '@/utils/format'

export function LeadTimelineTab({ activities }: { activities: LeadActivityRecord[] }) {
  if (activities.length === 0) {
    return <p className="text-sm text-muted-foreground">Nenhuma atividade registrada ainda.</p>
  }

  return (
    <ol className="space-y-4 border-l pl-4">
      {activities.map((activity) => (
        <li key={activity.id} className="relative">
          <span className="absolute -left-[21px] top-1 size-2 rounded-full bg-primary" />
          <p className="text-sm">{activity.description}</p>
          <p className="text-xs text-muted-foreground">
            {activity.actor?.label ?? 'Sistema'} · {formatDateTime(activity.createdAt)}
          </p>
        </li>
      ))}
    </ol>
  )
}
