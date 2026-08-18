export type AutomationTriggerType =
  | 'LEAD_CREATED'
  | 'LEAD_UPDATED'
  | 'LEAD_LOST'
  | 'LEAD_WON'
  | 'PIPELINE_STAGE_CHANGED'
  | 'WHATSAPP_MESSAGE_RECEIVED'
  | 'APPOINTMENT_SCHEDULED'

export const AUTOMATION_TRIGGER_LABELS: Record<AutomationTriggerType, string> = {
  LEAD_CREATED: 'Lead criado',
  LEAD_UPDATED: 'Lead atualizado',
  LEAD_LOST: 'Lead perdido',
  LEAD_WON: 'Venda realizada',
  PIPELINE_STAGE_CHANGED: 'Lead mudou de etapa',
  WHATSAPP_MESSAGE_RECEIVED: 'Mensagem de WhatsApp recebida',
  APPOINTMENT_SCHEDULED: 'Visita agendada',
}

export type AutomationActionKind =
  | 'CREATE_TASK'
  | 'MOVE_PIPELINE_STAGE'
  | 'ASSIGN_AGENT'
  | 'ADD_TAG'
  | 'SEND_EMAIL'
  | 'SEND_WHATSAPP'
  | 'RUN_AI'
  | 'WEBHOOK'
  | 'WAIT'

export const AUTOMATION_ACTION_LABELS: Record<AutomationActionKind, string> = {
  CREATE_TASK: 'Criar tarefa',
  MOVE_PIPELINE_STAGE: 'Mover no pipeline',
  ASSIGN_AGENT: 'Trocar responsável',
  ADD_TAG: 'Adicionar etiqueta',
  SEND_EMAIL: 'Enviar e-mail',
  SEND_WHATSAPP: 'Enviar WhatsApp',
  RUN_AI: 'Executar IA',
  WEBHOOK: 'Chamar webhook',
  WAIT: 'Esperar tempo',
}

export type AutomationConditionOperator =
  | 'EQUALS'
  | 'NOT_EQUALS'
  | 'CONTAINS'
  | 'GREATER_THAN'
  | 'LESS_THAN'
  | 'IS_EMPTY'
  | 'IS_NOT_EMPTY'

export const AUTOMATION_OPERATOR_LABELS: Record<AutomationConditionOperator, string> = {
  EQUALS: 'é igual a',
  NOT_EQUALS: 'é diferente de',
  CONTAINS: 'contém',
  GREATER_THAN: 'é maior que',
  LESS_THAN: 'é menor que',
  IS_EMPTY: 'está vazio',
  IS_NOT_EMPTY: 'não está vazio',
}

/** Campos disponíveis no contexto da execução, por gatilho — espelha AutomationEngineProcessor#buildContext no backend. */
export const AUTOMATION_CONTEXT_FIELDS: Record<AutomationTriggerType, { value: string; label: string }[]> = {
  LEAD_CREATED: leadContextFields(),
  LEAD_UPDATED: leadContextFields(),
  LEAD_LOST: leadContextFields(),
  LEAD_WON: leadContextFields(),
  PIPELINE_STAGE_CHANGED: leadContextFields(),
  WHATSAPP_MESSAGE_RECEIVED: [
    { value: 'messageContent', label: 'Conteúdo da mensagem' },
    ...leadContextFields(),
  ],
  APPOINTMENT_SCHEDULED: [
    { value: 'appointmentTitle', label: 'Título do compromisso' },
    ...leadContextFields(),
  ],
}

function leadContextFields(): { value: string; label: string }[] {
  return [
    { value: 'leadName', label: 'Nome do lead' },
    { value: 'source', label: 'Origem do lead' },
    { value: 'status', label: 'Status do lead' },
    { value: 'city', label: 'Cidade' },
    { value: 'state', label: 'Estado' },
    { value: 'score', label: 'Score' },
    { value: 'propertyTypeInterest', label: 'Tipo de imóvel de interesse' },
  ]
}

export interface AutomationFlow {
  id: string
  name: string
  description: string | null
  triggerType: AutomationTriggerType
  active: boolean
  definition: string
  createdAt: string
  updatedAt: string
}

export interface AutomationFlowPayload {
  name: string
  description?: string
  triggerType: AutomationTriggerType
  definition: string
}

export type AutomationExecutionStatus = 'RUNNING' | 'WAITING' | 'COMPLETED' | 'FAILED'
export type AutomationStepStatus = 'COMPLETED' | 'FAILED'

export const AUTOMATION_EXECUTION_STATUS_LABELS: Record<AutomationExecutionStatus, string> = {
  RUNNING: 'Executando',
  WAITING: 'Aguardando',
  COMPLETED: 'Concluída',
  FAILED: 'Falhou',
}

export interface AutomationExecutionStep {
  id: string
  nodeId: string
  nodeType: string
  status: AutomationStepStatus
  input: string | null
  output: string | null
  error: string | null
  startedAt: string
  finishedAt: string | null
}

export interface AutomationExecution {
  id: string
  flowId: string
  triggerType: AutomationTriggerType
  entityId: string
  status: AutomationExecutionStatus
  currentNodeId: string | null
  startedAt: string
  resumeAt: string | null
  finishedAt: string | null
  error: string | null
  steps: AutomationExecutionStep[]
}

/** Shape que vive dentro de AutomationFlow.definition depois de JSON.parse — o que o editor visual manipula. */
export type AutomationNodeType = 'TRIGGER' | 'CONDITION' | 'ACTION'

export interface AutomationFlowNode {
  id: string
  type: AutomationNodeType
  kind: string | null
  config: Record<string, unknown>
  position: { x: number; y: number }
}

export interface AutomationFlowEdge {
  id: string
  source: string
  target: string
  sourceHandle?: string | null
}

export interface AutomationFlowDefinition {
  nodes: AutomationFlowNode[]
  edges: AutomationFlowEdge[]
}
