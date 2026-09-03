import { Check, Square } from 'lucide-react'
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
import { useLeads } from '@/hooks/useLeads'
import { useCreateBulkCampaign, useWhatsAppInstances, useWhatsAppTemplates } from '@/hooks/useWhatsApp'

export function BulkCampaignDialog() {
  const [open, setOpen] = useState(false)
  const [name, setName] = useState('')
  const [instanceId, setInstanceId] = useState('')
  const [templateId, setTemplateId] = useState('')
  const [customMessage, setCustomMessage] = useState('')
  const [selectedLeadIds, setSelectedLeadIds] = useState<string[]>([])
  const [recipientSearch, setRecipientSearch] = useState('')

  const { data: instances } = useWhatsAppInstances()
  const { data: templates } = useWhatsAppTemplates()
  const { data: leads } = useLeads({})
  const createCampaign = useCreateBulkCampaign()

  const leadsWithPhone = leads?.filter((lead) => !!lead.phone) ?? []
  const term = recipientSearch.trim().toLowerCase()
  const visibleLeads = term
    ? leadsWithPhone.filter((lead) => lead.name.toLowerCase().includes(term) || lead.phone?.includes(term))
    : leadsWithPhone

  function toggleLead(id: string) {
    setSelectedLeadIds((current) => (current.includes(id) ? current.filter((l) => l !== id) : [...current, id]))
  }

  function resetForm() {
    setName('')
    setInstanceId('')
    setTemplateId('')
    setCustomMessage('')
    setSelectedLeadIds([])
    setRecipientSearch('')
  }

  async function handleSubmit() {
    if (!name.trim() || !instanceId || selectedLeadIds.length === 0) return
    if (!templateId && !customMessage.trim()) return
    await createCampaign.mutateAsync({
      instanceId,
      name,
      templateId: templateId || undefined,
      messageContent: templateId ? undefined : customMessage,
      leadIds: selectedLeadIds,
    })
    resetForm()
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button>Novo disparo em massa</Button>} />
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>Disparo em massa</DialogTitle>
        </DialogHeader>
        <div className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="campaign-name">Nome da campanha</Label>
            <Input id="campaign-name" value={name} onChange={(e) => setName(e.target.value)} />
          </div>

          <div className="space-y-2">
            <Label>Número de origem</Label>
            <Select value={instanceId} onValueChange={(value) => setInstanceId(value ?? '')}>
              <SelectTrigger className="w-full"><SelectValue placeholder="Selecione o número conectado" /></SelectTrigger>
              <SelectContent>
                {instances?.filter((i) => i.status === 'CONNECTED').map((instance) => (
                  <SelectItem key={instance.id} value={instance.id}>{instance.name}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="space-y-2">
            <Label>Mensagem</Label>
            <Select value={templateId} onValueChange={(value) => setTemplateId(value ?? '')}>
              <SelectTrigger className="w-full"><SelectValue placeholder="Usar um template (opcional)" /></SelectTrigger>
              <SelectContent>
                {templates?.map((template) => (
                  <SelectItem key={template.id} value={template.id}>{template.title}</SelectItem>
                ))}
              </SelectContent>
            </Select>
            {!templateId && (
              <Textarea
                rows={3}
                value={customMessage}
                onChange={(e) => setCustomMessage(e.target.value)}
                placeholder="Ou escreva uma mensagem personalizada (use {{nome}} para o nome do lead)"
              />
            )}
          </div>

          <div className="space-y-2">
            <Label>Destinatários ({selectedLeadIds.length} selecionados)</Label>
            <Input
              value={recipientSearch}
              onChange={(e) => setRecipientSearch(e.target.value)}
              placeholder="Buscar por nome ou telefone..."
            />
            <div className="max-h-48 space-y-1 overflow-y-auto rounded-md border p-2">
              {visibleLeads.map((lead) => (
                <button
                  key={lead.id}
                  type="button"
                  onClick={() => toggleLead(lead.id)}
                  className="flex w-full items-center gap-2 rounded-md px-2 py-1 text-left text-sm hover:bg-accent/50"
                >
                  {selectedLeadIds.includes(lead.id) ? (
                    <Check className="size-3.5 text-primary" />
                  ) : (
                    <Square className="size-3.5 text-muted-foreground" />
                  )}
                  <span>{lead.name}</span>
                  <span className="ml-auto text-xs text-muted-foreground">{lead.phone}</span>
                </button>
              ))}
              {leadsWithPhone.length === 0 && <p className="px-2 text-xs text-muted-foreground">Nenhum lead com telefone cadastrado.</p>}
              {leadsWithPhone.length > 0 && visibleLeads.length === 0 && (
                <p className="px-2 text-xs text-muted-foreground">Nenhum lead encontrado para "{recipientSearch}".</p>
              )}
            </div>
          </div>
        </div>
        <DialogFooter>
          <Button
            onClick={handleSubmit}
            disabled={!name.trim() || !instanceId || selectedLeadIds.length === 0 || (!templateId && !customMessage.trim()) || createCampaign.isPending}
          >
            {createCampaign.isPending ? 'Enviando...' : `Disparar para ${selectedLeadIds.length}`}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
