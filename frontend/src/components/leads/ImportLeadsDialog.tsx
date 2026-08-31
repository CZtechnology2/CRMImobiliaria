import { Upload } from 'lucide-react'
import { useState, type ChangeEvent } from 'react'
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
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useImportLeads, usePreviewImport } from '@/hooks/useIngestion'
import { LEAD_SOURCE_LABELS, type LeadSource } from '@/types/lead'
import type { ImportResult } from '@/types/ingestion'

const FIELD_OPTIONS: { key: string; label: string; required?: boolean }[] = [
  { key: 'name', label: 'Nome', required: true },
  { key: 'email', label: 'E-mail' },
  { key: 'phone', label: 'Telefone' },
  { key: 'interest', label: 'Interesse' },
  { key: 'city', label: 'Cidade' },
  { key: 'state', label: 'Estado' },
]

export function ImportLeadsDialog() {
  const [open, setOpen] = useState(false)
  const [file, setFile] = useState<File | null>(null)
  const [mapping, setMapping] = useState<Record<string, string>>({})
  const [defaultSource, setDefaultSource] = useState<LeadSource>('IMPORT')
  const [result, setResult] = useState<ImportResult | null>(null)

  const preview = usePreviewImport()
  const importLeads = useImportLeads()

  async function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const selected = event.target.files?.[0] ?? null
    setFile(selected)
    setResult(null)
    setMapping({})
    if (!selected) return

    const data = await preview.mutateAsync(selected)
    const autoMap: Record<string, string> = {}
    for (const field of FIELD_OPTIONS) {
      const match = data.columns.find((column) => column.toLowerCase().includes(field.key))
      if (match) autoMap[field.key] = match
    }
    setMapping(autoMap)
  }

  async function handleImport() {
    if (!file) return
    const response = await importLeads.mutateAsync({ file, mapping: { mapping, defaultSource } })
    setResult(response)
  }

  function handleOpenChange(next: boolean) {
    setOpen(next)
    if (!next) {
      setFile(null)
      setMapping({})
      setResult(null)
    }
  }

  const columns = preview.data?.columns ?? []

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogTrigger render={<Button variant="outline"><Upload className="mr-1.5 size-4" />Importar CSV/Excel</Button>} />
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>Importar leads</DialogTitle>
          <DialogDescription>Envie um arquivo CSV ou Excel e mapeie as colunas para os campos do lead.</DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="import-file">Arquivo</Label>
            <input
              id="import-file"
              type="file"
              accept=".csv,.xlsx,.xls"
              onChange={handleFileChange}
              className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-secondary file:px-3 file:py-1.5 file:text-sm"
            />
          </div>

          {preview.isPending && <p className="text-sm text-muted-foreground">Lendo colunas...</p>}

          {columns.length > 0 && !result && (
            <>
              <div className="space-y-3">
                <p className="text-sm font-medium">Mapeamento de colunas</p>
                {FIELD_OPTIONS.map((field) => (
                  <div key={field.key} className="grid grid-cols-2 items-center gap-2">
                    <Label className="text-sm">
                      {field.label}
                      {field.required && ' *'}
                    </Label>
                    <Select
                      value={mapping[field.key] ?? ''}
                      onValueChange={(value) => setMapping((current) => ({ ...current, [field.key]: value ?? '' }))}
                    >
                      <SelectTrigger className="w-full"><SelectValue placeholder="Não mapear" /></SelectTrigger>
                      <SelectContent>
                        {columns.map((column) => (
                          <SelectItem key={column} value={column}>{column}</SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                ))}
              </div>

              <div className="space-y-2">
                <Label>Origem padrão</Label>
                <Select value={defaultSource} onValueChange={(value) => setDefaultSource((value as LeadSource) ?? 'IMPORT')}>
                  <SelectTrigger className="w-full"><SelectValue /></SelectTrigger>
                  <SelectContent>
                    {(Object.keys(LEAD_SOURCE_LABELS) as LeadSource[]).map((source) => (
                      <SelectItem key={source} value={source}>{LEAD_SOURCE_LABELS[source]}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              {preview.data && preview.data.sampleRows.length > 0 && (
                <div className="overflow-x-auto rounded-md border">
                  <table className="w-full text-xs">
                    <thead>
                      <tr>
                        {columns.map((column) => (
                          <th key={column} className="border-b px-2 py-1 text-left font-medium">{column}</th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {preview.data.sampleRows.map((row, rowIndex) => (
                        <tr key={rowIndex}>
                          {row.map((cell, cellIndex) => (
                            <td key={cellIndex} className="px-2 py-1 text-muted-foreground">{cell}</td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}

          {result && (
            <div className="rounded-md border bg-muted/40 p-3 text-sm">
              <p>
                {result.totalRows} linhas lidas · {result.queuedCount} leads na fila de processamento
                {result.duplicateCount > 0 && ` · ${result.duplicateCount} já importados antes (ignorados)`}
                {result.errorCount > 0 && ` · ${result.errorCount} com erro`}.
              </p>
            </div>
          )}
        </div>

        <DialogFooter>
          {!result ? (
            <Button onClick={handleImport} disabled={!file || !mapping.name || importLeads.isPending}>
              {importLeads.isPending ? 'Importando...' : 'Importar'}
            </Button>
          ) : (
            <Button onClick={() => handleOpenChange(false)}>Fechar</Button>
          )}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
