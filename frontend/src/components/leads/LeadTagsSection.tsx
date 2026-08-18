import { useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useLeadTagMutations } from '@/hooks/useLeads'
import { useTags } from '@/hooks/useTags'
import { useAuth } from '@/store/auth-store'
import type { TagRecord } from '@/types/lead'

export function LeadTagsSection({ leadId, tags }: { leadId: string; tags: TagRecord[] }) {
  const { data: allTags } = useTags()
  const { add, remove } = useLeadTagMutations(leadId)
  const { hasPermission } = useAuth()
  const [selected, setSelected] = useState('')

  const canEdit = hasPermission('LEAD_UPDATE')
  const availableTags = (allTags ?? []).filter((tag) => !tags.some((t) => t.id === tag.id))

  return (
    <div className="flex flex-wrap items-center gap-2">
      {tags.map((tag) => (
        <Badge key={tag.id} style={{ backgroundColor: tag.color, color: '#fff' }} className="gap-1">
          {tag.name}
          {canEdit && (
            <button type="button" aria-label={`Remover ${tag.name}`} onClick={() => remove.mutate(tag.id)}>
              ×
            </button>
          )}
        </Badge>
      ))}
      {canEdit && availableTags.length > 0 && (
        <Select
          value={selected}
          onValueChange={(value) => {
            if (!value) return
            setSelected(value)
            add.mutate(value)
          }}
        >
          <SelectTrigger className="h-7 w-40" size="sm"><SelectValue placeholder="+ etiqueta" /></SelectTrigger>
          <SelectContent>
            {availableTags.map((tag) => (
              <SelectItem key={tag.id} value={tag.id}>{tag.name}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      )}
    </div>
  )
}
