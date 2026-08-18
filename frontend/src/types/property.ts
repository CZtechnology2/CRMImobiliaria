import type { AttachmentRecord } from '@/types/attachment'

export type PropertyType = 'APARTMENT' | 'HOUSE' | 'LAND' | 'COMMERCIAL' | 'FARM' | 'OTHER'
export type PropertyStatus = 'AVAILABLE' | 'RESERVED' | 'SOLD' | 'RENTED'

export const PROPERTY_TYPE_LABELS: Record<PropertyType, string> = {
  APARTMENT: 'Apartamento',
  HOUSE: 'Casa',
  LAND: 'Terreno',
  COMMERCIAL: 'Comercial',
  FARM: 'Sítio/Fazenda',
  OTHER: 'Outro',
}

export const PROPERTY_STATUS_LABELS: Record<PropertyStatus, string> = {
  AVAILABLE: 'Disponível',
  RESERVED: 'Reservado',
  SOLD: 'Vendido',
  RENTED: 'Alugado',
}

export interface PropertyRecord {
  id: string
  title: string
  description: string | null
  type: PropertyType
  status: PropertyStatus
  price: number | null
  condominiumFee: number | null
  iptu: number | null
  bedrooms: number | null
  bathrooms: number | null
  parkingSpots: number | null
  areaM2: number | null
  addressStreet: string | null
  addressNumber: string | null
  addressNeighborhood: string | null
  addressCity: string | null
  addressState: string | null
  addressZipCode: string | null
  media: AttachmentRecord[]
  createdAt: string
  updatedAt: string
}

export interface PropertyPayload {
  title: string
  description?: string
  type: PropertyType
  status?: PropertyStatus
  price?: number
  condominiumFee?: number
  iptu?: number
  bedrooms?: number
  bathrooms?: number
  parkingSpots?: number
  areaM2?: number
  addressStreet?: string
  addressNumber?: string
  addressNeighborhood?: string
  addressCity?: string
  addressState?: string
  addressZipCode?: string
}
