export type AiSummaryPeriod = 'DAILY' | 'WEEKLY'

export interface AiSummary {
  period: AiSummaryPeriod
  referenceDate: string
  content: string
  createdAt: string
}

export interface GenerateMessageResult {
  message: string | null
}

export interface ConversationSummaryResult {
  summary: string | null
}
