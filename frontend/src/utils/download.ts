import { api } from '@/services/api'

/**
 * O download exige o header Authorization (JWT), então não pode ser um
 * <a href> simples — busca o arquivo autenticado e abre a partir de um
 * blob local.
 */
export async function downloadAttachment(url: string, fileName: string): Promise<void> {
  const response = await api.get(url, { responseType: 'blob' })
  const blobUrl = URL.createObjectURL(response.data as Blob)
  const link = document.createElement('a')
  link.href = blobUrl
  link.download = fileName
  link.click()
  URL.revokeObjectURL(blobUrl)
}
