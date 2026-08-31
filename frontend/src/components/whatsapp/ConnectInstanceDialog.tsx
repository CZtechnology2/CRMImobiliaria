import { Check, Copy } from 'lucide-react'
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
  const [revealedSecret, setRevealedSecret] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)
  const connectInstance = useConnectInstance()

  async function handleSubmit() {
    if (!name.trim()) return
    if (usePhoneCode && !phoneNumber.trim()) return
    const created = await connectInstance.mutateAsync({
      name: name.trim(),
      pairingPhoneNumber: usePhoneCode ? phoneNumber.trim() : undefined,
    })
    // O segredo do webhook só vem nesta resposta — nunca mais é possível
    // recuperá-lo pela API depois disso. Segura o diálogo aberto para exibir
    // antes de fechar, em vez de já resetar/fechar como antes.
    setRevealedSecret(created.webhookSecret)
  }

  function handleDone() {
    setName('')
    setPhoneNumber('')
    setUsePhoneCode(false)
    setRevealedSecret(null)
    setCopied(false)
    setOpen(false)
  }

  async function handleCopy() {
    if (!revealedSecret) return
    await navigator.clipboard.writeText(revealedSecret)
    setCopied(true)
  }

  return (
    <Dialog open={open} onOpenChange={(next) => (next ? setOpen(true) : handleDone())}>
      <DialogTrigger render={<Button>Conectar número</Button>} />
      <DialogContent>
        {revealedSecret ? (
          <>
            <DialogHeader>
              <DialogTitle>Segredo do webhook gerado</DialogTitle>
            </DialogHeader>
            <div className="space-y-3">
              <p className="text-sm text-muted-foreground">
                Este segredo autentica as chamadas de webhook desta instância. Ele não será mostrado novamente —
                guarde-o agora se precisar dele para auditoria.
              </p>
              <div className="flex items-center gap-2">
                <Input readOnly value={revealedSecret} className="font-mono text-xs" />
                <Button type="button" variant="outline" size="sm" onClick={handleCopy}>
                  {copied ? <Check className="size-3.5" /> : <Copy className="size-3.5" />}
                </Button>
              </div>
            </div>
            <DialogFooter>
              <Button onClick={handleDone}>Entendi, fechar</Button>
            </DialogFooter>
          </>
        ) : (
          <>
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
                    Inclua o 55 do Brasil na frente (DDI + DDD + número). Sem o 55, o código gerado não vai parear com
                    o seu WhatsApp. Você vai digitar o código recebido em Configurações {'>'} Aparelhos conectados{' '}
                    {'>'} Conectar um aparelho {'>'} Conectar com número de telefone.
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
          </>
        )}
      </DialogContent>
    </Dialog>
  )
}
