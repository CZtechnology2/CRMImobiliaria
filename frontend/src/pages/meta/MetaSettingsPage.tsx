import { Sparkles, Unplug } from 'lucide-react'
import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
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
import { useConnectMetaInstance, useDisconnectMetaInstance, useMetaInstances, useSetMetaInstanceAiAgentEnabled } from '@/hooks/useMeta'
import { CHANNEL_LABELS } from '@/types/conversation'
import type { ConnectMetaInstancePayload } from '@/types/meta'
import { WHATSAPP_INSTANCE_STATUS_LABELS } from '@/types/whatsapp'

const STATUS_VARIANT: Record<string, 'default' | 'secondary' | 'destructive'> = {
  CONNECTED: 'default',
  CONNECTING: 'secondary',
  DISCONNECTED: 'destructive',
}

function ConnectMetaInstanceDialog() {
  const [open, setOpen] = useState(false)
  const [name, setName] = useState('')
  const [channel, setChannel] = useState<ConnectMetaInstancePayload['channel']>('INSTAGRAM')
  const [pageId, setPageId] = useState('')
  const [igBusinessAccountId, setIgBusinessAccountId] = useState('')
  const [pageAccessToken, setPageAccessToken] = useState('')
  const connect = useConnectMetaInstance()

  const missingId = channel === 'INSTAGRAM' ? !igBusinessAccountId.trim() : !pageId.trim()

  function resetForm() {
    setName('')
    setPageId('')
    setIgBusinessAccountId('')
    setPageAccessToken('')
  }

  async function handleSubmit() {
    if (!name.trim() || !pageAccessToken.trim() || missingId) return
    await connect.mutateAsync({
      name: name.trim(),
      channel,
      pageId: pageId.trim() || undefined,
      igBusinessAccountId: igBusinessAccountId.trim() || undefined,
      pageAccessToken: pageAccessToken.trim(),
    })
    resetForm()
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button>Conectar conta</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Conectar Instagram ou Messenger</DialogTitle>
        </DialogHeader>
        <div className="space-y-3">
          <div className="space-y-2">
            <Label htmlFor="meta-instance-name">Nome de identificação</Label>
            <Input id="meta-instance-name" placeholder="Ex.: Instagram da imobiliária" value={name} onChange={(e) => setName(e.target.value)} />
          </div>

          <div className="space-y-2">
            <Label>Canal</Label>
            <Select value={channel} onValueChange={(value) => value && setChannel(value as ConnectMetaInstancePayload['channel'])}>
              <SelectTrigger className="w-full"><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="INSTAGRAM">Instagram</SelectItem>
                <SelectItem value="MESSENGER">Messenger</SelectItem>
              </SelectContent>
            </Select>
          </div>

          {channel === 'INSTAGRAM' ? (
            <div className="space-y-2">
              <Label htmlFor="ig-business-account-id">ID da conta comercial do Instagram</Label>
              <Input
                id="ig-business-account-id"
                name="ig-business-account-id"
                autoComplete="off"
                value={igBusinessAccountId}
                onChange={(e) => setIgBusinessAccountId(e.target.value)}
              />
            </div>
          ) : (
            <div className="space-y-2">
              <Label htmlFor="page-id">ID da Page do Facebook</Label>
              <Input
                id="page-id"
                name="page-id"
                autoComplete="off"
                value={pageId}
                onChange={(e) => setPageId(e.target.value)}
              />
            </div>
          )}

          <div className="space-y-2">
            <Label htmlFor="page-access-token">Page Access Token</Label>
            {/*
              Deliberadamente `type="text"`, não `password`: um campo mascarado logo
              após um campo de texto é exatamente o padrão que o gerenciador de senhas
              do navegador reconhece como formulário de login, e ele preenche os dois
              com as credenciais salvas do usuário atual — neste caso, o e-mail e a
              senha do próprio admin logado, achando que é um "token" de acesso. Isso
              já foi visto acontecendo em teste manual. `autoComplete="off"` sozinho
              não é suficiente (Chrome ignora `off` nesse cenário heurístico).
            */}
            <Input
              id="page-access-token"
              name="meta-page-access-token"
              type="text"
              autoComplete="off"
              value={pageAccessToken}
              onChange={(e) => setPageAccessToken(e.target.value)}
            />
            <p className="text-xs text-muted-foreground">
              Gerado no Graph API Explorer da Meta, com as permissões pages_messaging e instagram_manage_messages.
            </p>
          </div>
        </div>
        <DialogFooter>
          <Button onClick={handleSubmit} disabled={!name.trim() || !pageAccessToken.trim() || missingId || connect.isPending}>
            {connect.isPending ? 'Conectando...' : 'Conectar'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export function MetaSettingsPage() {
  const { data: instances, isPending } = useMetaInstances()
  const setAiAgentEnabled = useSetMetaInstanceAiAgentEnabled()
  const disconnect = useDisconnectMetaInstance()

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Instagram e Messenger</h1>
        <p className="text-sm text-muted-foreground">Conecte contas do Instagram e Páginas do Facebook para receber e responder mensagens pelo CRM.</p>
      </div>

      <ConnectMetaInstanceDialog />

      {isPending && <p className="text-sm text-muted-foreground">Carregando...</p>}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        {instances?.map((instance) => (
          <Card key={instance.id}>
            <CardHeader className="flex flex-row items-center justify-between space-y-0">
              <CardTitle className="text-base">{instance.name}</CardTitle>
              <div className="flex items-center gap-2">
                <Badge variant="outline">{CHANNEL_LABELS[instance.channel]}</Badge>
                <Badge variant={STATUS_VARIANT[instance.status]}>{WHATSAPP_INSTANCE_STATUS_LABELS[instance.status]}</Badge>
              </div>
            </CardHeader>
            <CardContent className="space-y-3">
              {instance.externalAccountId && <p className="text-sm text-muted-foreground">{instance.externalAccountId}</p>}
              <Button
                size="sm"
                variant={instance.aiAgentEnabled ? 'default' : 'outline'}
                onClick={() => setAiAgentEnabled.mutate({ id: instance.id, enabled: !instance.aiAgentEnabled })}
                disabled={setAiAgentEnabled.isPending}
              >
                <Sparkles className="mr-1.5 size-3.5" />
                Atendimento por IA: {instance.aiAgentEnabled ? 'ligado' : 'desligado'}
              </Button>
              <div>
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => {
                    if (window.confirm('Desconectar esta conta?')) {
                      disconnect.mutate(instance.id)
                    }
                  }}
                >
                  <Unplug className="mr-1.5 size-3.5" /> Desconectar
                </Button>
              </div>
            </CardContent>
          </Card>
        ))}
      </div>
      {!isPending && instances?.length === 0 && (
        <p className="text-sm text-muted-foreground">Nenhuma conta conectada ainda.</p>
      )}
    </div>
  )
}
