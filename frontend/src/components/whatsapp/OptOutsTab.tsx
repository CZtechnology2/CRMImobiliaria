import { useState } from 'react'
import { Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useDeleteOptOut, useOptOuts } from '@/hooks/useWhatsApp'
import { OPT_OUT_SOURCE_LABELS } from '@/types/whatsapp'
import { formatDateTime } from '@/utils/format'

/**
 * Lista de números que pediram para não receber mais mensagens (ver
 * WhatsAppOptOutGuard no backend). "Remover da lista de bloqueio" é a única
 * ação possível aqui — reincluir manualmente um número na lista (ex.: um
 * contato que pediu para parar de receber e depois mudou de ideia) exigiria
 * um formulário à parte; não faz parte do escopo desta tela, que é sobre
 * desbloquear, não bloquear.
 */
export function OptOutsTab() {
  const [phoneFilter, setPhoneFilter] = useState('')
  const { data: optOuts, isPending } = useOptOuts(phoneFilter || undefined)
  const deleteOptOut = useDeleteOptOut()

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-sm">Descadastros</CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        <p className="text-sm text-muted-foreground">
          Contatos que pediram para parar de receber mensagens (via palavra-chave ou inclusão manual). Nenhum envio
          automático, de campanha ou da IA chega a estes números.
        </p>
        <Input
          placeholder="Buscar por telefone..."
          value={phoneFilter}
          onChange={(event) => setPhoneFilter(event.target.value)}
          className="max-w-xs"
        />
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Telefone</TableHead>
              <TableHead>Motivo</TableHead>
              <TableHead>Origem</TableHead>
              <TableHead>Descadastrado em</TableHead>
              <TableHead />
            </TableRow>
          </TableHeader>
          <TableBody>
            {optOuts?.map((optOut) => (
              <TableRow key={optOut.id}>
                <TableCell>{optOut.phone}</TableCell>
                <TableCell>{optOut.reason ?? '—'}</TableCell>
                <TableCell>{OPT_OUT_SOURCE_LABELS[optOut.source]}</TableCell>
                <TableCell>{formatDateTime(optOut.createdAt)}</TableCell>
                <TableCell>
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      if (window.confirm(`Remover ${optOut.phone} da lista de bloqueio? Ele voltará a receber mensagens.`)) {
                        deleteOptOut.mutate(optOut.id)
                      }
                    }}
                  >
                    <Trash2 className="mr-1.5 size-3.5" /> Remover da lista de bloqueio
                  </Button>
                </TableCell>
              </TableRow>
            ))}
            {!isPending && optOuts?.length === 0 && (
              <TableRow>
                <TableCell colSpan={5} className="text-center text-muted-foreground">
                  Nenhum descadastro registrado.
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
      </CardContent>
    </Card>
  )
}
