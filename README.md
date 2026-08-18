# CRM Imobiliário — SaaS Multi-Tenant

CRM completo para gestão de leads imobiliários, com IA embutida, automações
visuais, integração nativa com WhatsApp e arquitetura multi-tenant.

Veja o roadmap completo de implementação em [docs/ROADMAP.md](docs/ROADMAP.md).

## Stack

- **Backend:** Java 21, Spring Boot, Spring Security, JWT, Spring Data JPA, PostgreSQL, Redis, RabbitMQ, WebSocket, Flyway
- **Frontend:** React, TypeScript, Vite, TailwindCSS, Shadcn UI, React Query, React Hook Form, Zod
- **Infra:** Docker, Docker Compose, Nginx, GitHub Actions

## Estrutura do projeto

```
crm-imobiliario/
├── backend/    # API Spring Boot (Clean Architecture)
├── frontend/   # SPA React + Vite
├── docker/     # Configuração de infraestrutura (nginx de borda)
├── docs/       # Documentação e roadmap
└── scripts/    # Scripts auxiliares
```

## Rodando em desenvolvimento

Pré-requisitos: Docker e Docker Compose.

```bash
cp .env.example .env
docker compose up --build
```

Isso sobe: PostgreSQL, Redis, RabbitMQ, backend (hot reload) e frontend (hot reload).

- Frontend: http://localhost:5173
- Backend: http://localhost:8080/api/v1/health
- Swagger UI: http://localhost:8080/swagger-ui.html
- RabbitMQ management: http://localhost:15672 (guest/guest)

### Rodando sem Docker

Backend:

```bash
cd backend
./mvnw spring-boot:run
```

Requer Postgres/Redis/RabbitMQ locais (ou ajuste as variáveis de ambiente
`DB_HOST`, `REDIS_HOST`, `RABBITMQ_HOST` em `application.yml`).

Frontend:

```bash
cd frontend
npm install
npm run dev
```

## Rodando em produção

```bash
cp .env.example .env   # ajuste todas as senhas antes de subir em produção
docker compose -f docker-compose.prod.yml up --build -d
```

Sobe um único ponto de entrada em `http://localhost` (Nginx), que roteia
`/api/*` e `/ws/*` para o backend e o restante para o frontend buildado.

## Testes

```bash
# Backend
cd backend && ./mvnw verify

# Frontend
cd frontend && npm run lint && npm run build
```

## Documentação

- [Roadmap de implementação](docs/ROADMAP.md)
- Swagger/OpenAPI: `/swagger-ui.html` (com o backend rodando)
