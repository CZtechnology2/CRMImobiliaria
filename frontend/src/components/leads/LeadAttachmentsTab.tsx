import { Paperclip } from 'lucide-react'
import { useRef } from 'react'
import { Button } from '@/components/ui/button'
import { useUploadLeadAttachment } from '@/hooks/useLeads'
import { useAuth } from '@/store/auth-store'
import type { AttachmentRecord } from '@/types/attachment'
import { downloadAttachment } from '@/utils/download'
import { formatDateTime } from '@/utils/format'

export function LeadAttachmentsTab({ leadId, attachments }: { leadId: string; attachments: AttachmentRecord[] }) {
  const inputRef = useRef<HTMLInputElement>(null)
  const uploadAttachment = useUploadLeadAttachment(leadId)
  const { hasPermission } = useAuth()

  function handleChange(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return
    uploadAttachment.mutate(file)
    event.target.value = ''
  }

  return (
    <div className="space-y-4">
      {hasPermission('LEAD_UPDATE') && (
        <>
          <input ref={inputRef} type="file" className="hidden" onChange={handleChange} />
          <Button variant="outline" size="sm" disabled={uploadAttachment.isPending} onClick={() => inputRef.current?.click()}>
            {uploadAttachment.isPending ? 'Enviando...' : 'Anexar documento'}
          </Button>
        </>
      )}

      <div className="space-y-2">
        {attachments.length === 0 && <p className="text-sm text-muted-foreground">Nenhum anexo ainda.</p>}
        {attachments.map((attachment) => (
          <button
            key={attachment.id}
            type="button"
            onClick={() => downloadAttachment(attachment.downloadUrl, attachment.fileName)}
            className="flex w-full items-center gap-2 rounded-lg border p-3 text-left text-sm hover:bg-accent/50"
          >
            <Paperclip className="size-4 text-muted-foreground" />
            <span className="flex-1">{attachment.fileName}</span>
            <span className="text-xs text-muted-foreground">{formatDateTime(attachment.createdAt)}</span>
          </button>
        ))}
      </div>
    </div>
  )
}
