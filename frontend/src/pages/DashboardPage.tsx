import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { AiSummaryCard } from '@/components/dashboard/AiSummaryCard'
import { BarChart } from '@/components/dashboard/BarChart'
import { DateRangeFilter } from '@/components/dashboard/DateRangeFilter'
import { FunnelChart } from '@/components/dashboard/FunnelChart'
import { GoalMeter } from '@/components/dashboard/GoalMeter'
import { Heatmap } from '@/components/dashboard/Heatmap'
import { OnlineAgentsPanel } from '@/components/dashboard/OnlineAgentsPanel'
import { RankingList } from '@/components/dashboard/RankingList'
import { StatTile } from '@/components/dashboard/StatTile'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { useDashboardCharts, useDashboardSummary, useSetMonthlyGoal } from '@/hooks/useDashboard'
import { useHealthCheck } from '@/hooks/useHealthCheck'
import { useAuth } from '@/store/auth-store'
import { LEAD_SOURCE_LABELS, LEAD_STATUS_LABELS, type LeadSource, type LeadStatus } from '@/types/lead'
import { formatCompactNumber, formatDateTime, formatMinutes, formatPercent } from '@/utils/format'

export function DashboardPage() {
  const [days, setDays] = useState(30)
  const { data: summary, isPending: summaryPending } = useDashboardSummary()
  const { data: charts, isPending: chartsPending } = useDashboardCharts(days)
  const { data: health } = useHealthCheck()
  const { hasPermission } = useAuth()
  const setGoal = useSetMonthlyGoal()
  const [goalInput, setGoalInput] = useState('')

  const MAX_GOAL = 100_000

  function handleSetGoal() {
    const target = Number(goalInput)
    if (!Number.isFinite(target) || target < 0 || target > MAX_GOAL) return
    setGoal.mutate({ targetWonCount: Math.round(target) })
    setGoalInput('')
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Dashboard</h1>
          <p className="text-sm text-muted-foreground">Visão geral da sua imobiliária.</p>
        </div>
        <DateRangeFilter value={days} onChange={setDays} />
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatTile
          label="Leads hoje"
          value={summaryPending ? '—' : formatCompactNumber(summary?.leadsToday)}
          subtitle={summaryPending ? undefined : `${formatCompactNumber(summary?.leadsLast7Days)} nos últimos 7 dias`}
        />
        <StatTile
          label="Taxa de conversão (30 dias)"
          value={summaryPending ? '—' : formatPercent(summary?.conversionRatePercent)}
          subtitle="Ganhos ÷ (ganhos + perdidos)"
        />
        <StatTile
          label="Tempo médio de resposta"
          value={summaryPending ? '—' : formatMinutes(summary?.avgResponseTimeMinutes)}
          subtitle="Da criação ao primeiro contato"
        />
        <StatTile
          label="Leads aguardando"
          value={summaryPending ? '—' : formatCompactNumber(summary?.leadsWaiting)}
          subtitle="Ainda não contatados"
        />
        <StatTile
          label="Corretores disponíveis"
          value={summaryPending ? '—' : formatCompactNumber(summary?.agentsAvailable)}
          subtitle={summaryPending ? undefined : `${formatCompactNumber(summary?.agentsUnavailable)} indisponíveis`}
        />
        <StatTile
          label="Corretores online"
          value={summaryPending ? '—' : formatCompactNumber(summary?.agentsOnline)}
          subtitle="Conectados ao CRM agora"
        />
        <StatTile
          label="Imóveis"
          value={summaryPending ? '—' : formatCompactNumber(summary?.totalProperties)}
          subtitle={summaryPending ? undefined : `${formatCompactNumber(summary?.propertiesAvailable)} disponíveis`}
        />
        <Card className="sm:col-span-2">
          <CardHeader>
            <CardTitle>Meta do mês</CardTitle>
            <CardDescription>Leads ganhos vs. meta configurada</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            {summary && <GoalMeter current={summary.monthlyGoal.currentWonCount} target={summary.monthlyGoal.targetWonCount} />}
            {hasPermission('DASHBOARD_MANAGE') && (
              <div className="flex gap-2">
                <Input
                  type="number"
                  min={0}
                  max={MAX_GOAL}
                  placeholder="Nova meta"
                  value={goalInput}
                  onChange={(e) => setGoalInput(e.target.value)}
                  className="w-32"
                />
                <Button size="sm" onClick={handleSetGoal} disabled={setGoal.isPending || !goalInput}>
                  Definir meta
                </Button>
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      <AiSummaryCard />

      <OnlineAgentsPanel />

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Leads por origem</CardTitle>
            <CardDescription>Últimos {days} dias</CardDescription>
          </CardHeader>
          <CardContent>
            {!chartsPending && charts && (
              <BarChart
                categories={charts.leadsBySource.map((c) => LEAD_SOURCE_LABELS[c.key as LeadSource] ?? c.key)}
                series={[{ key: 'count', label: 'Leads', color: 'var(--chart-1)', values: charts.leadsBySource.map((c) => c.count) }]}
              />
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Leads por status</CardTitle>
            <CardDescription>Conversão — últimos {days} dias</CardDescription>
          </CardHeader>
          <CardContent>
            {!chartsPending && charts && (
              <BarChart
                categories={charts.leadsByStatus.map((c) => LEAD_STATUS_LABELS[c.key as LeadStatus] ?? c.key)}
                series={[{ key: 'count', label: 'Leads', color: 'var(--chart-1)', values: charts.leadsByStatus.map((c) => c.count) }]}
              />
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Funil do pipeline</CardTitle>
            <CardDescription>Leads por etapa (total atual)</CardDescription>
          </CardHeader>
          <CardContent>
            {!chartsPending && charts && <FunnelChart stages={charts.funnel} />}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Performance de corretores</CardTitle>
            <CardDescription>Atribuídos vs. ganhos — últimos {days} dias</CardDescription>
          </CardHeader>
          <CardContent>
            {!chartsPending && charts && (
              <BarChart
                categories={charts.agentPerformance.map((a) => a.userName)}
                series={[
                  { key: 'assigned', label: 'Atribuídos', color: 'var(--chart-1)', values: charts.agentPerformance.map((a) => a.assigned) },
                  { key: 'won', label: 'Ganhos', color: 'var(--chart-2)', values: charts.agentPerformance.map((a) => a.won) },
                ]}
              />
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Ranking de corretores</CardTitle>
            <CardDescription>Por leads ganhos — últimos {days} dias</CardDescription>
          </CardHeader>
          <CardContent>
            {!chartsPending && charts && <RankingList items={charts.ranking} />}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Mapa de calor</CardTitle>
            <CardDescription>Volume de leads por dia da semana e horário</CardDescription>
          </CardHeader>
          <CardContent>
            {!chartsPending && charts && <Heatmap cells={charts.heatmap} />}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Status da API</CardTitle>
          <CardDescription>Conexão do frontend com o backend</CardDescription>
        </CardHeader>
        <CardContent className="space-y-2">
          {health && (
            <>
              <Badge>{health.status}</Badge>
              <p className="text-sm text-muted-foreground">
                {health.service} · {formatDateTime(health.timestamp)}
              </p>
            </>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
