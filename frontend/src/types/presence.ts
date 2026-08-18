export interface PresenceSnapshot {
  onlineUserIds: string[]
}

export interface PresenceEvent {
  userId: string
  online: boolean
}
