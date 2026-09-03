import { Send, Sparkles } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import {
  useAssumeConversation,
  useConversationDetail,
  useConversations,
  useLinkConversationToLead,
  useSendMessage,
  useSummarizeConversation,
  useTransferConversation,
} from '@/hooks/useConversations'
import { useGenerateLeadMessage, useLeads } from '@/hooks/useLeads'
import { useUsers } from '@/hooks/useUsers'
import { CHANNEL_LABELS } from '@/types/conversation'
import { formatDateTime } from '@/utils/format'

export function InboxPage() {
  const { data: conversations } = useConversations()
  const [selectedId, setSelectedId] = useState<string | undefined>(undefined)
  const { data: detail } = useConversationDetail(selectedId)
  const sendMessage = useSendMessage(selectedId ?? '')
  const linkToLead = useLinkConversationToLead(selectedId ?? '')
  const transferConversation = useTransferConversation(selectedId ?? '')
  const assumeConversation = useAssumeConversation(selectedId ?? '')
  const summarize = useSummarizeConversation(selectedId ?? '')
  const { data: leads } = useLeads({})
  const { data: users } = useUsers()
  const [draft, setDraft] = useState('')
  const [summary, setSummary] = useState<string | null>(null)

  const selectedConversation = conversations?.find((c) => c.id === selectedId)
  const generateMessage = useGenerateLeadMessage(selectedConversation?.lead?.id ?? '')

  useEffect(() => {
    if (!selectedId && conversations && conversations.length > 0) {
      setSelectedId(conversations[0].id)
    }
  }, [conversations, selectedId])

  useEffect(() => {
    setSummary(null)
  }, [selectedId])

  async function handleSend() {
    if (!draft.trim() || !selectedId) return
    await sendMessage.mutateAsync(draft.trim())
    setDraft('')
  }

  async function handleSummarize() {
    const result = await summarize.mutateAsync()
    setSummary(result.summary ?? 'Não foi possível gerar o resumo.')
  }

  async function handleGenerate() {
    const result = await generateMessage.mutateAsync(undefined)
    if (result.message) setDraft(result.message)
  }

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-2xl font-semibold">Conversas</h1>
        <p className="text-sm text-muted-foreground">Conversas recebidas por canal, vincule a um lead e responda pelo CRM.</p>
      </div>

      <div className="grid h-[calc(100vh-14rem)] grid-cols-[300px_1fr] gap-4">
        <div className="space-y-1 overflow-y-auto border-r pr-4">
          {conversations?.map((conversation) => (
            <button
              key={conversation.id}
              type="button"
              onClick={() => setSelectedId(conversation.id)}
              className={`flex w-full flex-col rounded-md px-2 py-2 text-left text-sm hover:bg-accent/50 ${
                selectedId === conversation.id ? 'bg-accent' : ''
              }`}
            >
              <span className="flex items-center justify-between">
                <span className="truncate font-medium">{conversation.contactName ?? conversation.contactIdentifier}</span>
                <span className="flex items-center gap-1">
                  <Badge variant="outline">{CHANNEL_LABELS[conversation.channel]}</Badge>
                  {conversation.lead && <Badge variant="outline">Lead</Badge>}
                </span>
              </span>
              <span className="truncate text-xs text-muted-foreground">{conversation.lastMessage?.content ?? 'Sem mensagens'}</span>
            </button>
          ))}
          {conversations?.length === 0 && <p className="px-2 text-xs text-muted-foreground">Nenhuma conversa recebida ainda.</p>}
        </div>

        <div className="flex flex-col">
          {!selectedConversation && <p className="m-auto text-sm text-muted-foreground">Selecione uma conversa.</p>}
          {selectedConversation && (
            <>
              <div className="flex items-center justify-between gap-3 border-b pb-2">
                <div>
                  <p className="font-medium">{selectedConversation.contactName ?? selectedConversation.contactIdentifier}</p>
                  <p className="text-xs text-muted-foreground">{selectedConversation.contactIdentifier}</p>
                </div>
                <div className="flex items-center gap-2">
                  <Badge variant={selectedConversation.handlingMode === 'AI' ? 'secondary' : 'outline'}>
                    {selectedConversation.handlingMode === 'AI' ? 'IA atendendo' : 'Atendimento humano'}
                  </Badge>
                  {selectedConversation.handlingMode === 'AI' && (
                    <Button variant="outline" size="sm" onClick={() => assumeConversation.mutate()} disabled={assumeConversation.isPending}>
                      Assumir conversa
                    </Button>
                  )}
                  <Select
                    value={selectedConversation.lead?.id ?? ''}
                    onValueChange={(value) => value && linkToLead.mutate(value)}
                  >
                    <SelectTrigger className="w-48"><SelectValue placeholder="Vincular a lead" /></SelectTrigger>
                    <SelectContent searchPlaceholder="Buscar lead...">
                      {leads?.map((lead) => (
                        <SelectItem key={lead.id} value={lead.id}>{lead.name}</SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <Select
                    value={selectedConversation.responsible?.id ?? ''}
                    onValueChange={(value) => value && transferConversation.mutate(value)}
                  >
                    <SelectTrigger className="w-40"><SelectValue placeholder="Transferir" /></SelectTrigger>
                    <SelectContent>
                      {users?.map((u) => (
                        <SelectItem key={u.id} value={u.id}>{u.name}</SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <Button variant="outline" size="sm" onClick={handleSummarize} disabled={summarize.isPending}>
                    <Sparkles className="size-4" /> Resumir com IA
                  </Button>
                </div>
              </div>

              {summary && (
                <div className="mt-3 flex items-start gap-2 rounded-md border bg-muted/40 p-3 text-sm">
                  <Sparkles className="mt-0.5 size-4 shrink-0 text-muted-foreground" />
                  <p>{summary}</p>
                </div>
              )}

              <div className="flex-1 space-y-3 overflow-y-auto py-3">
                {detail?.messages.map((message) => (
                  <div key={message.id} className={`flex ${message.direction === 'OUTBOUND' ? 'justify-end' : 'justify-start'}`}>
                    <div className={`max-w-sm rounded-lg px-3 py-2 text-sm ${message.direction === 'OUTBOUND' ? 'bg-primary text-primary-foreground' : 'bg-muted'}`}>
                      <p className="flex items-start gap-1.5">
                        {message.aiGenerated && <Sparkles className="mt-0.5 size-3 shrink-0 opacity-70" />}
                        <span>{message.content}</span>
                      </p>
                      <p className="mt-1 text-[10px] opacity-60">{formatDateTime(message.createdAt)}</p>
                    </div>
                  </div>
                ))}
              </div>

              <div className="flex gap-2 border-t pt-3">
                <Input
                  value={draft}
                  onChange={(e) => setDraft(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault()
                      handleSend()
                    }
                  }}
                  placeholder="Escreva uma mensagem..."
                />
                {selectedConversation.lead && (
                  <Button
                    variant="outline"
                    onClick={handleGenerate}
                    disabled={generateMessage.isPending}
                    title="Gerar mensagem com IA"
                  >
                    <Sparkles className="size-4" />
                  </Button>
                )}
                <Button onClick={handleSend} disabled={!draft.trim() || sendMessage.isPending}>
                  <Send className="size-4" />
                </Button>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  )
}
