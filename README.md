# Resumos de Aula — Case Fullstack SeniorLabs

Aplicação fullstack para organizar **disciplinas → aulas → resumos**, com upload de arquivos (PDF, DOCX, TXT),
extração de texto no backend e um **assistente de IA** (Senior Content Generator) que gera resumos a partir do
texto enviado ou de um tema.

| Camada   | Stack |
|----------|-------|
| Frontend | Angular 22 (standalone components, signals, zoneless), Vitest |
| Backend  | Java 21, Spring Boot 3.5, Spring Data JPA, Flyway, Apache Tika, springdoc-openapi |
| Banco    | PostgreSQL 16 (busca full-text nativa com `tsvector` + índice GIN) |
| Infra    | Docker Compose (postgres + backend + nginx servindo o front e fazendo proxy da API) |

---

## Como executar

### Opção 1 — Docker Compose (recomendado)

```bash
cp .env.example .env          # preencha as credenciais do Content Generator
docker compose up --build
```

- Aplicação: http://localhost:4200
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health check: http://localhost:8080/actuator/health

> Sem as credenciais no `.env` tudo funciona, exceto a geração por IA, que responde com uma mensagem
> clara de "Content Generator não configurado".

> Se a porta 5432 já estiver em uso (por exemplo, por um PostgreSQL instalado na máquina), defina
> `POSTGRES_PORT=5433` no `.env`. O backend não é afetado: dentro do Docker ele fala com o banco pela rede interna.

### Opção 2 — Rodando localmente (modo desenvolvimento)

Pré-requisitos: Java 21, Maven 3.9+, Node 22 ou 24 (LTS; o Angular 22 não suporta versões ímpares como a 25)
e um PostgreSQL 16 (pode ser só o do compose).

```bash
# 1) banco
docker compose up -d postgres

# 2) backend (porta 8080) — as variáveis do .env precisam estar no ambiente
cd backend
export $(grep -v '^#' ../.env | xargs)
mvn spring-boot:run

# 3) frontend (porta 4200, com proxy de /api para o backend)
cd frontend
npm install
npm start
```

### Testes

```bash
cd backend && mvn verify                  # unitários + integração (sobe o PostgreSQL via Testcontainers)
cd frontend && npx ng test --watch=false  # Vitest
```

Os testes de integração do backend precisam de Docker (Testcontainers). Sem Docker, aponte para um PostgreSQL
existente com `TEST_DB_URL=jdbc:postgresql://localhost:5432/resumos_test` (e `TEST_DB_USER` / `TEST_DB_PASSWORD`).
O workflow `.github/workflows/ci.yml` roda tudo isso a cada push.

---

## Arquitetura

**Monólito em camadas, organizado por funcionalidade (package-by-feature).** O domínio é pequeno e coeso
(um resumo não existe sem aula, que não existe sem disciplina). Microsserviços trariam rede entre os serviços,
consistência distribuída e mais infraestrutura, sem nenhum ganho real aqui. Dentro do monólito, cada
funcionalidade tem seu próprio Controller → Service → Repository, com DTOs separados das entidades.

```
backend/src/main/java/com/seniorlabs/resumos/
├── disciplina/   CRUD de disciplinas
├── aula/         CRUD de aulas (N por disciplina)
├── resumo/       resumo da aula (1 por aula), tags e busca full-text
├── extracao/     extração de texto de PDF/DOCX/TXT (Apache Tika)
├── ia/           integração com o Content Generator
│   ├── ContentGeneratorClient        ← interface (porta): o resto do sistema só conhece isso
│   ├── SeniorContentGeneratorClient  ← implementação HTTP (RestClient + timeouts)
│   ├── SeniorTokenProvider           ← loginWithKey + cache do token + renovação após 401
│   ├── PromptFactory / RespostaResumoParser / TextChunker
│   └── IaService                     ← orquestra (inclusive map-reduce de textos longos)
└── shared/       tratamento global de erros (RFC 7807), CORS, OpenAPI
```

A única parte isolada atrás de uma interface é a **integração com a IA**: é o ponto externo, lento e sujeito a
falhas do sistema. Isolar só ela permite testar tudo sem chamar a API real e trocar de provedor sem mexer nas
regras. Se um dia a geração de resumos precisar escalar sozinha, o pacote `ia/` já está pronto para virar um
serviço próprio.

