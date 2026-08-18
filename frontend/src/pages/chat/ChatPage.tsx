import { Send } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { useConversations, useCreateConversation, useMarkConversationRead, useMessages, useSendMessage } from '@/hooks/useChat'
import { useUsers } from '@/hooks/useUsers'
import { useAuth } from '@/store/auth-store'
import type { ChatConversationRecord } from '@/types/chat'
import { formatDateTime } from '@/utils/format'

function conversationLabel(conversation: ChatConversationRecord, currentUserId: string | undefined): string {
  if (conversation.type === 'GROUP') return conversation.name ?? 'Grupo'
  const other = conversation.participants.find((p) => p.id !== currentUserId)
  return other?.label ?? 'Conversa'
}

export function ChatPage() {
  const { user } = useAuth()
  const { data: conversations } = useConversations()
  const { data: users } = useUsers()
  const createConversation = useCreateConversation()
  const markRead = useMarkConversationRead()

  const [selectedId, setSelectedId] = useState<string | undefined>(undefined)
  const { data: messages } = useMessages(selectedId)
  const sendMessage = useSendMessage(selectedId ?? '')
  const [draft, setDraft] = useState('')

  useEffect(() => {
    if (!selectedId && conversations && conversations.length > 0) {
      setSelectedId(conversations[0].id)
    }
  }, [conversations, selectedId])

  useEffect(() => {
    if (selectedId) markRead.mutate(selectedId)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedId, messages?.length])

  const teammatesWithoutChat = (users ?? []).filter((u) => {
    if (u.id === user?.id) return false
    return !conversations?.some((c) => c.type === 'DIRECT' && c.participants.some((p) => p.id === u.id))
  })

  async function handleStartConversation(userId: string) {
    const conversation = await createConversation.mutateAsync({ participantUserIds: [userId] })
    setSelectedId(conversation.id)
  }

  async function handleSend() {
    if (!draft.trim() || !selectedId) return
    await sendMessage.mutateAsync(draft.trim())
    setDraft('')
  }

  const selectedConversation = conversations?.find((c) => c.id === selectedId)

  return (
    <div className="grid h-[calc(100vh-10rem)] grid-cols-[280px_1fr] gap-4">
      <div className="space-y-4 overflow-y-auto border-r pr-4">
        <div>
          <p className="mb-2 text-xs font-medium text-muted-foreground">Conversas</p>
          <div className="space-y-1">
            {conversations?.map((conversation) => (
              <button
                key={conversation.id}
                type="button"
                onClick={() => setSelectedId(conversation.id)}
                className={`flex w-full items-center justify-between rounded-md px-2 py-2 text-left text-sm hover:bg-accent/50 ${
                  selectedId === conversation.id ? 'bg-accent' : ''
                }`}
              >
                <span className="truncate">{conversationLabel(conversation, user?.id)}</span>
                {conversation.unreadCount > 0 && <Badge variant="default">{conversation.unreadCount}</Badge>}
              </button>
            ))}
            {conversations?.length === 0 && <p className="px-2 text-xs text-muted-foreground">Nenhuma conversa ainda.</p>}
          </div>
        </div>

        {teammatesWithoutChat.length > 0 && (
          <div>
            <p className="mb-2 text-xs font-medium text-muted-foreground">Iniciar conversa</p>
            <div className="space-y-1">
              {teammatesWithoutChat.map((u) => (
                <button
                  key={u.id}
                  type="button"
                  onClick={() => handleStartConversation(u.id)}
                  className="flex w-full items-center rounded-md px-2 py-2 text-left text-sm text-muted-foreground hover:bg-accent/50"
                >
                  {u.name}
                </button>
              ))}
            </div>
          </div>
        )}
      </div>

      <div className="flex flex-col">
        {!selectedConversation && (
          <p className="m-auto text-sm text-muted-foreground">Selecione uma conversa ou inicie uma nova.</p>
        )}
        {selectedConversation && (
          <>
            <div className="border-b pb-2">
              <p className="font-medium">{conversationLabel(selectedConversation, user?.id)}</p>
            </div>
            <div className="flex-1 space-y-3 overflow-y-auto py-3">
              {messages?.map((message) => {
                const isMine = message.sender.id === user?.id
                return (
                  <div key={message.id} className={`flex ${isMine ? 'justify-end' : 'justify-start'}`}>
                    <div className={`max-w-sm rounded-lg px-3 py-2 text-sm ${isMine ? 'bg-primary text-primary-foreground' : 'bg-muted'}`}>
                      {!isMine && <p className="text-xs font-medium opacity-70">{message.sender.label}</p>}
                      <p>{message.content}</p>
                      <p className="mt-1 text-[10px] opacity-60">{formatDateTime(message.createdAt)}</p>
                    </div>
                  </div>
                )
              })}
              {messages?.length === 0 && <p className="text-sm text-muted-foreground">Nenhuma mensagem ainda. Diga olá!</p>}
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
              <Button onClick={handleSend} disabled={!draft.trim() || sendMessage.isPending}>
                <Send className="size-4" />
              </Button>
            </div>
          </>
        )}
      </div>
    </div>
  )
}
