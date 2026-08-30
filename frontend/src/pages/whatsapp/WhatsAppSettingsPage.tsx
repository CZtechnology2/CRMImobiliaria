import { Trash2 } from 'lucide-react'
import { AutoReplyRuleDialog } from '@/components/whatsapp/AutoReplyRuleDialog'
import { BulkCampaignDialog } from '@/components/whatsapp/BulkCampaignDialog'
import { ConnectInstanceDialog } from '@/components/whatsapp/ConnectInstanceDialog'
import { InstanceCard } from '@/components/whatsapp/InstanceCard'
import { OptOutsTab } from '@/components/whatsapp/OptOutsTab'
import { TemplateDialog } from '@/components/whatsapp/TemplateDialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useAutoReplyRules, useBulkCampaigns, useDeleteAutoReplyRule, useDeleteTemplate, useWhatsAppInstances, useWhatsAppTemplates } from '@/hooks/useWhatsApp'
import { BULK_CAMPAIGN_STATUS_LABELS } from '@/types/whatsapp'
import { formatDateTime } from '@/utils/format'

export function WhatsAppSettingsPage() {
  const { data: instances, isPending: instancesPending } = useWhatsAppInstances()
  const { data: templates } = useWhatsAppTemplates()
  const { data: rules } = useAutoReplyRules()
  const { data: campaigns } = useBulkCampaigns()
  const deleteTemplate = useDeleteTemplate()
  const deleteRule = useDeleteAutoReplyRule()

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">WhatsApp</h1>
        <p className="text-sm text-muted-foreground">Conecte números, configure respostas automáticas e dispare mensagens em massa.</p>
      </div>

      <Tabs defaultValue="instances">
        <TabsList>
          <TabsTrigger value="instances">Números</TabsTrigger>
          <TabsTrigger value="templates">Templates</TabsTrigger>
          <TabsTrigger value="auto-reply">Resposta automática</TabsTrigger>
          <TabsTrigger value="bulk">Disparo em massa</TabsTrigger>
          <TabsTrigger value="opt-outs">Descadastros</TabsTrigger>
        </TabsList>

        <TabsContent value="instances" className="space-y-4">
          <ConnectInstanceDialog />
          {instancesPending && <p className="text-sm text-muted-foreground">Carregando...</p>}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            {instances?.map((instance) => <InstanceCard key={instance.id} instance={instance} />)}
          </div>
          {!instancesPending && instances?.length === 0 && (
            <p className="text-sm text-muted-foreground">Nenhum número conectado ainda.</p>
          )}
        </TabsContent>

        <TabsContent value="templates" className="space-y-4">
          <TemplateDialog />
          <div className="space-y-2">
            {templates?.map((template) => (
              <div key={template.id} className="flex items-start justify-between rounded-md border p-3">
                <div>
                  <p className="text-sm font-medium">{template.title}</p>
                  <p className="text-sm text-muted-foreground">{template.content}</p>
                </div>
                <Button variant="ghost" size="sm" onClick={() => deleteTemplate.mutate(template.id)}>
                  <Trash2 className="size-3.5" />
                </Button>
              </div>
            ))}
            {templates?.length === 0 && <p className="text-sm text-muted-foreground">Nenhum template cadastrado.</p>}
          </div>
        </TabsContent>

        <TabsContent value="auto-reply" className="space-y-4">
          <AutoReplyRuleDialog />
          <div className="space-y-2">
            {rules?.map((rule) => (
              <div key={rule.id} className="flex items-start justify-between rounded-md border p-3">
                <div>
                  <p className="text-sm font-medium">
                    {rule.triggerType === 'ANY_MESSAGE' ? 'Qualquer mensagem' : `Contém "${rule.keyword}"`}
                  </p>
                  <p className="text-sm text-muted-foreground">{rule.responseMessage}</p>
                </div>
                <Button variant="ghost" size="sm" onClick={() => deleteRule.mutate(rule.id)}>
                  <Trash2 className="size-3.5" />
                </Button>
              </div>
            ))}
            {rules?.length === 0 && <p className="text-sm text-muted-foreground">Nenhuma regra cadastrada.</p>}
          </div>
        </TabsContent>

        <TabsContent value="bulk" className="space-y-4">
          <BulkCampaignDialog />
          <Card>
            <CardHeader>
              <CardTitle className="text-sm">Campanhas</CardTitle>
            </CardHeader>
            <CardContent>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Nome</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Enviados</TableHead>
                    <TableHead>Falhas</TableHead>
                    <TableHead>Criada em</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {campaigns?.map((campaign) => (
                    <TableRow key={campaign.id}>
                      <TableCell>{campaign.name}</TableCell>
                      <TableCell><Badge variant="outline">{BULK_CAMPAIGN_STATUS_LABELS[campaign.status]}</Badge></TableCell>
                      <TableCell>{campaign.sentCount} / {campaign.totalRecipients}</TableCell>
                      <TableCell>{campaign.failedCount}</TableCell>
                      <TableCell>{formatDateTime(campaign.createdAt)}</TableCell>
                    </TableRow>
                  ))}
                  {campaigns?.length === 0 && (
                    <TableRow>
                      <TableCell colSpan={5} className="text-center text-muted-foreground">Nenhuma campanha disparada ainda.</TableCell>
                    </TableRow>
                  )}
                </TableBody>
              </Table>
            </CardContent>
          </Card>
        </TabsContent>

        <TabsContent value="opt-outs">
          <OptOutsTab />
        </TabsContent>
      </Tabs>
    </div>
  )
}
