export type MediaType = 'DOCUMENT' | 'PHOTO' | 'VIDEO'

export interface AttachmentRecord {
  id: string
  fileName: string
  contentType: string
  sizeBytes: number
  mediaType: MediaType
  position: number | null
  downloadUrl: string
  createdAt: string
}
