# Ponto de retomada — Link Tracker

Data: 27/10/2026. **Trabalho interrompido a pedido do usuário para continuar pelo Codex no VS Code. Não está concluído.**

## Leia primeiro

1. `AGENTS.md` — responder ao usuário em português do Brasil; requisitos de independência, documentação e prints.
2. `docs/PROJECT_SCOPE.md` — escopo completo preservado, incluindo o que não entra na primeira versão.
3. `docs/ROADMAP.md` — matriz de primeira entrega e evoluções futuras.
4. `docs/superpowers/specs/2026-10-27-link-tracker-design.md` — recorte já aprovado.
5. `docs/superpowers/plans/2026-10-27-first-delivery.md` — plano de implementação já autorizado; não pedir nova aprovação para retomar esse recorte.

## Objetivo e autorizações

O usuário quer testar a construção do projeto de portfólio mais simples. Foi escolhido `link-tracker`, Java 21/Spring Boot. O usuário aprovou o recorte e pediu explicitamente: preservar todo o escopo para evolução; documentação bem completa; prints reais/reutilizáveis dos frontends; considerar exposição de propriedade intelectual e diferenciais comerciais. Não foi autorizada publicação.

A primeira entrega é local: um workspace ADMIN, login, criação/listagem/desativação de links com UTM, redirect seguro, Redis opcional, coleta assíncrona e estatística diária, interface, testes, Compose, docs e imagens. Não implementar toda a lista futura agora.

## Estado do repositório

- Repositório novo/independente, branch `feat/first-test`, sem remoto configurado e sem push.
- Commits anteriores: `86e2cde` escopo/plano; `d977b85` base/URLs; `e10675d` autenticação; `0e0e8c4` links; `1bee731` cache. Um commit WIP adicional salva o estado desta retomada.
- Nenhum repositório de trabalho existente foi alterado. O projeto usa código próprio e dados fictícios.
- Stack: Java 21, Spring Boot 3.5.16, Maven Wrapper 3.9.11, PostgreSQL 16, Redis 7.4, JDBC/Flyway, Spring Security/Nimbus JWT, Bucket4j/Caffeine, Thymeleaf e JS/SVG sem framework. Playwright 1.64.1 é ferramenta opcional de testes/prints.

## O que existe

- `compose.yaml`, Dockerfile multi-stage, env local fictício, healthcheck, logs JSON e métricas.
- Migrations, conta ADMIN e fixtures idempotentes: três links e sete dias de eventos ilustrativos.
- Destinos HTTPS com host exato permitido, UTMs codificadas, preservação de query/fragmento, código base62, expiração/desativação e auditoria transacional.
- JWT HttpOnly de 15 minutos, validação de issuer/audience/assinatura/expiração, escopo pelo usuário persistido, rate limiting e CSP.
- Cache-aside Redis com TTL de cinco segundos; falha lê PostgreSQL; expiração/allowlist verificadas em cada acesso. Desativação pode ficar obsoleta por até cinco segundos.
- Fila local limitada de cliques, lote de 200, retries limitados, métricas de descarte, UUID único para replay e drenagem no desligamento. **Best effort: pode perder eventos em queda abrupta/sobrecarga.**
- Séries UTC com fim exclusivo, máximo de 90 dias e preenchimento com zeros; HEAD não conta.
- Frontend responsivo de login/painel/criação/atividade/desativação.
- README EN com PT recolhível e documentos de API, arquitetura, operação, segurança, decisões, testes, escopo e roadmap. São rascunhos abrangentes; precisam da revisão final contra o comportamento corrigido.
- Workflow de CI criado, mas nunca rodou em GitHub. Não inventar badge verde ou resultado hospedado.

## Verificações reais já feitas

- Último `./mvnw -q spotless:apply verify`: **exit 0; 34 testes Java, zero falhas/erros/skips**. Foram 15 integrações, 14 casos de URL, 1 geração de código, 1 rate limit e 3 fila de cliques. A formatação, compilação e empacotamento também passaram.
- Integrações com PostgreSQL/Redis reais em Testcontainers, inclusive parada real do Redis, cache TTL, fronteiras de workspace, replay, HEAD/GET e datas UTC.
- `docker compose -p link-tracker-demo up -d --build --wait`: **exit 0**, instalação com volume novo. Três serviços saudáveis.
- **Navegador: 2 testes falhando (desktop/mobile)**. Login, carregamento do painel e estatísticas iniciais funcionam; criação recebe 403 CSRF depois de navegar pelo painel. Isso é bug real, não problema a ser contornado no teste.
- `python3 scripts/smoke.py`: login, criação, HEAD/GET e contagem persistida passaram, mas PATCH de desativação recebeu 403. O exercício de outage via script ainda não foi concluído; a prova de Redis parado já passou nas integrações Java.
- Não houve revisão independente final de código, inspeção visual final das imagens, catálogo completo de estados nem ensaio k6. O desenho inicial foi revisado; isso não substitui revisão do código.

## Bloqueio atual: ciclo de vida do CSRF com autenticação stateless

Arquivos relevantes: `config/SecurityConfig.java`, `auth/AuthController.java`, `static/assets/app.js`, `ApplicationIT.java`, `tests/browser/workspace.spec.js`, `scripts/smoke.py`.

