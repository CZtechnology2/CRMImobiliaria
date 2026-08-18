import { Sparkles } from 'lucide-react'
import { useState } from 'react'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { useAiSummary } from '@/hooks/useDashboard'
import type { AiSummaryPeriod } from '@/types/ai'

export function AiSummaryCard() {
  const [period, setPeriod] = useState<AiSummaryPeriod>('DAILY')
  const { data, isPending } = useAiSummary(period)

  return (
    <Card>
      <CardHeader className="flex flex-row items-center justify-between space-y-0">
        <div>
          <CardTitle className="flex items-center gap-2">
            <Sparkles className="size-4 text-muted-foreground" />
            Resumo da IA
          </CardTitle>
          <CardDescription>Gerado automaticamente a partir dos dados do CRM</CardDescription>
        </div>
        <Tabs value={period} onValueChange={(v) => setPeriod(v as AiSummaryPeriod)}>
          <TabsList>
            <TabsTrigger value="DAILY">Diário</TabsTrigger>
            <TabsTrigger value="WEEKLY">Semanal</TabsTrigger>
          </TabsList>
        </Tabs>
      </CardHeader>
      <CardContent>
        {isPending && <p className="text-sm text-muted-foreground">Gerando resumo...</p>}
        {!isPending && <p className="text-sm">{data?.content ?? 'Resumo ainda não disponível.'}</p>}
      </CardContent>
    </Card>
  )
}
