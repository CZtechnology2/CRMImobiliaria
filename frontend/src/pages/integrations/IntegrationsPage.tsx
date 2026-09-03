import { Check, Copy, RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useIngestionLogs, useRegenerateWebhookToken, useWebhookConfig } from '@/hooks/useIngestion'
import { INGESTION_CHANNEL_LABELS, INGESTION_STATUS_LABELS, type IngestionStatus } from '@/types/ingestion'
import { LEAD_SOURCE_LABELS } from '@/types/lead'
import { formatDateTime } from '@/utils/format'

const API_BASE_URL = (import.meta.env.VITE_API_URL as string | undefined) ?? `${window.location.origin}/api/v1`

const STATUS_VARIANT: Record<IngestionStatus, 'default' | 'secondary' | 'destructive' | 'outline'> = {
  QUEUED: 'secondary',
  PROCESSED: 'default',
  DUPLICATE: 'outline',
  FAILED: 'destructive',
}

function WebhookUrlRow({ label, description, url }: { label: string; description: string; url: string }) {
  const [copied, setCopied] = useState(false)

  async function handleCopy() {
    await navigator.clipboard.writeText(url)
    setCopied(true)
    setTimeout(() => setCopied(false), 1500)
  }

  return (
    <div className="space-y-1.5 rounded-md border p-3">
      <div className="flex items-center justify-between gap-2">
        <p className="text-sm font-medium">{label}</p>
        <Button variant="ghost" size="sm" onClick={handleCopy}>
          {copied ? <Check className="mr-1.5 size-3.5" /> : <Copy className="mr-1.5 size-3.5" />}
          {copied ? 'Copiado' : 'Copiar'}
        </Button>
      </div>
      <p className="text-xs text-muted-foreground">{description}</p>
      <code className="block truncate rounded bg-muted px-2 py-1 text-xs">{url}</code>
    </div>
  )
}

export function IntegrationsPage() {
  const { data: config, isPending } = useWebhookConfig()
  const regenerate = useRegenerateWebhookToken()
  const { data: logs, isPending: logsPending } = useIngestionLogs()

  const token = config?.webhookToken ?? ''
  const baseUrl = `${API_BASE_URL}/webhooks/ingest/${token}`

  function handleRegenerate() {
    if (window.confirm('Gerar um novo token invalida todas as URLs de webhook atuais. Você precisará atualizar as integrações já configuradas (Facebook, Google, Zapier, etc.). Continuar?')) {
      regenerate.mutate()
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Integrações</h1>
        <p className="text-sm text-muted-foreground">
          Capture leads automaticamente de sites, portais e anúncios via webhook.
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>URLs de captura</CardTitle>
          <CardDescription>
            Configure estas URLs nas plataformas de origem dos seus leads. Novos leads entram automaticamente na
            fila de distribuição.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          {isPending && <p className="text-sm text-muted-foreground">Carregando...</p>}
          {!isPending && (
            <>
              <WebhookUrlRow
                label="Genérico (site, landing page, Zapier/Make → Zap/Viva Real/OLX)"
                description={'POST { name, email, phone, source, city, state, interest }'}
                url={baseUrl}
              />
              <WebhookUrlRow
                label="Facebook Lead Ads"
                description="Alimentado por uma automação que já resolveu o leadgen_id via Graph API (Zapier/Make ou job próprio)."
                url={`${baseUrl}/facebook-lead-ads`}
              />
              <WebhookUrlRow
                label="Google Ads (Lead Form Extensions)"
                description="Configure esta URL e use o token acima como a 'chave de verificação' na UI do Google Ads."
                url={`${baseUrl}/google-ads`}
              />
              <Button variant="outline" size="sm" onClick={handleRegenerate} disabled={regenerate.isPending}>
                <RefreshCw className="mr-1.5 size-3.5" />
                Gerar novo token
              </Button>
            </>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Histórico de ingestão</CardTitle>
          <CardDescription>Últimas 50 tentativas de captura, incluindo importações CSV/Excel.</CardDescription>
        </CardHeader>
        <CardContent>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Origem</TableHead>
                <TableHead>Canal</TableHead>
                <TableHead>Status</TableHead>
                <TableHead>Recebido em</TableHead>
                <TableHead>Detalhe</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {logsPending && (
                <TableRow>
                  <TableCell colSpan={5} className="text-center text-muted-foreground">Carregando...</TableCell>
                </TableRow>
              )}
              {!logsPending && logs?.length === 0 && (
                <TableRow>
                  <TableCell colSpan={5} className="text-center text-muted-foreground">Nenhuma ingestão registrada ainda.</TableCell>
                </TableRow>
              )}
              {logs?.map((logEntry) => (
                <TableRow key={logEntry.id}>
                  <TableCell>{LEAD_SOURCE_LABELS[logEntry.source]}</TableCell>
                  <TableCell>{INGESTION_CHANNEL_LABELS[logEntry.integration]}</TableCell>
                  <TableCell>
                    <Badge variant={STATUS_VARIANT[logEntry.status]}>{INGESTION_STATUS_LABELS[logEntry.status]}</Badge>
                  </TableCell>
                  <TableCell>{formatDateTime(logEntry.createdAt)}</TableCell>
                  <TableCell className="max-w-xs truncate text-xs text-muted-foreground">
                    {logEntry.errorMessage ?? (logEntry.leadId ? 'Lead vinculado' : '—')}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </CardContent>
      </Card>
    </div>
  )
}
