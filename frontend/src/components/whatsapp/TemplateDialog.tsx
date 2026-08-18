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
import { Textarea } from '@/components/ui/textarea'
import { useCreateTemplate } from '@/hooks/useWhatsApp'

export function TemplateDialog() {
  const [open, setOpen] = useState(false)
  const [title, setTitle] = useState('')
  const [content, setContent] = useState('')
  const createTemplate = useCreateTemplate()

  async function handleSubmit() {
    if (!title.trim() || !content.trim()) return
    await createTemplate.mutateAsync({ title, content })
    setTitle('')
    setContent('')
    setOpen(false)
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={<Button variant="outline">Novo template</Button>} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Novo template / mensagem rápida</DialogTitle>
        </DialogHeader>
        <div className="space-y-3">
          <div className="space-y-2">
            <Label htmlFor="template-title">Título</Label>
            <Input id="template-title" value={title} onChange={(e) => setTitle(e.target.value)} />
          </div>
          <div className="space-y-2">
            <Label htmlFor="template-content">Mensagem</Label>
            <Textarea
              id="template-content"
              rows={4}
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="Olá {{nome}}, tudo bem?"
            />
            <p className="text-xs text-muted-foreground">Use {'{{nome}}'} para inserir o nome do lead automaticamente.</p>
          </div>
        </div>
        <DialogFooter>
          <Button onClick={handleSubmit} disabled={!title.trim() || !content.trim() || createTemplate.isPending}>
            {createTemplate.isPending ? 'Salvando...' : 'Salvar template'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
