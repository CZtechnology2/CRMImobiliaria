import {
  addEdge,
  Background,
  Controls,
  ReactFlow,
  ReactFlowProvider,
  useEdgesState,
  useNodesState,
  useReactFlow,
  type Connection,
  type Edge,
} from '@xyflow/react'
import '@xyflow/react/dist/style.css'
import { useEffect, useMemo, useState } from 'react'
import { GitBranch, PlayCircle } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { NodeConfigDialog } from '@/components/automations/NodeConfigDialog'
import { ActionNode } from '@/components/automations/nodes/ActionNode'
import { ConditionNode } from '@/components/automations/nodes/ConditionNode'
import { TriggerNode } from '@/components/automations/nodes/TriggerNode'
import type { AutomationFlowNodeType } from '@/components/automations/nodes/types'
import type { AutomationFlowDefinition, AutomationFlowNode, AutomationTriggerType } from '@/types/automation'

const NODE_TYPES = { triggerNode: TriggerNode, conditionNode: ConditionNode, actionNode: ActionNode }

const DOMAIN_TO_RF_TYPE: Record<AutomationFlowNode['type'], string> = {
  TRIGGER: 'triggerNode',
  CONDITION: 'conditionNode',
  ACTION: 'actionNode',
}
const RF_TO_DOMAIN_TYPE: Record<string, AutomationFlowNode['type']> = {
  triggerNode: 'TRIGGER',
  conditionNode: 'CONDITION',
  actionNode: 'ACTION',
}

function toRfNode(node: AutomationFlowNode, onEdit: () => void, onDelete: () => void): AutomationFlowNodeType {
  return {
    id: node.id,
    type: DOMAIN_TO_RF_TYPE[node.type],
    position: node.position,
    data: { kind: node.kind, config: node.config, onEdit, onDelete },
    deletable: node.type !== 'TRIGGER',
  }
}

interface FlowCanvasProps {
  initialDefinition: AutomationFlowDefinition
  triggerType: AutomationTriggerType
  onDefinitionChange: (definition: AutomationFlowDefinition) => void
}

function FlowCanvasInner({ initialDefinition, triggerType, onDefinitionChange }: FlowCanvasProps) {
  const [editingNodeId, setEditingNodeId] = useState<string | null>(null)

  const [nodes, setNodes, onNodesChange] = useNodesState<AutomationFlowNodeType>(
    initialDefinition.nodes.map((n) => toRfNode(n, () => setEditingNodeId(n.id), () => removeNode(n.id))),
  )
  const [edges, setEdges, onEdgesChange] = useEdgesState<Edge>(
    initialDefinition.edges.map((e) => ({ id: e.id, source: e.source, target: e.target, sourceHandle: e.sourceHandle ?? undefined })),
  )

  const { fitView } = useReactFlow()

  function removeNode(nodeId: string) {
    setNodes((current) => current.filter((n) => n.id !== nodeId))
    setEdges((current) => current.filter((e) => e.source !== nodeId && e.target !== nodeId))
  }

  // O `fitView` do <ReactFlow> só roda uma vez, no mount inicial — com um
  // único node (TRIGGER) ele centraliza e dá zoom bem apertado nele. Sem
  // refazer o fit a cada node novo, o próximo node adicionado (posicionado
  // mais abaixo no canvas "lógico") acaba fora da viewport com aquele zoom
  // apertado, e some visualmente mesmo estando no DOM (bug real visto ao
  // testar: node de condição criado mas invisível). Refitar sempre que a
  // quantidade de nodes muda resolve isso e também acomoda o zoom conforme
  // o fluxo cresce.
  useEffect(() => {
    fitView({ padding: 0.3, duration: 200 })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [nodes.length])

  useEffect(() => {
    setNodes((current) =>
      current.map((n) => (n.type === 'triggerNode' ? { ...n, data: { ...n.data, kind: triggerType } } : n)),
    )
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [triggerType])

  useEffect(() => {
    const definition: AutomationFlowDefinition = {
      nodes: nodes.map((n) => ({
        id: n.id,
        type: RF_TO_DOMAIN_TYPE[n.type ?? 'actionNode'],
        kind: n.data.kind,
        config: n.data.config,
        position: n.position,
      })),
      edges: edges.map((e) => ({ id: e.id, source: e.source, target: e.target, sourceHandle: e.sourceHandle })),
    }
    onDefinitionChange(definition)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [nodes, edges])

  function onConnect(connection: Connection) {
    setEdges((current) => addEdge({ ...connection, id: `e-${connection.source}-${connection.target}-${connection.sourceHandle ?? 'x'}-${Date.now()}` }, current))
  }

  function addNode(type: 'CONDITION' | 'ACTION') {
    const id = `${type.toLowerCase()}-${Date.now()}`
    const node = toRfNode(
      { id, type, kind: null, config: {}, position: { x: 250 + Math.random() * 80, y: 200 + nodes.length * 90 } },
      () => setEditingNodeId(id),
      () => removeNode(id),
    )
    setNodes((current) => [...current, node])
    setEditingNodeId(id)
  }

  const editingDomainNode = useMemo<AutomationFlowNode | null>(() => {
    const rfNode = nodes.find((n) => n.id === editingNodeId)
    if (!rfNode) return null
    return {
      id: rfNode.id,
      type: RF_TO_DOMAIN_TYPE[rfNode.type ?? 'actionNode'],
      kind: rfNode.data.kind,
      config: rfNode.data.config,
      position: rfNode.position,
    }
  }, [nodes, editingNodeId])

  function handleSaveNode(nodeId: string, kind: string | null, config: Record<string, unknown>) {
    setNodes((current) => current.map((n) => (n.id === nodeId ? { ...n, data: { ...n.data, kind, config } } : n)))
  }

  return (
    <div className="relative h-[70vh] min-h-[480px] w-full rounded-lg border">
      <div className="absolute top-3 left-3 z-10 flex gap-2">
        <Button size="sm" variant="outline" onClick={() => addNode('CONDITION')}>
          <GitBranch className="mr-1.5 size-4" />
          Condição
        </Button>
        <Button size="sm" variant="outline" onClick={() => addNode('ACTION')}>
          <PlayCircle className="mr-1.5 size-4" />
          Ação
        </Button>
      </div>
      <ReactFlow
        nodes={nodes}
        edges={edges}
        onNodesChange={onNodesChange}
        onEdgesChange={onEdgesChange}
        onConnect={onConnect}
        nodeTypes={NODE_TYPES}
      >
        <Background />
        <Controls />
      </ReactFlow>
      <NodeConfigDialog
        node={editingDomainNode}
        triggerType={triggerType}
        onOpenChange={(open) => !open && setEditingNodeId(null)}
        onSave={handleSaveNode}
      />
    </div>
  )
}

export function FlowCanvas(props: FlowCanvasProps) {
  return (
    <ReactFlowProvider>
      <FlowCanvasInner {...props} />
    </ReactFlowProvider>
  )
}
