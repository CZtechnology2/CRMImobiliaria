import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { usePipelineStages } from '@/hooks/usePipeline'
import { useTags } from '@/hooks/useTags'
import { useUsers } from '@/hooks/useUsers'
import {
  AUTOMATION_ACTION_LABELS,
  AUTOMATION_CONTEXT_FIELDS,
  AUTOMATION_OPERATOR_LABELS,
  type AutomationActionKind,
  type AutomationConditionOperator,
  type AutomationFlowNode,
  type AutomationTriggerType,
} from '@/types/automation'

const ACTION_KINDS = Object.keys(AUTOMATION_ACTION_LABELS) as AutomationActionKind[]
const OPERATORS = Object.keys(AUTOMATION_OPERATOR_LABELS) as AutomationConditionOperator[]

interface NodeConfigDialogProps {
  node: AutomationFlowNode | null
  triggerType: AutomationTriggerType
  onOpenChange: (open: boolean) => void
  onSave: (nodeId: string, kind: string | null, config: Record<string, unknown>) => void
}

export function NodeConfigDialog({ node, triggerType, onOpenChange, onSave }: NodeConfigDialogProps) {
  const [kind, setKind] = useState<string | null>(null)
  const [config, setConfig] = useState<Record<string, unknown>>({})

  const { data: users } = useUsers()
  const { data: stages } = usePipelineStages()
  const { data: tags } = useTags()
  const agents = users?.filter((u) => u.role === 'AGENT') ?? []
  const contextFields = AUTOMATION_CONTEXT_FIELDS[triggerType]

  useEffect(() => {
    if (node) {
      setKind(node.kind)
      setConfig(node.config ?? {})
    }
  }, [node])

  if (!node) return null

  function setField(key: string, value: unknown) {
    setConfig((current) => ({ ...current, [key]: value }))
  }

  function handleSave() {
    if (!node) return
    onSave(node.id, kind, config)
    onOpenChange(false)
  }

  return (
    <Dialog open={!!node} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-md">
        <DialogHeader>
          <DialogTitle>{node.type === 'CONDITION' ? 'Configurar condição' : 'Configurar ação'}</DialogTitle>
          <DialogDescription>
            {node.type === 'CONDITION'
              ? 'O fluxo segue por "Sim" ou "Não" dependendo do resultado.'
              : 'Escolha o que deve acontecer quando o fluxo chegar aqui.'}
          </DialogDescription>
        </DialogHeader>

        {node.type === 'CONDITION' && (
          <div className="space-y-3">
            <div className="space-y-2">
              <Label>Campo</Label>
              <Select value={(config.field as string) ?? ''} onValueChange={(value) => setField('field', value)}>
                <SelectTrigger className="w-full">
                  <SelectValue placeholder="Selecione o campo">
                    {(value: string) => contextFields.find((f) => f.value === value)?.label ?? 'Selecione o campo'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {contextFields.map((f) => (
                    <SelectItem key={f.value} value={f.value}>
                      {f.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-2">
              <Label>Operador</Label>
              <Select
                value={(config.operator as string) ?? ''}
                onValueChange={(value) => setField('operator', value)}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder="Selecione o operador">
                    {(value: AutomationConditionOperator) => (value ? AUTOMATION_OPERATOR_LABELS[value] : 'Selecione o operador')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {OPERATORS.map((op) => (
                    <SelectItem key={op} value={op}>
                      {AUTOMATION_OPERATOR_LABELS[op]}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            {config.operator !== 'IS_EMPTY' && config.operator !== 'IS_NOT_EMPTY' && (
              <div className="space-y-2">
                <Label>Valor</Label>
                <Input value={(config.value as string) ?? ''} onChange={(e) => setField('value', e.target.value)} />
              </div>
            )}
          </div>
        )}

        {node.type === 'ACTION' && (
          <div className="space-y-3">
            <div className="space-y-2">
              <Label>Tipo de ação</Label>
              <Select value={kind ?? ''} onValueChange={(value) => setKind(value)}>
                <SelectTrigger className="w-full">
                  <SelectValue placeholder="Selecione a ação">
                    {(value: AutomationActionKind) => (value ? AUTOMATION_ACTION_LABELS[value] : 'Selecione a ação')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {ACTION_KINDS.map((k) => (
                    <SelectItem key={k} value={k}>
                      {AUTOMATION_ACTION_LABELS[k]}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            {kind === 'CREATE_TASK' && (
              <>
                <div className="space-y-2">
                  <Label>Título</Label>
                  <Input value={(config.title as string) ?? ''} onChange={(e) => setField('title', e.target.value)} />
                </div>
                <div className="space-y-2">
                  <Label>Descrição</Label>
                  <Textarea value={(config.description as string) ?? ''} onChange={(e) => setField('description', e.target.value)} />
                </div>
                <div className="space-y-2">
                  <Label>Responsável (vazio = responsável do lead)</Label>
                  <Select value={(config.assignedUserId as string) ?? ''} onValueChange={(value) => setField('assignedUserId', value)}>
                    <SelectTrigger className="w-full">
                      <SelectValue placeholder="Responsável do lead">
                        {(value: string) => agents.find((a) => a.id === value)?.name ?? 'Responsável do lead'}
                      </SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      {agents.map((agent) => (
                        <SelectItem key={agent.id} value={agent.id}>
                          {agent.name}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              </>
            )}

            {kind === 'MOVE_PIPELINE_STAGE' && (
              <div className="space-y-2">
                <Label>Etapa</Label>
                <Select value={(config.stageId as string) ?? ''} onValueChange={(value) => setField('stageId', value)}>
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder="Selecione a etapa">
                      {(value: string) => stages?.find((s) => s.id === value)?.name ?? 'Selecione a etapa'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {stages?.map((stage) => (
                      <SelectItem key={stage.id} value={stage.id}>
                        {stage.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            )}

            {kind === 'ASSIGN_AGENT' && (
              <div className="space-y-2">
                <Label>Corretor</Label>
                <Select value={(config.userId as string) ?? ''} onValueChange={(value) => setField('userId', value)}>
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder="Selecione o corretor">
                      {(value: string) => agents.find((a) => a.id === value)?.name ?? 'Selecione o corretor'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {agents.map((agent) => (
                      <SelectItem key={agent.id} value={agent.id}>
                        {agent.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            )}

            {kind === 'ADD_TAG' && (
              <div className="space-y-2">
                <Label>Etiqueta</Label>
                <Select value={(config.tagId as string) ?? ''} onValueChange={(value) => setField('tagId', value)}>
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder="Selecione a etiqueta">
                      {(value: string) => tags?.find((t) => t.id === value)?.name ?? 'Selecione a etiqueta'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {tags?.map((tag) => (
                      <SelectItem key={tag.id} value={tag.id}>
                        {tag.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            )}

            {kind === 'SEND_EMAIL' && (
              <>
                <div className="space-y-2">
                  <Label>Destinatário (vazio = responsável do lead)</Label>
                  <Select value={(config.userId as string) ?? ''} onValueChange={(value) => setField('userId', value)}>
                    <SelectTrigger className="w-full">
                      <SelectValue placeholder="Responsável do lead">
                        {(value: string) => agents.find((a) => a.id === value)?.name ?? 'Responsável do lead'}
                      </SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      {agents.map((agent) => (
                        <SelectItem key={agent.id} value={agent.id}>
                          {agent.name}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
                <div className="space-y-2">
                  <Label>Assunto</Label>
                  <Input value={(config.subject as string) ?? ''} onChange={(e) => setField('subject', e.target.value)} />
                </div>
                <div className="space-y-2">
                  <Label>Corpo (use {'{{campo}}'} para inserir dados do contexto)</Label>
                  <Textarea value={(config.body as string) ?? ''} onChange={(e) => setField('body', e.target.value)} />
                </div>
              </>
            )}

            {kind === 'SEND_WHATSAPP' && (
              <div className="space-y-2">
                <Label>Mensagem (use {'{{campo}}'} para inserir dados do contexto)</Label>
                <Textarea value={(config.message as string) ?? ''} onChange={(e) => setField('message', e.target.value)} />
              </div>
            )}

            {kind === 'RUN_AI' && (
              <div className="space-y-2">
                <Label>Prompt (use {'{{campo}}'} para inserir dados do contexto)</Label>
                <Textarea value={(config.prompt as string) ?? ''} onChange={(e) => setField('prompt', e.target.value)} />
              </div>
            )}

            {kind === 'WEBHOOK' && (
              <div className="space-y-2">
                <Label>URL</Label>
                <Input value={(config.url as string) ?? ''} onChange={(e) => setField('url', e.target.value)} placeholder="https://..." />
              </div>
            )}

            {kind === 'WAIT' && (
              <div className="grid grid-cols-3 gap-2">
                <div className="space-y-2">
                  <Label>Horas</Label>
                  <Input type="number" min={0} value={(config.hours as number) ?? 0} onChange={(e) => setField('hours', Number(e.target.value))} />
                </div>
                <div className="space-y-2">
                  <Label>Minutos</Label>
                  <Input type="number" min={0} value={(config.minutes as number) ?? 0} onChange={(e) => setField('minutes', Number(e.target.value))} />
                </div>
                <div className="space-y-2">
                  <Label>Segundos</Label>
                  <Input type="number" min={0} value={(config.seconds as number) ?? 0} onChange={(e) => setField('seconds', Number(e.target.value))} />
                </div>
              </div>
            )}
          </div>
        )}

        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button onClick={handleSave}>Salvar node</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
