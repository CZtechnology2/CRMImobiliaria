import { useState } from 'react'

export interface BarSeriesData {
  key: string
  label: string
  color: string
  values: number[]
}

interface BarChartProps {
  categories: string[]
  series: BarSeriesData[]
  formatValue?: (value: number) => string
  emptyMessage?: string
}

export function BarChart({
  categories,
  series,
  formatValue = (value) => String(value),
  emptyMessage = 'Sem dados no período.',
}: BarChartProps) {
  const [showTable, setShowTable] = useState(false)
  const max = Math.max(1, ...series.flatMap((s) => s.values))
  const isEmpty = categories.length === 0 || series.every((s) => s.values.every((v) => v === 0))

  return (
    <div className="space-y-3">
      {series.length > 1 && (
        <div className="flex flex-wrap gap-3">
          {series.map((s) => (
            <span key={s.key} className="flex items-center gap-1.5 text-xs text-muted-foreground">
              <span className="size-2 rounded-full" style={{ backgroundColor: s.color }} />
              {s.label}
            </span>
          ))}
        </div>
      )}

      {isEmpty ? (
        <p className="py-6 text-center text-sm text-muted-foreground">{emptyMessage}</p>
      ) : showTable ? (
        <table className="w-full text-sm">
          <thead>
            <tr className="text-left text-muted-foreground">
              <th className="py-1 font-normal">Categoria</th>
              {series.map((s) => (
                <th key={s.key} className="py-1 text-right font-normal">{s.label}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {categories.map((cat, i) => (
              <tr key={cat} className="border-t">
                <td className="py-1.5">{cat}</td>
                {series.map((s) => (
                  <td key={s.key} className="py-1.5 text-right tabular-nums">{formatValue(s.values[i])}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <div className="space-y-3">
          {categories.map((cat, i) => (
            <div key={cat} className="space-y-1">
              <p className="text-sm text-foreground">{cat}</p>
              <div className="space-y-1">
                {series.map((s) => {
                  const value = s.values[i]
                  const widthPct = Math.max((value / max) * 100, value > 0 ? 2 : 0)
                  return (
                    <div key={s.key} className="flex items-center gap-2" title={`${s.label}: ${formatValue(value)}`}>
                      <div className="h-4 flex-1 overflow-hidden rounded-sm bg-muted">
                        <div
                          className="h-full"
                          style={{
                            width: `${widthPct}%`,
                            backgroundColor: s.color,
                            borderTopRightRadius: 4,
                            borderBottomRightRadius: 4,
                          }}
                        />
                      </div>
                      <span className="w-16 shrink-0 text-right text-xs tabular-nums text-muted-foreground">
                        {formatValue(value)}
                      </span>
                    </div>
                  )
                })}
              </div>
            </div>
          ))}
        </div>
      )}

      {!isEmpty && (
        <button
          type="button"
          onClick={() => setShowTable((v) => !v)}
          className="text-xs text-muted-foreground underline-offset-2 hover:underline"
        >
          {showTable ? 'Ver gráfico' : 'Ver tabela'}
        </button>
      )}
    </div>
  )
}
