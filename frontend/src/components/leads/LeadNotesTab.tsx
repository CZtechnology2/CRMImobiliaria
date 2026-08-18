import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/textarea'
import { useAddLeadNote } from '@/hooks/useLeads'
import { useAuth } from '@/store/auth-store'
import type { LeadNoteRecord } from '@/types/lead'
import { formatDateTime } from '@/utils/format'

export function LeadNotesTab({ leadId, notes }: { leadId: string; notes: LeadNoteRecord[] }) {
  const [content, setContent] = useState('')
  const addNote = useAddLeadNote(leadId)
  const { hasPermission } = useAuth()

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    if (!content.trim()) return
    await addNote.mutateAsync(content)
    setContent('')
  }

  return (
    <div className="space-y-4">
      {hasPermission('LEAD_UPDATE') && (
        <form onSubmit={handleSubmit} className="space-y-2">
          <Textarea
            placeholder="Adicionar observação..."
            value={content}
            onChange={(e) => setContent(e.target.value)}
            rows={3}
          />
          <Button type="submit" size="sm" disabled={addNote.isPending || !content.trim()}>
            {addNote.isPending ? 'Salvando...' : 'Adicionar nota'}
          </Button>
        </form>
      )}

      <div className="space-y-3">
        {notes.length === 0 && <p className="text-sm text-muted-foreground">Nenhuma nota ainda.</p>}
        {notes.map((note) => (
          <div key={note.id} className="rounded-lg border p-3">
            <p className="text-sm">{note.content}</p>
            <p className="mt-1 text-xs text-muted-foreground">
              {note.author.label ?? 'Usuário'} · {formatDateTime(note.createdAt)}
            </p>
          </div>
        ))}
      </div>
    </div>
  )
}