Evidência obtida com um cliente HTTP real, **sem registrar valores de cookies/tokens**:

| Requisição | Status | Comportamento do cookie CSRF |
|---|---|---|
| GET /login | 200 | Define XSRF-TOKEN |
| POST /api/auth/login | 200 | Define lt_access; CSRF permanece |
| POST /api/links (primeiro acesso autenticado do cliente smoke) | 201 | Resposta apaga XSRF-TOKEN, Max-Age=0 |
| GET /api/links/{id}/stats | 200 | Não repõe o token apagado |
| PATCH /api/links/{id} | 403 | Define novo XSRF-TOKEN, incompatível com o token renderizado anterior |

No navegador, GET /app e os fetches autenticados acontecem antes da primeira criação; por isso a criação já falha.

A configuração atual usa `CookieCsrfTokenRepository`, handler XOR padrão e um `BearerTokenAuthenticationFilter` padrão do Spring instalado diretamente. A DSL `oauth2ResourceServer` foi removida porque ela automaticamente excluía requisições bearer da verificação CSRF mesmo quando o bearer vinha de cookie. Essa correção anterior é necessária: **não voltar a desativar/ignorar CSRF**.

A investigação atual aponta para a estratégia de autenticação/sessão limpando o CSRF ao detectar autenticação stateless. Ainda não foi aplicada correção para esse segundo problema. Foi inspecionado o bytecode das classes do Spring Security 6.5.11: `CsrfConfigurer.configure` acrescenta `CsrfAuthenticationStrategy` à configuração de sessão; `SessionManagementConfigurer.shouldRequireExplicitAuthenticationStrategy` controla a criação de `SessionManagementFilter`. `BearerTokenAuthenticationFilter` não possui sua própria estratégia de sessão. **Confirmar o encadeamento real dos filtros antes de alterar configurações.**

Próximo passo: criar teste de regressão que use cookie CSRF e token renderizado reais (sem `.with(csrf())` em todas as requisições), confirme o apagamento/rejeição e corrija a autenticação stateless preservando CSRF em TODAS as mutações. Avaliar explicitamente a estratégia de sessão e, se necessário, rotação de CSRF no login/logout com atualização do cliente. Não ficar apenas recarregando a página ou relaxando o teste.

Os 34 testes Java passam porque os testes atuais de mutação usam `.with(csrf())`, ocultando este bug do fluxo de navegador. Os testes reais Playwright e smoke já servem como reproduções RED.

## Ambiente local em execução

Compose project: `link-tracker-demo`.

- `http://localhost:8080`
- `admin@example.com` / `DemoLink2026!` — valores inteiramente fictícios.
- Containers: `link-tracker-demo-app-1`, `link-tracker-demo-postgres-1`, `link-tracker-demo-redis-1`.
- O stack foi deixado em execução e saudável. O painel carrega, mas mutações sofrem o bug acima. Há links sintéticos adicionais criados pelos testes smoke.
- Somente app exposto em loopback; PostgreSQL e Redis sem portas no host.
- Depois de modificar Java/recursos, reconstruir a imagem para que o navegador teste o código novo, não a imagem antiga:

```sh
docker compose -p link-tracker-demo up -d --build --wait
./mvnw verify
python3 scripts/smoke.py --redis-outage --compose-project link-tracker-demo
npm run test:e2e
npm run screenshots
```

Node/Chromium já foram instalados para os testes. Dependências Maven/imagens também estão disponíveis localmente. Os comandos devem rodar da raiz deste repositório. Para parar sem apagar o banco: `docker compose -p link-tracker-demo stop`.

## Prints e documentação pendentes

Há quatro PNGs reais em `docs/screenshots/`: login e workspace, desktop/mobile, scale factor 2. Foram capturados antes da falha de criação. Não estão aprovados visualmente e ainda faltam estados de validação, criação/atividade e confirmação de desativação. O catálogo registra exatamente o disponível. Não simular estados inexistentes para completar a galeria.

O teste Playwright captura o fluxo inteiro quando `CAPTURE_SCREENSHOTS=1` (`npm run screenshots`). Corrigir o bug, executar o fluxo até o fim, revisar as imagens e completar o catálogo com dimensões/cenários/passos. Preferir um Compose project novo para capturas limpas, sem apagar o volume que já contém dados. Acrescentar os estados vazios/falhas relevantes quando houver cenário reproduzível.

Depois, revisar docs de API/segurança/operação conforme a correção de CSRF, preencher evidências reais em TESTING, marcar apenas os itens entregues no ROADMAP e solicitar a revisão independente do código prevista no plano. Conferir confidencialidade de todo o conteúdo/histórico antes de qualquer publicação.

## Regras gerais já atualizadas

O próprio guia privado de portfólio no Drive foi atualizado e relido para confirmar: evidências visuais reutilizáveis, documentação completa, escopo integral rastreável e limite de exposição de propriedade intelectual. O mesmo arquivo/ID foi preservado. O guia/inventário privado e a análise privada de procedência **não estão neste repositório**.

A documentação pública explica a demonstração independente e os padrões genéricos. Não reproduzir regras exclusivas, prompts, heurísticas, schemas/código internos, contratos privados ou estratégias comerciais; trocar nomes não basta. MIT permite reutilização do código publicado, então publicação e escolha do material permanecem uma decisão posterior do usuário.
