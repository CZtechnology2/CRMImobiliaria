import { useState } from 'react'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { useCreateAutoReplyRule } from '@/hooks/useWhatsApp'
import type { AutoReplyTriggerType } from '@/types/whatsapp'

export function AutoReplyRuleDialog() {
  const [open, setOpen] = useState(false)
  const [triggerType, setTriggerType] = useState<AutoReplyTriggerType>('ANY_MESSAGE')
  const [keyword, setKeyword] = useState('')
  const [responseMessage, setResponseMessage] = useState('')
  const createRule = useCreateAutoReplyRule()

  async function handleSubmit() {
    if (!responseMessage.trim()) return
    if (triggerType === 'KEYWORD' && !keyword.trim()) return
    await createRule.mutateAsync({
      triggerType,
      keyword: triggerType === 'KEYWORD' ? keyword.trim() : undefined,
      responseMessage,
      active: true,
    })
    setKeyword('')
    setResponseMessage('')
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button variant="outline">Nova regra</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Nova regra de resposta automática</DialogTitle>
        </DialogHeader>
        <div className="space-y-3">
          <div className="space-y-2">
            <Label>Disparar quando</Label>
            <Select value={triggerType} onValueChange={(value) => setTriggerType((value as AutoReplyTriggerType) ?? 'ANY_MESSAGE')}>
              <SelectTrigger className="w-full"><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ANY_MESSAGE">Qualquer mensagem recebida</SelectItem>
                <SelectItem value="KEYWORD">Mensagem contém uma palavra-chave</SelectItem>
              </SelectContent>
            </Select>
          </div>
          {triggerType === 'KEYWORD' && (
            <div className="space-y-2">
              <Label htmlFor="rule-keyword">Palavra-chave</Label>
              <Input id="rule-keyword" value={keyword} onChange={(e) => setKeyword(e.target.value)} placeholder="Ex.: horário" />
            </div>
          )}
          <div className="space-y-2">
            <Label htmlFor="rule-response">Resposta automática</Label>
            <Textarea id="rule-response" rows={4} value={responseMessage} onChange={(e) => setResponseMessage(e.target.value)} />
          </div>
        </div>
        <DialogFooter>
          <Button onClick={handleSubmit} disabled={!responseMessage.trim() || createRule.isPending}>
            {createRule.isPending ? 'Salvando...' : 'Criar regra'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
