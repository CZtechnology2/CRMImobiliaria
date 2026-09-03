import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { PropertyDialog } from '@/components/properties/PropertyDialog'
import { PropertyMediaUploadButton } from '@/components/properties/PropertyMediaUploadButton'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useDeleteProperty, useProperties } from '@/hooks/useProperties'
import { useAuth } from '@/store/auth-store'
import {
  PROPERTY_STATUS_LABELS,
  PROPERTY_TYPE_LABELS,
  type PropertyStatus,
} from '@/types/property'
import { formatCurrency } from '@/utils/format'

const STATUS_OPTIONS = Object.keys(PROPERTY_STATUS_LABELS) as PropertyStatus[]

export function PropertiesPage() {
  const [status, setStatus] = useState<string>('all')
  const [search, setSearch] = useState('')
  const { data: properties, isPending } = useProperties({
    status: status === 'all' ? undefined : (status as PropertyStatus),
    search: search || undefined,
  })
  const deleteProperty = useDeleteProperty()
  const { hasPermission } = useAuth()

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Imóveis</h1>
          <p className="text-sm text-muted-foreground">Catálogo de imóveis da sua imobiliária.</p>
        </div>
        {hasPermission('PROPERTY_CREATE') && <PropertyDialog trigger={<Button>Novo imóvel</Button>} />}
      </div>

      <div className="flex gap-3">
        <Input placeholder="Buscar por título..." value={search} onChange={(e) => setSearch(e.target.value)} className="max-w-xs" />
        <Select value={status} onValueChange={(value) => setStatus(value ?? 'all')}>
          <SelectTrigger className="w-48"><SelectValue placeholder="Status" /></SelectTrigger>
          <SelectContent>
            <SelectItem value="all">Todos os status</SelectItem>
            {STATUS_OPTIONS.map((s) => (
              <SelectItem key={s} value={s}>{PROPERTY_STATUS_LABELS[s]}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Título</TableHead>
            <TableHead>Tipo</TableHead>
            <TableHead>Status</TableHead>
            <TableHead>Preço</TableHead>
            <TableHead>Cidade</TableHead>
            <TableHead>Mídia</TableHead>
            <TableHead className="text-right">Ações</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {isPending && (
            <TableRow>
              <TableCell colSpan={7} className="text-center text-muted-foreground">Carregando...</TableCell>
            </TableRow>
          )}
          {properties?.map((property) => (
            <TableRow key={property.id}>
              <TableCell>{property.title}</TableCell>
              <TableCell>{PROPERTY_TYPE_LABELS[property.type]}</TableCell>
              <TableCell><Badge variant="outline">{PROPERTY_STATUS_LABELS[property.status]}</Badge></TableCell>
              <TableCell>{formatCurrency(property.price)}</TableCell>
              <TableCell>{property.addressCity ?? '—'}</TableCell>
              <TableCell>{property.media.length}</TableCell>
              <TableCell className="flex justify-end gap-2">
                {hasPermission('PROPERTY_UPDATE') && <PropertyMediaUploadButton propertyId={property.id} />}
                {hasPermission('PROPERTY_UPDATE') && (
                  <PropertyDialog property={property} trigger={<Button variant="ghost" size="sm">Editar</Button>} />
                )}
                {hasPermission('PROPERTY_DELETE') && (
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      if (window.confirm(`Excluir o imóvel "${property.title}"? Isso não pode ser desfeito.`)) {
                        deleteProperty.mutate(property.id)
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
