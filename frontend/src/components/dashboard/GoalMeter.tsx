export function GoalMeter({ current, target }: { current: number; target: number }) {
  const pct = target > 0 ? Math.min(100, (current / target) * 100) : 0

  return (
    <div>
      <div className="flex items-baseline justify-between">
        <span className="text-3xl font-semibold">{current}</span>
        <span className="text-sm text-muted-foreground">meta: {target}</span>
      </div>
      <div className="mt-3 h-2.5 overflow-hidden rounded-full" style={{ backgroundColor: 'color-mix(in oklch, var(--chart-1) 20%, var(--card))' }}>
        <div className="h-full rounded-full" style={{ width: `${pct}%`, backgroundColor: 'var(--chart-1)' }} />
      </div>
      <p className="mt-1 text-xs text-muted-foreground">{target > 0 ? `${pct.toFixed(0)}% da meta do mês` : 'Meta do mês não definida'}</p>
    </div>
  )
}
