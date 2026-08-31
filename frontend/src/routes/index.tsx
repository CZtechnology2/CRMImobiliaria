import { createBrowserRouter } from 'react-router-dom'
import { ProtectedRoute } from '@/components/auth/ProtectedRoute'
import { MainLayout } from '@/layouts/MainLayout'
import { AgendaPage } from '@/pages/agenda/AgendaPage'
import { AuditPage } from '@/pages/audit/AuditPage'
import { AutomationEditorPage } from '@/pages/automations/AutomationEditorPage'
import { AutomationsListPage } from '@/pages/automations/AutomationsListPage'
import { LoginPage } from '@/pages/auth/LoginPage'
import { RegisterTenantPage } from '@/pages/auth/RegisterTenantPage'
import { ChatPage } from '@/pages/chat/ChatPage'
import { ClientsPage } from '@/pages/clients/ClientsPage'
import { InboxPage } from '@/pages/conversations/InboxPage'
import { DashboardPage } from '@/pages/DashboardPage'
import { IntegrationsPage } from '@/pages/integrations/IntegrationsPage'
import { LeadDetailPage } from '@/pages/leads/LeadDetailPage'
import { LeadsPage } from '@/pages/leads/LeadsPage'
import { MetaSettingsPage } from '@/pages/meta/MetaSettingsPage'
import { PipelinePage } from '@/pages/pipeline/PipelinePage'
import { PropertiesPage } from '@/pages/properties/PropertiesPage'
import { TasksPage } from '@/pages/tasks/TasksPage'
import { UsersPage } from '@/pages/users/UsersPage'
import { WhatsAppSettingsPage } from '@/pages/whatsapp/WhatsAppSettingsPage'

export const router = createBrowserRouter([
  { path: '/login', element: <LoginPage /> },
  { path: '/register', element: <RegisterTenantPage /> },
  {
    element: <ProtectedRoute />,
    children: [
      {
        path: '/',
        element: <MainLayout />,
        children: [
          { index: true, element: <DashboardPage /> },
          {
            element: <ProtectedRoute requiredPermission="USER_VIEW" />,
            children: [{ path: 'users', element: <UsersPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="AUDIT_VIEW" />,
            children: [{ path: 'audit', element: <AuditPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="LEAD_VIEW" />,
            children: [
              { path: 'leads', element: <LeadsPage /> },
              { path: 'leads/:id', element: <LeadDetailPage /> },
              { path: 'pipeline', element: <PipelinePage /> },
            ],
          },
          {
            element: <ProtectedRoute requiredPermission="APPOINTMENT_VIEW" />,
            children: [{ path: 'agenda', element: <AgendaPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="TASK_VIEW" />,
            children: [{ path: 'tasks', element: <TasksPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="CHAT_VIEW" />,
            children: [{ path: 'chat', element: <ChatPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="WHATSAPP_VIEW" />,
            children: [{ path: 'inbox', element: <InboxPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="WHATSAPP_MANAGE" />,
            children: [
              { path: 'whatsapp/settings', element: <WhatsAppSettingsPage /> },
              { path: 'meta/settings', element: <MetaSettingsPage /> },
            ],
          },
          {
            element: <ProtectedRoute requiredPermission="PROPERTY_VIEW" />,
            children: [{ path: 'properties', element: <PropertiesPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="CLIENT_VIEW" />,
            children: [{ path: 'clients', element: <ClientsPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="INTEGRATIONS_MANAGE" />,
            children: [{ path: 'integrations', element: <IntegrationsPage /> }],
          },
          {
            element: <ProtectedRoute requiredPermission="AUTOMATION_VIEW" />,
            children: [
              { path: 'automations', element: <AutomationsListPage /> },
              { path: 'automations/:id', element: <AutomationEditorPage /> },
            ],
          },
        ],
      },
    ],
  },
])
