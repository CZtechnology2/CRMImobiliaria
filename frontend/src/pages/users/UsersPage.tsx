import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { CreateUserDialog } from '@/components/users/CreateUserDialog'
import { useDeleteUser, useUsers } from '@/hooks/useUsers'
import { useAuth } from '@/store/auth-store'
import { roleLabel } from '@/types/user'
import { formatDateTime } from '@/utils/format'

export function UsersPage() {
  const { data: users, isPending } = useUsers()
  const deleteUser = useDeleteUser()
  const { hasPermission, user: currentUser } = useAuth()

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Usuários</h1>
          <p className="text-sm text-muted-foreground">Gerencie os membros da sua equipe e seus papéis.</p>
        </div>
        {hasPermission('USER_CREATE') && <CreateUserDialog />}
      </div>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Nome</TableHead>
            <TableHead>E-mail</TableHead>
            <TableHead>Papel</TableHead>
            <TableHead>Cidade</TableHead>
            <TableHead>Status</TableHead>
            <TableHead>Criado em</TableHead>
            {hasPermission('USER_DELETE') && <TableHead className="text-right">Ações</TableHead>}
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={7} className="text-center text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {users?.map((user) => (
            <TableRow key={user.id}>
              <TableCell>{user.name}</TableCell>
              <TableCell>{user.email}</TableCell>
              <TableCell>{roleLabel(user.role)}</TableCell>
              <TableCell>{user.city ?? '—'}</TableCell>
              <TableCell>
                <Badge variant={user.status === 'ACTIVE' ? 'default' : 'secondary'}>
                  {user.status === 'ACTIVE' ? 'Ativo' : 'Inativo'}
                </Badge>
              </TableCell>
              <TableCell>{formatDateTime(user.createdAt)}</TableCell>
              {hasPermission('USER_DELETE') && (
                <TableCell className="text-right">
                  <Button
                    variant="ghost"
                    size="sm"
                    disabled={user.id === currentUser?.id || deleteUser.isPending}
                    onClick={() => {
                      if (window.confirm(`Excluir o usuário "${user.name}"? Isso não pode ser desfeito.`)) {
                        deleteUser.mutate(user.id)
                      }
                    }}
                  >
                    Excluir
                  </Button>
                </TableCell>
              )}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  )
}
