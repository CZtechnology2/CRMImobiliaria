import { LogOut, Moon, Sun } from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { NotificationBell } from '@/components/notifications/NotificationBell'
import { useAuth } from '@/store/auth-store'
import { useTheme } from '@/store/theme-store'

const NAV_LINKS = [
  { to: '/', label: 'Dashboard' },
  { to: '/leads', label: 'Leads', permission: 'LEAD_VIEW' },
  { to: '/pipeline', label: 'Pipeline', permission: 'LEAD_VIEW' },
  { to: '/agenda', label: 'Agenda', permission: 'APPOINTMENT_VIEW' },
  { to: '/tasks', label: 'Tarefas', permission: 'TASK_VIEW' },
  // Chat interno desativado a pedido do usuário (usuário-a-usuário, não serve
  // para contato externo) — rota e código continuam existindo, mas não há link
  // de navegação para ela. A caixa de entrada omnichannel real é `/inbox`.
  { to: '/inbox', label: 'Conversas', permission: 'WHATSAPP_VIEW' },
  { to: '/properties', label: 'Imóveis', permission: 'PROPERTY_VIEW' },
  { to: '/clients', label: 'Clientes', permission: 'CLIENT_VIEW' },
  { to: '/automations', label: 'Automações', permission: 'AUTOMATION_VIEW' },
  { to: '/users', label: 'Usuários', permission: 'USER_VIEW' },
  { to: '/audit', label: 'Auditoria', permission: 'AUDIT_VIEW' },
  { to: '/integrations', label: 'Integrações', permission: 'INTEGRATIONS_MANAGE' },
  { to: '/whatsapp/settings', label: 'WhatsApp (config)', permission: 'WHATSAPP_MANAGE' },
  { to: '/meta/settings', label: 'Instagram/Messenger', permission: 'WHATSAPP_MANAGE' },
]

export function AppHeader() {
  const { theme, toggleTheme } = useTheme()
  const { user, hasPermission, logout } = useAuth()

  const initials = user?.name
    .split(' ')
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase()

  return (
    <header className="flex items-center justify-between border-b px-6 py-4">
      <div className="flex items-center gap-6">
        <span className="text-lg font-semibold">CRM Imobiliário</span>
        <nav className="flex items-center gap-4">
          {NAV_LINKS.filter((link) => !link.permission || hasPermission(link.permission)).map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.to === '/'}
              className={({ isActive }) =>
                `text-sm ${isActive ? 'font-medium text-foreground' : 'text-muted-foreground hover:text-foreground'}`
              }
            >
              {link.label}
            </NavLink>
          ))}
        </nav>
      </div>
      <div className="flex items-center gap-2">
        {user && <NotificationBell />}
        <Button variant="ghost" size="icon" onClick={toggleTheme} aria-label="Alternar tema">
          {theme === 'dark' ? <Sun className="size-5" /> : <Moon className="size-5" />}
        </Button>
        {user && (
          <DropdownMenu>
            <DropdownMenuTrigger
              render={
                <Button variant="ghost" className="gap-2 px-2">
                  <Avatar className="size-7">
                    <AvatarFallback className="text-xs">{initials}</AvatarFallback>
                  </Avatar>
                  <span className="text-sm">{user.name}</span>
                </Button>
              }
            />
            <DropdownMenuContent align="end">
              <DropdownMenuLabel>{user.email}</DropdownMenuLabel>
              <DropdownMenuSeparator />
              <DropdownMenuItem onClick={() => logout()}>
                <LogOut className="mr-2 size-4" />
                Sair
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        )}
      </div>
    </header>
  )
}
