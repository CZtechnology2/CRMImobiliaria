import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { useAuth } from '@/store/auth-store'

const schema = z.object({
  tenantName: z.string().min(2, 'Informe o nome da imobiliária'),
  adminName: z.string().min(2, 'Informe seu nome'),
  adminEmail: z.string().email('Informe um e-mail válido'),
  adminPassword: z.string().min(8, 'Mínimo de 8 caracteres'),
})

type FormValues = z.infer<typeof schema>

export function RegisterTenantPage() {
  const { registerTenant } = useAuth()
  const navigate = useNavigate()
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema) })

  async function onSubmit(values: FormValues) {
    setServerError(null)
    try {
      await registerTenant(values)
      navigate('/', { replace: true })
    } catch {
      setServerError('Não foi possível concluir o cadastro. Verifique se o e-mail já está em uso.')
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-background px-4">
      <Card className="w-full max-w-sm">
        <CardHeader>
          <CardTitle>Cadastrar imobiliária</CardTitle>
          <CardDescription>Crie a conta da sua empresa no CRM</CardDescription>
        </CardHeader>
        <CardContent>
          <form className="space-y-4" onSubmit={handleSubmit(onSubmit)}>
            <div className="space-y-2">
              <Label htmlFor="tenantName">Nome da imobiliária</Label>
              <Input id="tenantName" {...register('tenantName')} />
              {errors.tenantName && <p className="text-sm text-destructive">{errors.tenantName.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="adminName">Seu nome</Label>
              <Input id="adminName" {...register('adminName')} />
              {errors.adminName && <p className="text-sm text-destructive">{errors.adminName.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="adminEmail">E-mail</Label>
              <Input id="adminEmail" type="email" autoComplete="email" {...register('adminEmail')} />
              {errors.adminEmail && <p className="text-sm text-destructive">{errors.adminEmail.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="adminPassword">Senha</Label>
              <Input id="adminPassword" type="password" autoComplete="new-password" {...register('adminPassword')} />
              {errors.adminPassword && <p className="text-sm text-destructive">{errors.adminPassword.message}</p>}
            </div>
            {serverError && <p className="text-sm text-destructive">{serverError}</p>}
            <Button type="submit" className="w-full" disabled={isSubmitting}>
              {isSubmitting ? 'Criando conta...' : 'Criar conta'}
            </Button>
          </form>
          <p className="mt-4 text-center text-sm text-muted-foreground">
            Já tem conta?{' '}
            <Link to="/login" className="font-medium text-foreground underline underline-offset-4">
              Entrar
            </Link>
          </p>
        </CardContent>
      </Card>
    </div>
  )
}