```
frontend/src/app/
├── core/       clientes da API, modelos, interceptor de erros, notificações
├── shared/     componentes reutilizáveis (campo de tags, toasts)
└── features/   disciplinas · disciplina-detalhe (aulas) · resumo-editor · busca   (lazy loading por rota)
```

### Decisões principais

| Tema | Decisão | Por quê |
|------|---------|---------|
| Fluxo da IA | Endpoints de IA **sem estado**: só geram o texto. O salvamento usa o mesmo `PUT /api/aulas/{id}/resumo` dos resumos manuais. | O usuário revisa/edita antes de salvar e não há lógica de persistência duplicada. O campo `origem` (`MANUAL`, `IA_TEXTO`, `IA_TEMA`) registra como o resumo foi feito. |
| "Uma aula tem um resumo" | `UNIQUE (aula_id)` no banco + `PUT` idempotente (cria com 201, substitui com 200). | A regra fica garantida no banco, mesmo com requisições concorrentes. |
| Busca | PostgreSQL full-text: coluna gerada `tsvector` (título com peso A, conteúdo com peso B), índice GIN, `websearch_to_tsquery` e `ts_rank` para relevância. Configuração `portuguese` + `unaccent`. | Atende "texto completo + relevância" sem precisar de Elasticsearch. "funcao" encontra "função", e a busca aceita `"frase exata"` e `-exclusão`. |
| Filtros e ordenação | SQL dinâmico com `NamedParameterJdbcTemplate`; o `ORDER BY` só aceita valores de enums. | Filtros opcionais ficam simples, sem risco de SQL injection. Tags usam lógica E ("contém todas"). |
| Tags | Tabela `resumo_tag`, normalizadas (minúsculas, sem `#`, sem duplicadas) e ordenadas em pt-BR. | "Funções", "#funções" e " funções " viram a mesma tag, o que deixa o filtro previsível. |
| Extração | Apache Tika detecta o tipo **pelo conteúdo** (não confia na extensão) e lê PDF e DOCX. TXT é decodificado como UTF-8 estrito, com fallback para Windows-1252. | Uma única biblioteca para os três formatos. A decodificação determinística evita acentos quebrados em textos curtos. |
| Textos longos (até ~100 páginas) | Textos de até ~90 mil caracteres (~30 páginas) vão em **uma única chamada**. Acima disso, **map-reduce**: blocos de ~90 mil caracteres (cortando entre parágrafos/frases) viram, **em paralelo**, anotações por assunto, com o contexto da aula e o final do bloco anterior. As anotações são numeradas (`[Parte 2 de 4]`) e consolidadas em um resumo com seções na ordem do material; se não couberem em uma chamada, grupos consecutivos são condensados antes, sem cortar o material. Os tamanhos são configuráveis por variável de ambiente. | Medido com a API real: tema em ~8 s, texto de ~30 páginas em ~16 s e de ~100 páginas em ~38 s. Os limites de tamanho são dados em seções e tópicos, porque o modelo ignorou limites em palavras e estourava o teto de tokens. A numeração das partes evitou que o resumo cobrisse só o começo do material. |
| Resiliência da IA | Timeouts de conexão e de leitura, token em cache (renovado 60 s antes de expirar), nova tentativa única após 401 e **até 3 tentativas** com espera crescente em falhas transitórias (conexão derrubada, 502/503/504, 429). As tags vêm na primeira linha da resposta, para não se perderem se ela for cortada. Erros mapeados para 504 (timeout) e 502 (falha). | É o requisito de observabilidade: o front sempre recebe uma mensagem clara. Nos testes reais, o gateway derrubou uma conexão no meio de um texto longo; sem nova tentativa, todo o trabalho era perdido. |
| Segurança | API key só no backend (variáveis de ambiente). Rate limit por IP nos endpoints de IA (10/min, configurável). Prompts delimitam o conteúdo do usuário e mandam ignorar instruções dentro dele. | Nunca expor a chave, proteger a cota e mitigar prompt injection. |
| Erros | `@RestControllerAdvice` estendendo `ResponseEntityExceptionHandler` e retornando `ProblemDetail` (RFC 7807). | Formato padrão. Exceções do Spring (404, 405, corpo inválido) mantêm o status correto. |
| Frontend | Signals e componentes standalone, sem bibliotecas de UI. HTML semântico com labels, `aria-live`, foco visível, "pular para o conteúdo", contraste AA e layout responsivo. | Bundle inicial de ~82 kB e acessibilidade sob controle. Auditado com axe-core (sem violações WCAG A/AA). |

