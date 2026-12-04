# Mundo Viagens

Aplicação de reservas com React/TypeScript, **microsserviços** Java 21/Spring Boot e PostgreSQL no Supabase.

O navegador chama a API; somente os serviços acessam o banco. Cadastro e login usam JWT da própria aplicação e senhas BCrypt. **Supabase Auth não é usado** e não é necessário colocar `anon key` ou `service_role key` no frontend.

## Arquitetura

O backend é dividido em quatro projetos Spring Boot independentes em `backend/`, cada um com seu `pom.xml`, `Dockerfile`, migrações e testes, rodando em uma porta diferente:

| Serviço | Porta | Entidades (schema) | Rotas públicas | Consome |
|---|---|---|---|---|
| `usuarios-service` | 8081 | usuários (`mv_usuarios`) | `/api/auth/**`, `/api/clientes/**` | — |
| `hoteis-service` | 8082 | hotéis e ocupação de quartos (`mv_hoteis`) | `/api/hoteis/**` | usuarios |
| `voos-service` | 8083 | rotas e assentos ocupados (`mv_voos`) | `/api/voos/**` | — |
| `reservas-service` | 8084 | reservas e cancelamentos (`mv_reservas`) | `/api/reservas/**` | usuarios, voos, hoteis |

```text
navegador ──/api──▶ Vite (3000) ──┬─▶ usuarios-service :8081 ◀──────────────┐
                                  ├─▶ hoteis-service   :8082 ──role─────────┤
                                  ├─▶ voos-service     :8083                 │
                                  └─▶ reservas-service :8084 ──bloqueio/role─┘
                                          │  ├──assento──▶ voos-service
                                          │  └──quarto───▶ hoteis-service
```

- **usuarios-service** é o único que emite tokens. Os demais validam o JWT com o mesmo `JWT_SECRET` e consultam a role atual no usuarios-service a cada requisição autenticada, então uma alteração de role vale imediatamente.
- **reservas-service** orquestra a reserva: verifica se o usuário está bloqueado, ocupa o assento no voos-service, ocupa o quarto no hoteis-service e só então grava a reserva. Se um passo falhar, ele desfaz o que já foi ocupado nos outros serviços. No cancelamento, libera assento e quarto e, no terceiro cancelamento em 30 dias, bloqueia o usuário no usuarios-service.
- As chamadas entre serviços usam rotas `/internal/**`, que exigem o cabeçalho `X-Internal-Token` com o segredo `INTERNAL_TOKEN`. O proxy do frontend não encaminha essas rotas.
- Cada serviço tem seu próprio schema e suas próprias migrações Flyway; nenhum serviço lê as tabelas de outro. Reservas guardam apenas os ids de usuário, voo e hotel, além de uma cópia dos dados do voo e do hotel no momento da reserva.
- Erros de negócio de outro serviço (400, 404, 409) chegam ao navegador com a mesma mensagem. Se um serviço chamado estiver fora do ar, a resposta é `503` com a mensagem “Serviço de … indisponível”.

## Executar com Supabase

Pré-requisitos: Node.js 22.9+ e Java 21. Maven é usado se estiver instalado; caso contrário, o Maven Wrapper baixa a versão necessária. A primeira instalação precisa de acesso à internet.

```sh
npm ci
npm run setup
```

O setup cria `.env` com `JWT_SECRET` e `INTERNAL_TOKEN` aleatórios. Se o arquivo já existir, ele é preservado e apenas os segredos ausentes são acrescentados. Esse arquivo é ignorado pelo Git.

1. Crie ou abra seu projeto Supabase e vá a **Connect → Session pooler**.
2. No `.env` da raiz, preencha `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`. Copie o host e o usuário exibidos pelo painel; a senha é a senha do banco, não a da conta Supabase.
3. Use a conexão JDBC na porta **5432**, com TLS:

```dotenv
DB_URL=jdbc:postgresql://SEU_HOST.pooler.supabase.com:5432/postgres?sslmode=require
DB_USERNAME=postgres.SEU_PROJECT_REF
DB_PASSWORD="sua-senha-do-banco"
```

