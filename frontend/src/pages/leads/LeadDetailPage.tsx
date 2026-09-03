import { ArrowLeft, Sparkles } from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { LeadAttachmentsTab } from '@/components/leads/LeadAttachmentsTab'
import { LeadNotesTab } from '@/components/leads/LeadNotesTab'
import { LeadTagsSection } from '@/components/leads/LeadTagsSection'
import { LeadTimelineTab } from '@/components/leads/LeadTimelineTab'
import { LeadConversationsTab } from '@/components/leads/LeadConversationsTab'
import { MergeLeadDialog } from '@/components/leads/MergeLeadDialog'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { useDeleteLead, useLeadDetail } from '@/hooks/useLeads'
import { useAuth } from '@/store/auth-store'
import { LEAD_SOURCE_LABELS, LEAD_STATUS_LABELS } from '@/types/lead'
import { formatCurrency } from '@/utils/format'

export function LeadDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const { data, isPending } = useLeadDetail(id)
  const deleteLead = useDeleteLead()
  const { hasPermission } = useAuth()

  if (isPending || !data) {
    return <p className="text-sm text-muted-foreground">Carregando...</p>
  }

  const { lead, notes, activities, attachments, aiSuggestedProperties } = data

  async function handleDelete() {
    if (!id) return
    if (!window.confirm(`Excluir o lead "${lead.name}"? Notas, histórico e anexos serão perdidos e isso não pode ser desfeito.`)) return
    await deleteLead.mutateAsync(id)
    navigate('/leads')
  }

  return (
    <div className="space-y-6">
      <Link to="/leads" className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="size-4" /> Voltar para leads
      </Link>

      <div className="flex items-start justify-between">
        <div className="space-y-2">
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-semibold">{lead.name}</h1>
            <Badge variant="outline">{LEAD_STATUS_LABELS[lead.status]}</Badge>
          </div>
          <LeadTagsSection leadId={lead.id} tags={lead.tags} />
        </div>
        <div className="flex gap-2">
          {hasPermission('LEAD_MERGE') && <MergeLeadDialog leadId={lead.id} />}
          {hasPermission('LEAD_DELETE') && (
            <Button variant="outline" size="sm" onClick={handleDelete}>Excluir</Button>
          )}
        </div>
      </div>

      <Card>
        <CardContent className="grid grid-cols-2 gap-4 pt-6 text-sm sm:grid-cols-3">
          <Info label="E-mail" value={lead.email} />
          <Info label="Telefone" value={lead.phone} />
          <Info label="Origem" value={LEAD_SOURCE_LABELS[lead.source]} />
          <Info label="Responsável" value={lead.responsible?.label} />
          <Info label="Cliente vinculado" value={lead.client?.label} />
          <Info label="Imóvel de interesse" value={lead.property?.label} />
          <Info label="Cidade/UF" value={[lead.city, lead.state].filter(Boolean).join('/') || undefined} />
          <Info label="Faixa de preço" value={
            lead.priceRangeMin || lead.priceRangeMax
              ? `${formatCurrency(lead.priceRangeMin)} - ${formatCurrency(lead.priceRangeMax)}`
              : undefined
          } />
          <Info label="Score" value={lead.score?.toString()} />
          {lead.interest && <Info label="Interesse" value={lead.interest} />}
          {lead.lossReason && <Info label="Motivo da perda" value={lead.lossReason} />}
        </CardContent>
      </Card>

      {lead.aiAnalyzedAt && (
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Sparkles className="size-4 text-muted-foreground" />
              Análise da IA
            </CardTitle>
            <CardDescription>Score, chance de venda e sugestões calculados automaticamente</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4 text-sm">
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-3">
              <Info label="Chance de venda" value={lead.aiSellChancePercent != null ? `${lead.aiSellChancePercent}%` : undefined} />
            </div>
            {lead.aiScoreReasoning && <p className="text-muted-foreground">{lead.aiScoreReasoning}</p>}

            {lead.aiSuggestedAgent && (
              <div>
                <p className="mb-1 text-xs text-muted-foreground">Corretor sugerido</p>
                <div className="flex w-fit items-center gap-2 rounded-full border bg-muted/40 py-1 pr-3 pl-1">
                  <Avatar className="size-6">
                    <AvatarFallback className="text-[10px]">{initialsOf(lead.aiSuggestedAgent.label ?? '?')}</AvatarFallback>
                  </Avatar>
                  <span className="text-xs font-medium">{lead.aiSuggestedAgent.label}</span>
                </div>
                {lead.aiSuggestedAgentReasoning && (
                  <p className="mt-1 text-xs text-muted-foreground">{lead.aiSuggestedAgentReasoning}</p>
                )}
              </div>
            )}

            {aiSuggestedProperties.length > 0 && (
              <div>
                <p className="mb-1 text-xs text-muted-foreground">Imóveis sugeridos</p>
                <div className="flex flex-wrap gap-2">
                  {aiSuggestedProperties.map((property) => (
                    <Badge key={property.id} variant="outline">{property.label}</Badge>
                  ))}
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}

      <Tabs defaultValue="notes">
        <TabsList>
          <TabsTrigger value="notes">Notas ({notes.length})</TabsTrigger>
          <TabsTrigger value="timeline">Histórico ({activities.length})</TabsTrigger>
          <TabsTrigger value="attachments">Anexos ({attachments.length})</TabsTrigger>
          <TabsTrigger value="conversations">Conversas</TabsTrigger>
        </TabsList>
        <TabsContent value="notes"><LeadNotesTab leadId={lead.id} notes={notes} /></TabsContent>
        <TabsContent value="timeline"><LeadTimelineTab activities={activities} /></TabsContent>
        <TabsContent value="attachments"><LeadAttachmentsTab leadId={lead.id} attachments={attachments} /></TabsContent>
        <TabsContent value="conversations"><LeadConversationsTab leadId={lead.id} /></TabsContent>
      </Tabs>
    </div>
  )
}

function Info({ label, value }: { label: string; value?: string | null }) {
  return (
    <div>
      <p className="text-xs text-muted-foreground">{label}</p>
      <p>{value || '—'}</p>
    </div>
  )
}

function initialsOf(name: string): string {
  return name.split(' ').slice(0, 2).map((part) => part[0]).join('').toUpperCase()
}