---

## API

Documentação interativa em `/swagger-ui.html` (OpenAPI em `/v3/api-docs`).

| Método | Rota | Descrição |
|--------|------|-----------|
| GET/POST | `/api/disciplinas` | Lista / cria disciplinas |
| GET/PUT/DELETE | `/api/disciplinas/{id}` | Detalha / atualiza / exclui (exclui em cascata aulas e resumos) |
| GET/POST | `/api/disciplinas/{id}/aulas` | Lista / cria aulas da disciplina |
| GET/PUT/DELETE | `/api/aulas/{id}` | Detalha / atualiza / exclui aula |
| GET/PUT/DELETE | `/api/aulas/{id}/resumo` | Obtém / cria-ou-substitui / exclui o resumo da aula |
| GET | `/api/resumos?q=&disciplinaId=&aulaId=&tags=&ordenacao=RELEVANCIA\|DATA\|TAMANHO&direcao=&pagina=&tamanho=` | Busca full-text com filtros e paginação |
| GET | `/api/tags` | Tags existentes (para o filtro) |
| POST | `/api/extracoes` (multipart, campo `arquivo`) | Extrai o texto para pré-visualização |
| POST | `/api/ia/resumos/texto` `{ texto, aulaId? }` | Gera resumo a partir de um texto |
| POST | `/api/ia/resumos/tema` `{ tema, aulaId? }` | Gera resumo a partir de um tema |

---

## Testes automatizados

**Backend** (`mvn verify`)
- `ResumosApiIntegrationTest`: ponta a ponta (HTTP → serviços → PostgreSQL real via Testcontainers). Cobre o CRUD
  com cascata, a regra de um resumo por aula, validações (400/404/409), busca (relevância, sem acento, filtros por
  disciplina/aula/tags, ordenação e paginação), upload + extração + IA + salvar, e erros da IA (504).
- `SeniorContentGeneratorClientTest`: cliente HTTP contra um servidor fake local. Cobre o formato do request,
  o Bearer token, o cache do token, a renovação após 401, timeout e credenciais ausentes.
- `IaServiceTest`, `TextChunkerTest`, `RespostaResumoParserTest`, `TextExtractionServiceTest`, `ResumoServiceTest`,
  `TagNormalizerTest`, `LimitadorJanelaFixaTest`: testes unitários.

**Frontend** (`ng test`): 33 testes cobrindo a renderização de Markdown (inclusive a remoção de scripts), o campo de tags (teclado e acessibilidade), o interceptor de erros,
os clientes da API, a tela de disciplinas (listagem, filtro por nome, erro de carregamento, validação, criação), o
destaque dos termos da busca e o editor de resumo (pré-visualização da extração, geração por tema, salvamento com a
origem correta, validação de arquivo).

---

## Uso de IA no desenvolvimento

O case permite o uso de IA. Usei o Claude Code como par de programação, sempre revisando as mudanças e rodando
os testes antes de seguir. A integração com o Content Generator foi validada contra a **API real**, e esses testes
mudaram decisões do projeto:

- o gateway ignora o parâmetro `model` (até um nome inexistente devolve o mesmo resultado), então a qualidade
  depende só do prompt e do pipeline;
- o modelo aceitou ~28 mil tokens de entrada em uma chamada, o que permitiu blocos de 90 mil caracteres
  (textos de ~30 páginas em uma única chamada);
- o modelo não respeita limites em palavras e estourava o teto de tokens, por isso os prompts limitam seções e
  tópicos;
- na consolidação, o modelo resumia só a primeira parte do material até as partes serem numeradas;
- o gateway derrubou uma conexão no meio de um texto longo, o que levou às novas tentativas automáticas.

---

## Próximos passos (fora do escopo do MVP)

- Geração assíncrona com job + polling (ou SSE): hoje um texto de ~100 páginas leva ~38 s (a meta opcional é
  20 s). A interface `ContentGeneratorClient` e o `IaService` já isolam esse ponto.
- Rate limit distribuído (Redis/Bucket4j) se houver mais de uma instância.
- OCR para PDFs escaneados (o Tika suporta via Tesseract).
- Autenticação e resumos por usuário.
