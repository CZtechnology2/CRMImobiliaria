import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useOnlineAgents } from '@/hooks/usePresence'
import { useUsers } from '@/hooks/useUsers'

function initialsOf(name: string): string {
  return name.split(' ').slice(0, 2).map((part) => part[0]).join('').toUpperCase()
}

export function OnlineAgentsPanel() {
  const { data: presence } = useOnlineAgents()
  const { data: users } = useUsers()

  const onlineIds = new Set(presence?.onlineUserIds ?? [])
  const agents = (users ?? []).filter((u) => u.role === 'AGENT' && u.status === 'ACTIVE')
  const onlineAgents = agents.filter((a) => onlineIds.has(a.id))

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          Corretores online
          <span className="size-2 rounded-full bg-emerald-500" />
        </CardTitle>
        <CardDescription>
          {onlineAgents.length} de {agents.length} conectados agora
        </CardDescription>
      </CardHeader>
      <CardContent>
        {onlineAgents.length === 0 && <p className="text-sm text-muted-foreground">Nenhum corretor conectado no momento.</p>}
        <div className="flex flex-wrap gap-3">
          {onlineAgents.map((agent) => (
            <div key={agent.id} className="flex items-center gap-2 rounded-full border bg-muted/40 py-1 pr-3 pl-1">
              <Avatar className="size-6">
                <AvatarFallback className="text-[10px]">{initialsOf(agent.name)}</AvatarFallback>
              </Avatar>
              <span className="text-xs font-medium">{agent.name}</span>
            </div>
          ))}
        </div>
      </CardContent>
    </Card>
  )
}
