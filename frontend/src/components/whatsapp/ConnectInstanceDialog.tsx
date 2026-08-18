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
import { useConnectInstance } from '@/hooks/useWhatsApp'

export function ConnectInstanceDialog() {
  const [open, setOpen] = useState(false)
  const [name, setName] = useState('')
  const [usePhoneCode, setUsePhoneCode] = useState(false)
  const [phoneNumber, setPhoneNumber] = useState('')
  const connectInstance = useConnectInstance()

  async function handleSubmit() {
    if (!name.trim()) return
    if (usePhoneCode && !phoneNumber.trim()) return
    await connectInstance.mutateAsync({
      name: name.trim(),
      pairingPhoneNumber: usePhoneCode ? phoneNumber.trim() : undefined,
    })
    setName('')
    setPhoneNumber('')
    setUsePhoneCode(false)
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button>Conectar número</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Conectar número de WhatsApp</DialogTitle>
        </DialogHeader>
        <div className="space-y-3">
          <div className="space-y-2">
            <Label htmlFor="instance-name">Nome de identificação</Label>
            <Input id="instance-name" placeholder="Ex.: Corretor Principal" value={name} onChange={(e) => setName(e.target.value)} />
          </div>

          {!usePhoneCode && (
            <p className="text-xs text-muted-foreground">
              Depois de criado, escaneie o QR Code com o WhatsApp do celular (Configurações {'>'} Aparelhos conectados).
            </p>
          )}

          <button
            type="button"
            onClick={() => setUsePhoneCode((v) => !v)}
            className="text-xs text-primary underline underline-offset-2"
          >
            {usePhoneCode ? 'Usar QR Code em vez disso' : 'Não consigo escanear o QR Code (sem câmera)'}
          </button>

          {usePhoneCode && (
            <div className="space-y-2">
              <Label htmlFor="pairing-phone">Número do WhatsApp</Label>
              <Input
                id="pairing-phone"
                placeholder="Ex.: 5511988887777"
                value={phoneNumber}
                onChange={(e) => setPhoneNumber(e.target.value)}
              />
              <p className="text-xs text-muted-foreground">
                Inclua o 55 do Brasil na frente (DDI + DDD + número). Sem o 55, o código gerado não vai parear com o
                seu WhatsApp. Você vai digitar o código recebido em Configurações {'>'} Aparelhos conectados {'>'}{' '}
                Conectar um aparelho {'>'} Conectar com número de telefone.
              </p>
            </div>
          )}
        </div>
        <DialogFooter>
          <Button
            onClick={handleSubmit}
            disabled={!name.trim() || (usePhoneCode && !phoneNumber.trim()) || connectInstance.isPending}
          >
            {connectInstance.isPending ? 'Conectando...' : usePhoneCode ? 'Gerar código' : 'Gerar QR Code'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
