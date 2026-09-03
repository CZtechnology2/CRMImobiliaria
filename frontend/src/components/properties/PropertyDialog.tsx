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
import { Textarea } from '@/components/ui/textarea'
import { useCreateProperty, useUpdateProperty } from '@/hooks/useProperties'
import { PROPERTY_TYPE_LABELS, type PropertyRecord } from '@/types/property'

const PROPERTY_TYPES = Object.keys(PROPERTY_TYPE_LABELS) as (keyof typeof PROPERTY_TYPE_LABELS)[]

const numberField = z.union([z.string(), z.number()]).optional()
  .transform((v) => (v === '' || v === undefined ? undefined : Number(v)))
  .refine((v) => v === undefined || v >= 0, 'Não pode ser negativo')

const schema = z.object({
  title: z.string().min(2, 'Informe o título'),
  type: z.enum(PROPERTY_TYPES as [string, ...string[]], { message: 'Selecione o tipo' }),
  description: z.string().optional(),
  price: numberField,
  condominiumFee: numberField,
  iptu: numberField,
  bedrooms: numberField,
  bathrooms: numberField,
  parkingSpots: numberField,
  areaM2: numberField,
  addressCity: z.string().optional(),
  addressState: z.string().max(2).optional(),
})

type FormInput = z.input<typeof schema>
type FormOutput = z.output<typeof schema>

export function PropertyDialog({ property, trigger }: { property?: PropertyRecord; trigger: React.ReactElement }) {
  const [open, setOpen] = useState(false)
  const createProperty = useCreateProperty()
  const updateProperty = useUpdateProperty()

  const defaults: FormInput = {
    title: property?.title ?? '',
    type: property?.type ?? 'APARTMENT',
    description: property?.description ?? '',
    price: property?.price ?? undefined,
    condominiumFee: property?.condominiumFee ?? undefined,
    iptu: property?.iptu ?? undefined,
    bedrooms: property?.bedrooms ?? undefined,
    bathrooms: property?.bathrooms ?? undefined,
    parkingSpots: property?.parkingSpots ?? undefined,
    areaM2: property?.areaM2 ?? undefined,
    addressCity: property?.addressCity ?? '',
    addressState: property?.addressState ?? '',
  }

  const { register, control, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<FormInput, unknown, FormOutput>({
    resolver: zodResolver(schema),
    defaultValues: defaults,
  })

  useEffect(() => {
    if (open) reset(defaults)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open])

  async function onSubmit(values: FormOutput) {
    const payload = { ...values, type: values.type as PropertyRecord['type'] }
    if (property) {
      await updateProperty.mutateAsync({ id: property.id, payload })
    } else {
      await createProperty.mutateAsync(payload)
    }
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={trigger} />
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{property ? 'Editar imóvel' : 'Novo imóvel'}</DialogTitle>
        </DialogHeader>
        <form className="space-y-4" onSubmit={handleSubmit(onSubmit)}>
          <div className="space-y-2">
            <Label htmlFor="title">Título</Label>
            <Input id="title" {...register('title')} />
            {errors.title && <p className="text-sm text-destructive">{errors.title.message}</p>}
          </div>

          <div className="space-y-2">
            <Label>Tipo</Label>
            <Controller
              control={control}
              name="type"
              render={({ field }) => (
                <Select value={field.value} onValueChange={field.onChange}>
                  <SelectTrigger className="w-full"><SelectValue /></SelectTrigger>
                  <SelectContent>
                    {PROPERTY_TYPES.map((type) => (
                      <SelectItem key={type} value={type}>{PROPERTY_TYPE_LABELS[type]}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
            />
          </div>

          <div className="space-y-2">
            <Label htmlFor="description">Descrição</Label>
            <Textarea id="description" rows={3} {...register('description')} />
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div className="space-y-2">
              <Label htmlFor="price">Preço</Label>
              <Input id="price" type="number" step="0.01" min={0} {...register('price')} />
              {errors.price && <p className="text-sm text-destructive">{errors.price.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="condominiumFee">Condomínio</Label>
              <Input id="condominiumFee" type="number" step="0.01" min={0} {...register('condominiumFee')} />
              {errors.condominiumFee && <p className="text-sm text-destructive">{errors.condominiumFee.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="iptu">IPTU</Label>
              <Input id="iptu" type="number" step="0.01" min={0} {...register('iptu')} />
              {errors.iptu && <p className="text-sm text-destructive">{errors.iptu.message}</p>}
            </div>
          </div>

          <div className="grid grid-cols-4 gap-3">
            <div className="space-y-2">
              <Label htmlFor="bedrooms">Quartos</Label>
              <Input id="bedrooms" type="number" min={0} {...register('bedrooms')} />
              {errors.bedrooms && <p className="text-sm text-destructive">{errors.bedrooms.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="bathrooms">Banheiros</Label>
              <Input id="bathrooms" type="number" min={0} {...register('bathrooms')} />
              {errors.bathrooms && <p className="text-sm text-destructive">{errors.bathrooms.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="parkingSpots">Vagas</Label>
              <Input id="parkingSpots" type="number" min={0} {...register('parkingSpots')} />
              {errors.parkingSpots && <p className="text-sm text-destructive">{errors.parkingSpots.message}</p>}
            </div>
            <div className="space-y-2">
              <Label htmlFor="areaM2">Área m²</Label>
              <Input id="areaM2" type="number" step="0.01" min={0} {...register('areaM2')} />
              {errors.areaM2 && <p className="text-sm text-destructive">{errors.areaM2.message}</p>}
            </div>
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2 space-y-2">
              <Label htmlFor="addressCity">Cidade</Label>
              <Input id="addressCity" {...register('addressCity')} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="addressState">UF</Label>
              <Input id="addressState" maxLength={2} {...register('addressState')} />
            </div>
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
