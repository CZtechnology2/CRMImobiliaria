import { RefreshCw, Sparkles, Unplug } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { useDisconnectInstance, useRefreshInstanceQrCode, useSetInstanceAiAgentEnabled, useSyncInstanceStatus } from '@/hooks/useWhatsApp'
import { WHATSAPP_INSTANCE_STATUS_LABELS, type WhatsAppInstanceRecord } from '@/types/whatsapp'

const STATUS_VARIANT: Record<string, 'default' | 'secondary' | 'destructive'> = {
  CONNECTED: 'default',
  CONNECTING: 'secondary',
  DISCONNECTED: 'destructive',
}

export function InstanceCard({ instance }: { instance: WhatsAppInstanceRecord }) {
  const refreshQrCode = useRefreshInstanceQrCode()
  const syncStatus = useSyncInstanceStatus()
  const disconnectInstance = useDisconnectInstance()
  const setAiAgentEnabled = useSetInstanceAiAgentEnabled()

  return (
    <Card>
      <CardHeader className="flex flex-row items-center justify-between space-y-0">
        <CardTitle className="text-base">{instance.name}</CardTitle>
        <Badge variant={STATUS_VARIANT[instance.status]}>{WHATSAPP_INSTANCE_STATUS_LABELS[instance.status]}</Badge>
      </CardHeader>
      <CardContent className="space-y-3">
        {instance.phoneNumber && <p className="text-sm text-muted-foreground">{instance.phoneNumber}</p>}

        <Button
          size="sm"
          variant={instance.aiAgentEnabled ? 'default' : 'outline'}
          onClick={() => setAiAgentEnabled.mutate({ id: instance.id, enabled: !instance.aiAgentEnabled })}
          disabled={setAiAgentEnabled.isPending}
        >
          <Sparkles className="mr-1.5 size-3.5" />
          Atendimento por IA: {instance.aiAgentEnabled ? 'ligado' : 'desligado'}
        </Button>

        {instance.status === 'CONNECTING' && instance.phonePairingCode && (
          <div className="flex flex-col items-center gap-2 rounded-md border p-3">
            <p className="font-mono text-2xl font-semibold tracking-widest">{instance.phonePairingCode}</p>
            <p className="text-center text-xs text-muted-foreground">
              No celular: WhatsApp {'>'} Configurações {'>'} Aparelhos conectados {'>'} Conectar um aparelho {'>'} Conectar
              com número de telefone, e digite este código.
            </p>
          </div>
        )}

        {instance.status === 'CONNECTING' && !instance.phonePairingCode && instance.qrCodeBase64 && (
          <div className="flex flex-col items-center gap-2 rounded-md border p-3">
            <img src={instance.qrCodeBase64} alt="QR Code para parear o WhatsApp" className="size-48" />
            <p className="text-center text-xs text-muted-foreground">
              Abra o WhatsApp no celular {'>'} Aparelhos conectados {'>'} Conectar um aparelho e escaneie este código.
            </p>
          </div>
        )}

        <div className="flex gap-2">
          <Button size="sm" variant="outline" onClick={() => refreshQrCode.mutate(instance.id)} disabled={refreshQrCode.isPending}>
            <RefreshCw className="mr-1.5 size-3.5" /> Atualizar QR
          </Button>
          <Button size="sm" variant="outline" onClick={() => syncStatus.mutate(instance.id)} disabled={syncStatus.isPending}>
            Verificar conexão
          </Button>
          <Button
            size="sm"
            variant="ghost"
            onClick={() => {
              if (window.confirm('Desconectar este número? Você poderá reconectar depois escaneando um novo QR Code.')) {
                disconnectInstance.mutate(instance.id)
              }
            }}
          >
            <Unplug className="mr-1.5 size-3.5" /> Desconectar
          </Button>
        </div>
      </CardContent>
    </Card>
  )
}
