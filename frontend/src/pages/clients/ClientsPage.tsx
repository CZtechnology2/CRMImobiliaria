import { Button } from '@/components/ui/button'
import { ClientDialog } from '@/components/clients/ClientDialog'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useClients, useDeleteClient } from '@/hooks/useClients'
import { useAuth } from '@/store/auth-store'

export function ClientsPage() {
  const { data: clients, isPending } = useClients()
  const deleteClient = useDeleteClient()
  const { hasPermission } = useAuth()

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Clientes</h1>
          <p className="text-sm text-muted-foreground">Pessoas e empresas relacionadas aos seus leads.</p>
        </div>
        {hasPermission('CLIENT_CREATE') && <ClientDialog trigger={<Button>Novo cliente</Button>} />}
      </div>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Nome</TableHead>
            <TableHead>E-mail</TableHead>
            <TableHead>Telefone</TableHead>
            <TableHead>Documento</TableHead>
            <TableHead className="text-right">Ações</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={5} className="text-center text-muted-foreground">Carregando...</TableCell>
            </TableRow>
          )}
          {clients?.map((client) => (
            <TableRow key={client.id}>
              <TableCell>{client.name}</TableCell>
              <TableCell>{client.email ?? '—'}</TableCell>
              <TableCell>{client.phone ?? '—'}</TableCell>
              <TableCell>{client.document ?? '—'}</TableCell>
              <TableCell className="flex justify-end gap-2">
                {hasPermission('CLIENT_UPDATE') && (
                  <ClientDialog client={client} trigger={<Button variant="ghost" size="sm">Editar</Button>} />
                )}
                {hasPermission('CLIENT_DELETE') && (
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      if (window.confirm(`Excluir o cliente "${client.name}"? Isso não pode ser desfeito.`)) {
                        deleteClient.mutate(client.id)
                      }
                    }}
                  >
                    Excluir
                  </Button>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  )
}
