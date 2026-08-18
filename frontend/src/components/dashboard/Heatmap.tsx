import type { HeatmapCell } from '@/types/dashboard'

const DAY_LABELS = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb']
const BAND_LABELS = ['00–04h', '04–08h', '08–12h', '12–16h', '16–20h', '20–24h']

export function Heatmap({ cells }: { cells: HeatmapCell[] }) {
  const grid: number[][] = Array.from({ length: 6 }, () => Array(7).fill(0))
  cells.forEach((cell) => {
    const band = Math.min(5, Math.floor(cell.hour / 4))
    grid[band][cell.dayOfWeek] += cell.count
  })
  const max = Math.max(1, ...grid.flat())
  const isEmpty = cells.every((c) => c.count === 0) || cells.length === 0

  if (isEmpty) {
    return <p className="py-6 text-center text-sm text-muted-foreground">Sem dados no período.</p>
  }

  return (
    <div className="overflow-x-auto">
      <table className="border-separate border-spacing-1">
        <thead>
          <tr>
            <th className="w-16" />
            {DAY_LABELS.map((day) => (
              <th key={day} className="px-1 text-xs font-normal text-muted-foreground">{day}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {grid.map((row, bandIdx) => (
            <tr key={BAND_LABELS[bandIdx]}>
              <td className="whitespace-nowrap pr-2 text-right text-xs text-muted-foreground">{BAND_LABELS[bandIdx]}</td>
              {row.map((value, dayIdx) => {
                const pct = value === 0 ? 0 : 15 + (value / max) * 75
                return (
                  <td key={dayIdx}>
                    <div
                      className="size-8 rounded-sm"
                      style={{
                        backgroundColor:
                          value === 0 ? 'var(--muted)' : `color-mix(in oklch, var(--chart-1) ${pct}%, var(--card))`,
                      }}
                      title={`${DAY_LABELS[dayIdx]}, ${BAND_LABELS[bandIdx]}: ${value} lead(s)`}
                    />
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
