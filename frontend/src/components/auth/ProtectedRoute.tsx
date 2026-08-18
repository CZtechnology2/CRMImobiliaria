import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from '@/store/auth-store'

export function ProtectedRoute({ requiredPermission }: { requiredPermission?: string }) {
  const { user, isLoading, hasPermission } = useAuth()

  if (isLoading) {
    return <div className="flex min-h-screen items-center justify-center text-muted-foreground">Carregando...</div>
  }

  if (!user) {
    return <Navigate to="/login" replace />
  }

  if (requiredPermission && !hasPermission(requiredPermission)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}
