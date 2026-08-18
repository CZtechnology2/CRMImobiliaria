import { Send, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { useGenerateLeadMessage } from '@/hooks/useLeads'
import {
  useAssumeConversation,
  useSendWhatsAppMessage,
  useWhatsAppConversationDetail,
  useWhatsAppConversations,
} from '@/hooks/useWhatsApp'
import { formatDateTime } from '@/utils/format'

export function LeadWhatsAppTab({ leadId }: { leadId: string }) {
  const { data: conversations, isPending } = useWhatsAppConversations(leadId)
  const conversation = conversations?.[0]
  const conversationId = conversation?.id
  const { data: detail } = useWhatsAppConversationDetail(conversationId)
  const sendMessage = useSendWhatsAppMessage(conversationId ?? '')
  const assumeConversation = useAssumeConversation(conversationId ?? '')
  const generateMessage = useGenerateLeadMessage(leadId)
  const [draft, setDraft] = useState('')

  async function handleSend() {
    if (!draft.trim() || !conversationId) return
    await sendMessage.mutateAsync(draft.trim())
    setDraft('')
  }

  async function handleGenerate() {
    const result = await generateMessage.mutateAsync(undefined)
    if (result.message) setDraft(result.message)
  }

  if (isPending) {
    return <p className="text-sm text-muted-foreground">Carregando...</p>
  }

  if (!conversationId) {
    return <p className="text-sm text-muted-foreground">Nenhuma conversa de WhatsApp vinculada a este lead ainda.</p>
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-2">
        <Badge variant={conversation?.handlingMode === 'AI' ? 'secondary' : 'outline'}>
          {conversation?.handlingMode === 'AI' ? 'IA atendendo' : 'Atendimento humano'}
        </Badge>
        {conversation?.handlingMode === 'AI' && (
          <Button variant="outline" size="sm" onClick={() => assumeConversation.mutate()} disabled={assumeConversation.isPending}>
            Assumir conversa
          </Button>
        )}
      </div>
      <div className="max-h-96 space-y-3 overflow-y-auto rounded-md border p-3">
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
        {detail?.messages.length === 0 && <p className="text-sm text-muted-foreground">Nenhuma mensagem ainda.</p>}
      </div>
      <div className="flex gap-2">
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
        <Button variant="outline" onClick={handleGenerate} disabled={generateMessage.isPending} title="Gerar mensagem com IA">
          <Sparkles className="size-4" />
        </Button>
        <Button onClick={handleSend} disabled={!draft.trim() || sendMessage.isPending}>
          <Send className="size-4" />
        </Button>
      </div>
    </div>
  )
}
