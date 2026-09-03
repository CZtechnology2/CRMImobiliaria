import { zodResolver } from '@hookform/resolvers/zod'
import { useEffect, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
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
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useCreateClient, useUpdateClient } from '@/hooks/useClients'
import { useUsers } from '@/hooks/useUsers'
import type { ClientRecord } from '@/types/client'
import { isValidCpfCnpj } from '@/utils/document'

const schema = z.object({
  name: z.string().min(2, 'Informe o nome'),
  email: z.string().email('E-mail inválido').optional().or(z.literal('')),
  phone: z.string().optional(),
  document: z.string().optional()
    .refine((v) => !v || isValidCpfCnpj(v), 'CPF ou CNPJ inválido'),
  favoriteAgentId: z.string().optional(),
})

type FormValues = z.infer<typeof schema>

export function ClientDialog({ client, trigger }: { client?: ClientRecord; trigger: React.ReactElement }) {
  const [open, setOpen] = useState(false)
  const createClient = useCreateClient()
  const updateClient = useUpdateClient()
  const { data: users } = useUsers()
  const agents = users?.filter((u) => u.role === 'AGENT') ?? []

  const defaults = {
    name: client?.name ?? '',
    email: client?.email ?? '',
    phone: client?.phone ?? '',
    document: client?.document ?? '',
    favoriteAgentId: client?.favoriteAgentId ?? '',
  }

  const { register, control, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: defaults,
  })

  useEffect(() => {
    if (open) reset(defaults)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, client, reset])

  async function onSubmit(values: FormValues) {
    const payload = {
      name: values.name,
      email: values.email || undefined,
      phone: values.phone || undefined,
      document: values.document || undefined,
      favoriteAgentId: values.favoriteAgentId || undefined,
    }
    if (client) {
      await updateClient.mutateAsync({ id: client.id, payload })
    } else {
      await createClient.mutateAsync(payload)
    }
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={trigger} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{client ? 'Editar cliente' : 'Novo cliente'}</DialogTitle>
        </DialogHeader>
        <form className="space-y-4" onSubmit={handleSubmit(onSubmit)}>
          <div className="space-y-2">
            <Label htmlFor="name">Nome</Label>
            <Input id="name" {...register('name')} />
            {errors.name && <p className="text-sm text-destructive">{errors.name.message}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor="email">E-mail</Label>
            <Input id="email" type="email" {...register('email')} />
            {errors.email && <p className="text-sm text-destructive">{errors.email.message}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor="phone">Telefone</Label>
            <Input id="phone" {...register('phone')} />
          </div>
          <div className="space-y-2">
            <Label htmlFor="document">CPF/CNPJ</Label>
            <Input id="document" {...register('document')} />
            {errors.document && <p className="text-sm text-destructive">{errors.document.message}</p>}
          </div>
          <div className="space-y-2">
            <Label>Corretor favorito</Label>
            <Controller
              control={control}
              name="favoriteAgentId"
              render={({ field }) => (
                <Select value={field.value} onValueChange={(value) => field.onChange(value ?? '')}>
                  <SelectTrigger className="w-full"><SelectValue placeholder="Nenhum" /></SelectTrigger>
                  <SelectContent>
                    {agents.map((agent) => (
                      <SelectItem key={agent.id} value={agent.id}>{agent.name}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
            />
          </div>
          <DialogFooter>
            <Button type="submit" disabled={isSubmitting}>
              {isSubmitting ? 'Salvando...' : 'Salvar'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
