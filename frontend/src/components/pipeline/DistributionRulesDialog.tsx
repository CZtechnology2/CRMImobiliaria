import { ArrowDown, ArrowUp, ListChecks, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import {
  useCreateDistributionRule,
  useDeleteDistributionRule,
  useDistributionRules,
  useReorderDistributionRules,
  useUpdateDistributionRule,
} from '@/hooks/usePipeline'
import { useUsers } from '@/hooks/useUsers'
import { DISTRIBUTION_STRATEGY_LABELS, type DistributionRule, type DistributionStrategy } from '@/types/pipeline'

const STRATEGIES = Object.keys(DISTRIBUTION_STRATEGY_LABELS) as DistributionStrategy[]

export function DistributionRulesDialog() {
  const [open, setOpen] = useState(false)
  const { data: rules } = useDistributionRules()
  const { data: users } = useUsers()
  const agents = users?.filter((u) => u.role === 'AGENT') ?? []

  const createRule = useCreateDistributionRule()
  const updateRule = useUpdateDistributionRule()
  const reorderRules = useReorderDistributionRules()
  const deleteRule = useDeleteDistributionRule()

  const [name, setName] = useState('')
  const [strategy, setStrategy] = useState<DistributionStrategy>('ROUND_ROBIN')
  const [requireCityMatch, setRequireCityMatch] = useState(false)
  const [requireAvailability, setRequireAvailability] = useState(false)
  const [agentIds, setAgentIds] = useState<string[]>([])

  async function handleAdd() {
    if (!name.trim()) return
    await createRule.mutateAsync({
      name: name.trim(),
      strategy,
      active: true,
      requireCityMatch,
      requireAvailability,
      agentIds: agentIds.length ? agentIds : undefined,
    })
    setName('')
    setStrategy('ROUND_ROBIN')
    setRequireCityMatch(false)
    setRequireAvailability(false)
    setAgentIds([])
  }

  function move(index: number, direction: -1 | 1) {
    if (!rules) return
    const target = index + direction
    if (target < 0 || target >= rules.length) return
    const ordered = [...rules]
    const [item] = ordered.splice(index, 1)
    ordered.splice(target, 0, item)
    reorderRules.mutate(ordered.map((r) => r.id))
  }

  function toggleActive(rule: DistributionRule) {
    updateRule.mutate({
      id: rule.id,
      payload: {
        name: rule.name,
        strategy: rule.strategy,
        active: !rule.active,
        requireCityMatch: rule.requireCityMatch,
        requireAvailability: rule.requireAvailability,
        sourceFilter: rule.sourceFilter ?? undefined,
        propertyTypeFilter: rule.propertyTypeFilter ?? undefined,
        agentIds: rule.agents.map((a) => a.id),
      },
    })
  }

  function toggleAgent(id: string) {
    setAgentIds((current) => (current.includes(id) ? current.filter((a) => a !== id) : [...current, id]))
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button variant="outline"><ListChecks className="mr-1.5 size-4" />Distribuição</Button>} />
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>Regras de distribuição automática</DialogTitle>
          <DialogDescription>
            Leads sem responsável definido são atribuídos pela primeira regra ativa (em ordem de prioridade) que encontrar um corretor elegível.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-2">
          {rules?.length === 0 && <p className="text-sm text-muted-foreground">Nenhuma regra configurada ainda.</p>}
          {rules?.map((rule, index) => (
            <div key={rule.id} className="space-y-1 rounded-md border p-2">
              <div className="flex flex-wrap items-center gap-2">
                <span className="min-w-0 flex-1 truncate text-sm font-medium">{rule.name}</span>
                <Badge variant="outline">{DISTRIBUTION_STRATEGY_LABELS[rule.strategy]}</Badge>
                <Button variant={rule.active ? 'default' : 'ghost'} size="sm" onClick={() => toggleActive(rule)}>
                  {rule.active ? 'Ativa' : 'Inativa'}
                </Button>
                <Button variant="ghost" size="icon" disabled={index === 0} onClick={() => move(index, -1)}>
                  <ArrowUp className="size-4" />
                </Button>
                <Button variant="ghost" size="icon" disabled={index === rules.length - 1} onClick={() => move(index, 1)}>
                  <ArrowDown className="size-4" />
                </Button>
                <Button variant="ghost" size="icon" onClick={() => deleteRule.mutate(rule.id)}>
                  <Trash2 className="size-4" />
                </Button>
              </div>
              <div className="flex flex-wrap gap-1 text-xs text-muted-foreground">
                {rule.requireCityMatch && <span>Exige cidade igual à do corretor ·</span>}
                {rule.requireAvailability && <span>Exige corretor disponível ·</span>}
                <span>
                  Pool: {rule.agents.length ? rule.agents.map((a) => a.label).join(', ') : 'todos os corretores ativos'}
                </span>
              </div>
            </div>
          ))}
        </div>

        <div className="space-y-3 border-t pt-4">
          <p className="text-sm font-medium">Nova regra</p>
          <div className="space-y-2">
            <Label htmlFor="ruleName">Nome</Label>
            <Input id="ruleName" value={name} onChange={(e) => setName(e.target.value)} placeholder="Ex.: Round robin geral" />
          </div>
          <div className="space-y-2">
            <Label>Estratégia</Label>
            <Select value={strategy} onValueChange={(value) => setStrategy((value as DistributionStrategy) ?? 'ROUND_ROBIN')}>
              <SelectTrigger className="w-full"><SelectValue /></SelectTrigger>
              <SelectContent>
                {STRATEGIES.map((s) => (
                  <SelectItem key={s} value={s}>{DISTRIBUTION_STRATEGY_LABELS[s]}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div className="flex flex-wrap gap-4">
            <label className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                className="size-4 rounded border-input"
                checked={requireCityMatch}
                onChange={(e) => setRequireCityMatch(e.target.checked)}
              />
              Exigir cidade do lead = cidade do corretor
            </label>
            <label className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                className="size-4 rounded border-input"
                checked={requireAvailability}
                onChange={(e) => setRequireAvailability(e.target.checked)}
              />
              Exigir corretor disponível
            </label>
          </div>
          <div className="space-y-2">
            <Label>Pool de corretores (vazio = todos os corretores ativos)</Label>
            <div className="flex flex-wrap gap-2">
              {agents.map((agent) => (
                <button
                  type="button"
                  key={agent.id}
                  onClick={() => toggleAgent(agent.id)}
                  className={`rounded-full border px-2.5 py-1 text-xs ${
                    agentIds.includes(agent.id) ? 'border-primary bg-primary/10 text-primary' : 'border-border text-muted-foreground'
                  }`}
                >
                  {agent.name}
                </button>
              ))}
            </div>
          </div>
          <Button onClick={handleAdd} disabled={createRule.isPending || !name.trim()}>Adicionar regra</Button>
        </div>

        <DialogFooter>
          <Button variant="outline" onClick={() => setOpen(false)}>Fechar</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
