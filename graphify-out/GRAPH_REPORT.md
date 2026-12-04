# Graph Report - mundo-viagens  (2026-12-04)

## Corpus Check
- 112 files · ~20,896 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: (none) 9, .example 1, .properties 1)

## Summary
- 960 nodes · 2186 edges · 43 communities (23 shown, 20 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 136 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `21859be7`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- App.tsx
- User
- FlightService
- com.fasterxml.jackson.databind.ObjectMapper
- usuarios/security/SecurityConfig.java
- uuid
- hoteis/web/ApiExceptionHandler.java
- ServiceClientTest.java
- ReservasApiTest
- Reserva
- HoteisApiTest
- backend.mjs
- Hotel
- UsuariosApiTest
- org.springframework.boot.autoconfigure.SpringBootApplication
- compilerOptions
- .create
- ReservaResponse
- HotelService
- Cancelamento
- VoosApiTest
- package.json
- HotelController
- ReservaService
- scripts
- HotelResponse
- InternalHotelController
- HotelDetails
- UsuarioLock
- devDependencies
- Mundo Viagens
- .list
- dependencies
- microsservicos.e2e.test.ts
- vite.config.ts
- br.com.mundoviagens:hoteis-service
- br.com.mundoviagens:mundo-viagens-microsservicos
- br.com.mundoviagens:reservas-service
- br.com.mundoviagens:usuarios-service
- br.com.mundoviagens:voos-service

## God Nodes (most connected - your core abstractions)
1. `Reserva` - 39 edges
2. `ReservasApiTest` - 36 edges
3. `HoteisApiTest` - 27 edges
4. `User` - 26 edges
5. `ReservaService` - 25 edges
6. `HotelService` - 24 edges
7. `Hotel` - 22 edges
8. `FlightService` - 21 edges
9. `errorMessage()` - 21 edges
10. `UsuariosApiTest` - 20 edges

## Surprising Connections (you probably didn't know these)
- `HoteisApiTest` --references--> `UsuariosClient`  [EXTRACTED]
  backend/hoteis-service/src/test/java/br/com/mundoviagens/hoteis/HoteisApiTest.java → backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/client/UsuariosClient.java
- `HotelRepository` --references--> `Hotel`  [EXTRACTED]
  backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/repository/HotelRepository.java → backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/domain/Hotel.java
- `OcupacaoRepository` --references--> `Ocupacao`  [EXTRACTED]
  backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/repository/OcupacaoRepository.java → backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/domain/Ocupacao.java
- `HoteisApiTest` --references--> `HotelRepository`  [EXTRACTED]
  backend/hoteis-service/src/test/java/br/com/mundoviagens/hoteis/HoteisApiTest.java → backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/repository/HotelRepository.java
- `HoteisApiTest` --references--> `OcupacaoRepository`  [EXTRACTED]
  backend/hoteis-service/src/test/java/br/com/mundoviagens/hoteis/HoteisApiTest.java → backend/hoteis-service/src/main/java/br/com/mundoviagens/hoteis/repository/OcupacaoRepository.java

## Import Cycles
- None detected.

## Communities (43 total, 20 thin omitted)

### Community 0 - "App.tsx"
Cohesion: 0.08
Nodes (57): date-fns, lucide-react, react, react-router-dom, @supabase/supabase-js, App(), ProtectedRoute(), SupabaseTodosLoader() (+49 more)

### Community 1 - "User"
Cohesion: 0.05
Nodes (18): Role, ATENDENTE, CLIENTE, DONA, GERENTE, User, UserRepository, AuthService (+10 more)

### Community 3 - "FlightService"
Cohesion: 0.05
Nodes (11): CancelamentoRepository, AssentoReservado, FlightRoute, AssentoRepository, FlightRouteRepository, Flight, FlightService, Route (+3 more)

### Community 4 - "com.fasterxml.jackson.databind.ObjectMapper"
Cohesion: 0.07
Nodes (8): ServiceClient, Usuario, UsuariosClient, CurrentUserFilter, ServiceClient, UsuariosClient, CurrentUserFilter, InternalToken

### Community 5 - "usuarios/security/SecurityConfig.java"
Cohesion: 0.07
Nodes (4): SecurityConfig, SecurityConfig, SecurityConfig, SecurityConfig

### Community 6 - "uuid"
Cohesion: 0.10
Nodes (6): HoteisClient, Hotel, Usuario, Voo, VoosClient, Dtos

### Community 7 - "hoteis/web/ApiExceptionHandler.java"
Cohesion: 0.12
Nodes (4): ApiExceptionHandler, ApiExceptionHandler, ApiExceptionHandler, ApiExceptionHandler

### Community 8 - "ServiceClientTest.java"
Cohesion: 0.09
Nodes (4): InternalToken, ServiceClientTest, InternalToken, InternalToken

### Community 9 - "ReservasApiTest"
Cohesion: 0.21
Nodes (3): ReservaRequest, Account, ReservasApiTest

### Community 10 - "Reserva"
Cohesion: 0.07
Nodes (8): PaymentMethod, boleto, cartao, Reserva, ReservaStatus, cancelada, confirmada, pendente_pagamento

### Community 12 - "backend.mjs"
Cohesion: 0.09
Nodes (13): backendDir, baseEnv, children, prefixed(), rootDir, SERVICES, start(), stopAll() (+5 more)

### Community 15 - "org.springframework.boot.autoconfigure.SpringBootApplication"
Cohesion: 0.19
Nodes (4): HoteisApplication, ReservasApplication, UsuariosApplication, VoosApplication

### Community 16 - "compilerOptions"
Cohesion: 0.11
Nodes (17): compilerOptions, allowImportingTsExtensions, allowJs, experimentalDecorators, isolatedModules, jsx, lib, module (+9 more)

### Community 19 - "HotelService"
Cohesion: 0.20
Nodes (3): HotelRepository, OcupacaoRepository, HotelService

### Community 22 - "package.json"
Cohesion: 0.12
Nodes (15): engines, node, name, private, type, version, clsx, react-dom (+7 more)

### Community 24 - "ReservaService"
Cohesion: 0.20
Nodes (3): ReservaRepository, UsuarioLockRepository, ReservaService

### Community 25 - "scripts"
Cohesion: 0.15
Nodes (13): scripts, api:build, api:dev, api:e2e, api:test, build, clean, dev (+5 more)

### Community 26 - "HotelResponse"
Cohesion: 0.31
Nodes (3): Dtos, HotelResponse, OcupacaoRequest

### Community 31 - "devDependencies"
Cohesion: 0.20
Nodes (10): devDependencies, tailwindcss, @tailwindcss/vite, tsx, @types/node, @types/react, @types/react-dom, typescript (+2 more)

### Community 32 - "Mundo Viagens"
Cohesion: 0.20
Nodes (9): Arquitetura, Banco e migrações, Executar com Supabase, Funcionalidades e limites, Mundo Viagens, Primeiro acesso administrativo, Problemas comuns, Publicação (+1 more)

### Community 34 - "dependencies"
Cohesion: 0.22
Nodes (9): dependencies, clsx, date-fns, lucide-react, react, react-dom, react-router-dom, @supabase/supabase-js (+1 more)

### Community 35 - "microsservicos.e2e.test.ts"
Cohesion: 0.48
Nodes (6): call(), expectStatus(), register(), seats(), Service, url

### Community 36 - "vite.config.ts"
Cohesion: 0.40
Nodes (3): @tailwindcss/vite, vite, @vitejs/plugin-react

## Knowledge Gaps
- **98 isolated node(s):** `br.com.mundoviagens:hoteis-service`, `br.com.mundoviagens:mundo-viagens-microsservicos`, `br.com.mundoviagens:reservas-service`, `cartao`, `boleto` (+93 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 313 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **20 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ReservaService` connect `ReservaService` to `ReservasApiTest.java`, `FlightService`, `uuid`, `ReservasApiTest`, `.create`, `ReservaResponse`, `Cancelamento`, `UsuarioLock`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **What connects `br.com.mundoviagens:hoteis-service`, `br.com.mundoviagens:mundo-viagens-microsservicos`, `br.com.mundoviagens:reservas-service` to the rest of the system?**
  _98 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `App.tsx` be split into smaller, more focused modules?**
  _Cohesion score 0.07915360501567398 - nodes in this community are weakly interconnected._
- **Why does `Reserva` connect `Reserva` to `ReservasApiTest.java`, `uuid`, `.create`, `ReservaResponse`, `Cancelamento`, `ReservaService`, `HotelDetails`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._
- **Should `User` be split into smaller, more focused modules?**
  _Cohesion score 0.05063291139240506 - nodes in this community are weakly interconnected._
- **Why does `ReservasApiTest` connect `ReservasApiTest` to `ReservaService`, `ReservasApiTest.java`, `FlightService`, `uuid`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._
- **Should `ReservasApiTest.java` be split into smaller, more focused modules?**
  _Cohesion score 0.08960573476702509 - nodes in this community are weakly interconnected._