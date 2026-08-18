import { Outlet, useLocation } from 'react-router-dom'
import { AppHeader } from '@/components/layout/AppHeader'
import { useChatRealtime } from '@/hooks/useChat'
import { useNotificationRealtime } from '@/hooks/useNotifications'

// O editor de automações (Fase 10) precisa da largura toda para o canvas de
// nodes — único caso até agora que não cabe no container central padrão.
const FULL_BLEED_PATH = /^\/automations\/[^/]+$/

export function MainLayout() {
  // Assinaturas em tempo real ficam aqui (montadas uma vez para todo o app
  // autenticado) em vez de em cada página, senão reconectariam a cada troca de rota.
  useNotificationRealtime()
  useChatRealtime()
  const { pathname } = useLocation()
  const isFullBleed = FULL_BLEED_PATH.test(pathname)

  return (
    <div className="min-h-screen bg-background text-foreground">
      <AppHeader />
      <main className={isFullBleed ? 'px-6 py-8' : 'mx-auto max-w-5xl px-6 py-8'}>
        <Outlet />
      </main>
    </div>
  )
}
