import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useCreateUser } from '@/hooks/useUsers'
import { ASSIGNABLE_ROLES, type Role } from '@/types/user'

const ROLE_VALUES = ASSIGNABLE_ROLES.map((r) => r.value) as [Role, ...Role[]]

const schema = z.object({
  name: z.string().min(2, 'Informe o nome'),
  email: z.string().email('Informe um e-mail válido'),
  initialPassword: z.string().min(8, 'Mínimo de 8 caracteres'),
  role: z.enum(ROLE_VALUES, { message: 'Selecione um papel' }),
  city: z.string().optional(),
})

type FormValues = z.infer<typeof schema>

export function CreateUserDialog() {
  const [open, setOpen] = useState(false)
  const createUser = useCreateUser()

  const {
    register,
    control,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema) })

  async function onSubmit(values: FormValues) {
    await createUser.mutateAsync({ ...values, city: values.city || undefined })
    reset()
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button>Novo usuário</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Novo usuário</DialogTitle>
          <DialogDescription>Adicione um membro da equipe ao seu tenant.</DialogDescription>
        </DialogHeader>
        <form className="space-y-4" autoComplete="off" onSubmit={handleSubmit(onSubmit)}>
          <div className="space-y-2">
            <Label htmlFor="name">Nome</Label>
            <Input id="name" autoComplete="off" {...register('name')} />
            {errors.name && <p className="text-sm text-destructive">{errors.name.message}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor="email">E-mail</Label>
            <Input id="email" type="email" autoComplete="off" {...register('email')} />
            {errors.email && <p className="text-sm text-destructive">{errors.email.message}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor="initialPassword">Senha inicial</Label>
            {/*
              `type="text"`, não `password`: este campo define a senha de OUTRA
              pessoa (o admin lê/copia o valor para repassar), não autentica quem
              está preenchendo. Um campo mascarado logo após um campo de e-mail é
              o padrão que o gerenciador de senhas do navegador reconhece como
              login, e ele preenchia aqui o e-mail e a senha salvos do PRÓPRIO
              admin logado — visto em teste manual. `autoComplete="new-password"`
              reforça ao navegador que não é para sugerir uma senha salva.
            */}
            <Input
              id="initialPassword"
              type="text"
              autoComplete="new-password"
              {...register('initialPassword')}
            />
            {errors.initialPassword && <p className="text-sm text-destructive">{errors.initialPassword.message}</p>}
          </div>
          <div className="space-y-2">
            <Label>Papel</Label>
            <Controller
              control={control}
              name="role"
              render={({ field }) => (
                <Select value={field.value} onValueChange={field.onChange}>
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder="Selecione um papel" />
                  </SelectTrigger>
                  <SelectContent>
                    {ASSIGNABLE_ROLES.map((role) => (
                      <SelectItem key={role.value} value={role.value}>
                        {role.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
            />
            {errors.role && <p className="text-sm text-destructive">{errors.role.message}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor="city">Cidade</Label>
            <Input id="city" placeholder="Usada nas regras de distribuição por cidade" {...register('city')} />
          </div>
          <DialogFooter>
            <Button type="submit" disabled={isSubmitting}>
              {isSubmitting ? 'Criando...' : 'Criar usuário'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
