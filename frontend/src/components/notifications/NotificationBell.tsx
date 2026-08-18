import { Bell } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { useMarkAllNotificationsRead, useMarkNotificationRead, useNotifications, useUnreadNotificationCount } from '@/hooks/useNotifications'
import { formatDateTime } from '@/utils/format'

export function NotificationBell() {
  const { data: notifications } = useNotifications()
  const { data: unreadCount } = useUnreadNotificationCount()
  const markRead = useMarkNotificationRead()
  const markAllRead = useMarkAllNotificationsRead()

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        render={
          <Button variant="ghost" size="icon" className="relative" aria-label="Notificações">
            <Bell className="size-5" />
            {!!unreadCount && unreadCount > 0 && (
              <Badge variant="destructive" className="absolute -right-1 -top-1 h-4 min-w-4 justify-center rounded-full px-1 text-[10px]">
                {unreadCount}
              </Badge>
            )}
          </Button>
        }
      />
      <DropdownMenuContent align="end" className="w-80">
        <div className="flex items-center justify-between px-2">
          <DropdownMenuLabel className="px-0">Notificações</DropdownMenuLabel>
          {!!unreadCount && unreadCount > 0 && (
            <Button variant="ghost" size="sm" onClick={() => markAllRead.mutate()}>
              Marcar todas como lidas
            </Button>
          )}
        </div>
        <DropdownMenuSeparator />
        {notifications?.length === 0 && (
          <p className="px-2 py-3 text-center text-sm text-muted-foreground">Nenhuma notificação ainda.</p>
        )}
        <div className="max-h-96 overflow-y-auto">
          {notifications?.map((notification) => (
            <DropdownMenuItem
              key={notification.id}
              className={`flex-col items-start gap-0.5 whitespace-normal ${notification.read ? 'opacity-60' : ''}`}
              onClick={() => !notification.read && markRead.mutate(notification.id)}
            >
              <p className="text-sm font-medium">{notification.title}</p>
              <p className="text-xs text-muted-foreground">{notification.message}</p>
              <p className="text-[10px] text-muted-foreground">{formatDateTime(notification.createdAt)}</p>
            </DropdownMenuItem>
          ))}
        </div>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
