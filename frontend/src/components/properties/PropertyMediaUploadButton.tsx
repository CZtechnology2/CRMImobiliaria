import { useRef } from 'react'
import { Button } from '@/components/ui/button'
import { useUploadPropertyMedia } from '@/hooks/useProperties'

export function PropertyMediaUploadButton({ propertyId }: { propertyId: string }) {
  const inputRef = useRef<HTMLInputElement>(null)
  const uploadMedia = useUploadPropertyMedia()

  function handleChange(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return
    const mediaType = file.type.startsWith('video') ? 'VIDEO' : 'PHOTO'
    uploadMedia.mutate({ id: propertyId, file, mediaType })
    event.target.value = ''
  }

  return (
    <>
      <input ref={inputRef} type="file" accept="image/*,video/*" className="hidden" onChange={handleChange} />
      <Button variant="ghost" size="sm" disabled={uploadMedia.isPending} onClick={() => inputRef.current?.click()}>
        {uploadMedia.isPending ? 'Enviando...' : 'Fotos'}
      </Button>
    </>
  )
}