O pooler de sessão permite usar redes IPv4 e conexões persistentes. Não use o pooler de transações na porta 6543 nesta configuração. Cada serviço abre até `DB_POOL_SIZE_PER_SERVICE` conexões (padrão 3, ou seja, 12 no total). Se usar conexão direta, copie o host e o usuário dessa opção no painel e confirme a conectividade da sua rede. Para validar também o certificado do servidor, use `sslmode=verify-full` e configure o certificado raiz indicado pelo Supabase. Consulte a [documentação de conexões do Supabase](https://supabase.com/docs/guides/database/connecting-to-postgres).

Para iniciar **tudo ao mesmo tempo** (os quatro serviços e o frontend) em um único terminal, na raiz do projeto:

```sh
npm run dev:all
```

Ou, em dois terminais, só os serviços e só o frontend:

```sh
npm run api:dev
```

```sh
npm run dev
```

O comando compila os quatro serviços e os inicia lado a lado; cada linha do log mostra de qual serviço veio (`[usuarios]`, `[hoteis]`, `[voos]`, `[reservas]`). Se um serviço parar, os outros também são encerrados. Abra **http://localhost:3000**. O Vite encaminha cada rota `/api/...` ao serviço responsável. O comando carrega o `.env` da raiz automaticamente.

Para mudar a porta de um serviço, defina `USUARIOS_PORT`, `HOTEIS_PORT`, `VOOS_PORT` ou `RESERVAS_PORT` e ajuste o `*_SERVICE_URL` correspondente, que é usado pelo proxy do Vite e pelos outros serviços.

Alternativa com Docker (um container por serviço, nas portas 8081 a 8084):

```sh
docker compose up --build
```

O Compose conecta ao Supabase; ele não cria um PostgreSQL local. O frontend continua sendo iniciado com `npm run dev`.

## Banco e migrações

Na primeira inicialização, cada serviço cria o próprio schema e aplica suas migrações de `backend/<serviço>/src/main/resources/db/migration`. Hibernate valida o resultado; não apaga nem recria tabelas.

| Schema | Tabelas |
|---|---|
| `mv_usuarios` | `app_users` |
| `mv_hoteis` | `hoteis`, `ocupacoes` |
| `mv_voos` | `flight_routes`, `assentos_reservados` |
| `mv_reservas` | `reservas`, `cancelamentos`, `usuario_locks` |

Cada schema tem também seu `flyway_schema_history`. Os nomes podem ser alterados com `USUARIOS_DB_SCHEMA`, `HOTEIS_DB_SCHEMA`, `VOOS_DB_SCHEMA` e `RESERVAS_DB_SCHEMA`; use um schema diferente para cada serviço.

Mantenha esses schemas fora dos schemas expostos na Data API do Supabase. Não são necessárias policies para acesso direto do navegador: as permissões de clientes e funcionários são verificadas pelos serviços. Credenciais `DB_*`, `JWT_SECRET` e `INTERNAL_TOKEN` pertencem somente ao servidor; nenhuma delas deve receber o prefixo `VITE_`.

A versão monolítica anterior usava o schema `mundo_viagens`. Os dados desse schema **não são migrados automaticamente**: se você já tinha dados lá, copie usuários para `mv_usuarios.app_users`, hotéis para `mv_hoteis.hoteis` e reservas/cancelamentos para `mv_reservas` depois que os serviços criarem as tabelas, e registre em `mv_voos.assentos_reservados` e `mv_hoteis.ocupacoes` as reservas ainda não canceladas, para que a disponibilidade fique correta. Faça backup antes.

## Primeiro acesso administrativo

Cadastre sua conta pela interface. Depois, execute no SQL Editor do seu próprio projeto Supabase, substituindo o e-mail:

```sql
UPDATE mv_usuarios.app_users
SET role = 'DONA'
WHERE email = 'seu-email@exemplo.com';
```

Atualize a página ou entre novamente. Acesse **Painel Admin** para cadastrar hotéis, consultar reservas, confirmar pagamentos simulados e bloquear/desbloquear clientes. Os perfis `ATENDENTE`, `GERENTE` e `DONA` têm as permissões administrativas implementadas no projeto. Novos cadastros sempre recebem `CLIENTE`.

Os hotéis podem usar nomes como `Rio de Janeiro` ou `Rio de Janeiro (GIG)`. A comparação ignora acentos, letras maiúsculas e o sufixo do aeroporto.

## Funcionalidades e limites

- Busca por origem, destino e data; sem data, procura voos para daqui a sete dias.
- Rotas demonstrativas: São Paulo → Rio, São Paulo → Salvador, Rio → Miami e São Paulo → Lisboa.
- Reservas com passagem e hospedagem opcional de **3 diárias**, a partir da chegada; uma reserva ocupa um assento e, se houver hotel, um quarto.
- Preços e disponibilidade são calculados no servidor. Reservas pendentes também ocupam capacidade; cancelamento libera vagas. Bloqueios no banco evitam vender a última vaga simultaneamente.
- Cartão confirma a reserva automaticamente **em simulação**. Boleto fica pendente até confirmação pela agência. Não há cobrança real, boleto bancário nem integração real com companhia aérea.
- Cancelamento antes da partida: multa de 20% se faltarem menos de 48 horas. Três cancelamentos nos últimos 30 dias bloqueiam novas reservas; o cliente mantém acesso ao histórico e a agência pode desbloqueá-lo.
- O total e os dados de voo/hotel ficam registrados na reserva, mesmo que o hotel seja alterado depois.

## Verificações

```sh
npm run lint       # TypeScript em modo estrito
npm test           # Cliente HTTP e retorno após autenticação
npm run build      # Verificação de tipos e build de produção
npm run api:test   # Testes de cada microsserviço (migrações, permissões, concorrência, compensação)
npm run api:e2e    # Os 4 serviços reais conversando por HTTP, nas portas 18081-18084
npm run api:build  # Testes e JARs em backend/<serviço>/target
```

Os testes Java usam H2 em modo PostgreSQL. Nos testes de cada serviço, os outros serviços são simulados; o `api:e2e` sobe os quatro de verdade, com H2 em memória e uma conta administrativa de teste, e percorre cadastro, hotel, reserva, compensação, cancelamento e bloqueio. Nenhum deles acessa o Supabase nem exige suas credenciais, e eles não substituem a validação da conexão com seu projeto Supabase.

## Publicação

Publique `dist/` em um serviço de arquivos estáticos com fallback das rotas para `index.html`. Publique cada serviço (JAR ou container) em um ambiente com Java 21 e configure as variáveis de servidor do `.env.example`, incluindo os `*_SERVICE_URL` com os endereços internos dos outros serviços.

O frontend usa um único prefixo de API (`VITE_API_URL`). Em produção, coloque um proxy reverso ou API gateway na frente dos serviços com o mesmo roteamento do `vite.config.ts`: `/api/auth` e `/api/clientes` → usuarios, `/api/hoteis` → hoteis, `/api/voos` → voos, `/api/reservas` → reservas. Não exponha `/internal/**` publicamente. Se o gateway e o site tiverem domínios diferentes, defina `VITE_API_URL=https://sua-api.exemplo.com/api` **antes de gerar o build** e `CORS_ORIGINS=https://seu-site.exemplo.com` em todos os serviços. O proxy do Vite só existe durante desenvolvimento e preview.

## Problemas comuns

- **Não conecta ao banco:** confira host, porta 5432, usuário completo do pooler, senha do banco, projeto ativo e restrições de rede do Supabase. Se aparecer erro de limite de conexões, reduza `DB_POOL_SIZE_PER_SERVICE`.
- **Frontend não conecta à API:** verifique se `npm run api:dev` iniciou os quatro serviços, confira os `*_SERVICE_URL` e reinicie o Vite após alterar o `.env`.
- **“Serviço de … indisponível”:** um serviço chamado por outro está parado, com porta ou `*_SERVICE_URL` errados, ou com `INTERNAL_TOKEN` diferente. Todos os serviços precisam do mesmo `INTERNAL_TOKEN` e do mesmo `JWT_SECRET`.
- **Porta em uso:** outro processo já usa 8081–8084 ou 3000. Encerre-o ou mude a porta como descrito acima.
- **Resposta inválida da API:** `VITE_API_URL` ou o proxy está retornando HTML em vez de JSON.
- **Maven Wrapper não baixa:** verifique acesso a `repo.maven.apache.org` ou instale Maven; os scripts preferem o Maven instalado.
- **Painel administrativo não aparece:** confirme a alteração de `role` no banco correto e atualize a página.
- **Hotel não aparece:** confira a cidade do hotel e o destino do voo. A disponibilidade de quartos é validada ao confirmar a reserva.
