# Link Tracker — primeiro teste do portfólio

Data: 27/10/2026. Estado: recorte aprovado em 27/10/2026; implementação em andamento.

## Objetivo e escolha

Construir uma primeira entrega executável do `link-tracker`, reconstruída de forma independente, com nomes neutros e dados inteiramente fictícios. O teste deve demonstrar Java, persistência, segurança e tolerância à falha de cache, por meio de uma experiência que o usuário consiga testar no navegador.

É o candidato mais simples entre os projetos novos do guia: não depende de serviços de mensagens, credenciais de modelos, cobrança ou isolamento de tenants com RLS. A entrega é uma etapa do projeto completo, não o cumprimento de toda a ficha 6.2.

## Recorte proposto

Uma aplicação Java 21 + Spring Boot 3, Maven, PostgreSQL 16, Redis e interface Thymeleaf. Docker Compose inicia aplicação e dependências com `docker compose up --build`. Maven Wrapper permite executar as verificações sem Maven instalado. Versões exatas serão verificadas na documentação oficial durante o planejamento técnico.

Um workspace fictício, uma conta administradora local e uma lista de destinos permitidos, configurada por variável de ambiente. Cadastro de links com nome, URL HTTPS de destino, UTM source/medium/campaign e expiração opcional. Listagem permite copiar o endereço curto e consultar cliques por dia. Desativação do link incluída. Não há cadastro público de usuários.

Rotas públicas de redirecionamento usam `/{code}`, com código base62 de oito caracteres gerado por SecureRandom e unicidade garantida no banco; colisão gera nova tentativa limitada. Rotas do painel, API, autenticação e operação são reservadas e não podem ser códigos.

## Fluxo demonstrável

1. Iniciar os serviços e abrir o painel local.
2. Entrar com as credenciais de demonstração documentadas e exclusivamente locais.
3. Criar um link para `https://example.com/products`, com UTMs fictícias.
4. Abrir o link curto e verificar o redirecionamento 302 com as UTMs.
5. Consultar os cliques, aceitando o pequeno atraso do processamento.
6. Parar o Redis e repetir: o redirecionamento e a contagem continuam usando os recursos locais da aplicação e o PostgreSQL.
7. Desativar o link e verificar que ele deixa de redirecionar após a janela de cache documentada.

## Comportamentos e limites

### URLs e redirecionamento

Aceitar somente HTTPS, sem credenciais embutidas na URL. Comparar o hostname normalizado com a lista de hosts exatos permitidos; sem correspondência parcial ou wildcard. Validar os destinos na criação e novamente antes do redirecionamento. A aplicação não baixa o conteúdo do destino. Parâmetros existentes são preservados, mas os três campos UTM fornecidos substituem os homônimos; fragmentos são preservados. Os valores devem ser codificados pelo construtor de URI.

Código inexistente retorna 404; expirado ou desativado retorna 410; destino que deixou de ser permitido retorna 410. O 302 inclui `Cache-Control: no-store`. Cache não permite ignorar expiração: a validade também é checada a cada acesso. O endereço curto é montado a partir de uma URL pública configurada, não do cabeçalho Host recebido.

### Cache

Cache-aside com TTL máximo de cinco segundos e limite configurado de timeout de Redis. Em falha, ler diretamente do PostgreSQL. Alterações tentam invalidar o cache depois da transação; uma entrada antiga pode continuar por até cinco segundos, inclusive após desativação. Esta janela é uma escolha desta proposta, a ser declarada no README e coberta por testes. Não haverá alegação de desativação instantânea.

### Eventos de clique

Para esta primeira etapa, usar fila interna limitada e um consumidor que grava lotes no PostgreSQL. Redis serve apenas de cache. Não usar Redis Stream: isso evita acoplar a coleta de cliques à disponibilidade do cache.

Contar apenas GET que efetivamente produz 302; HEAD não conta. Cada evento recebe UUID e timestamp UTC. Salvar somente link, ID e instante: sem IP bruto, país, fingerprint ou referrer nesta etapa. UUID único impede duplicação em retries do mesmo lote. O worker retém e tenta novamente o lote atual em falhas transitórias, com backoff limitado; desligamento tenta drenar com prazo definido. Fila cheia ou esgotamento das tentativas descarta eventos, incrementa uma métrica e emite log estruturado, sem impedir o redirecionamento.

Esta análise é best effort: reinício abrupto, fila cheia ou indisponibilidade prolongada do banco pode perder cliques. Não prometer coleta durável nem cliques únicos por pessoa. Se o PostgreSQL estiver indisponível e não houver cache válido, responder 503. A evolução para uma fila durável será decisão posterior, sem alegação de exatamente uma vez nesta entrega.

### Autenticação e segurança

Painel e API administrativa exigem JWT de curta duração em cookie HttpOnly, SameSite=Lax, sem refresh token nesta etapa. Secure obrigatório no perfil de produção; exceção somente no perfil local HTTP. Logout apaga o cookie, mas não revoga tokens copiados: o risco fica limitado ao vencimento curto e deve ser documentado. Senha armazenada como hash BCrypt; segredo JWT vem do ambiente. Compose pode carregar valores explicitamente fictícios de demonstração; perfil de produção deve recusar esses valores.

CSRF obrigatório em operações que alteram estado, inclusive login e logout. Sem CORS entre origens, pois painel e API compartilham origem. Rate limit por endereço remoto para login e redirecionamento, com estado local limitado e expiração, sem confiar em cabeçalhos de proxy por padrão. Dados do formulário validados no servidor, mensagens de erro sem detalhes internos e páginas com escape de HTML. Healthcheck público só informa disponibilidade; métricas e detalhes de operação ficam restritos.

## Modelo de dados e migrations

- `workspaces`: UUID, nome, created_at; exatamente um workspace semeado nesta fase.
- `users`: UUID, workspace_id, email único, password_hash, role ADMIN, created_at.
- `links`: UUID, workspace_id, code único, nome, destination_url, utm_source, utm_medium, utm_campaign, active, expires_at, created_at, updated_at.
- `click_events`: event_id UUID único, link_id, occurred_at; índice em (link_id, occurred_at).
- `audit_log`: UUID, actor_id, link_id, action, occurred_at; registrar criação e desativação sem tokens ou senhas.

Migrations Flyway versionadas para tabelas, constraints e índices. Seed fictício e idempotente em rotina habilitada apenas no perfil demo, separada das migrations de produção. Datas em timestamptz e agregação diária em UTC; intervalos usam início inclusivo e fim exclusivo. Sem partições ou rollup persistido nesta fase: consultar eventos indexados. A conta autenticada determina o workspace; o cliente não escolhe livremente esse ID.

## Contratos iniciais

- `POST /api/auth/login`: email e password; cookie JWT e resposta sem token no corpo.
- `POST /api/auth/logout`: limpar cookie; exige CSRF.
- `GET /api/auth/me`: identificação da conta autenticada.
- `POST /api/links`: nome, destinationUrl, utmSource, utmMedium, utmCampaign e expiresAt opcional; retorna 201 com id, code e shortUrl.
- `GET /api/links?page=0&size=20`: paginação limitada a 100 itens, somente do workspace autenticado.
- `PATCH /api/links/{id}`: alterar somente active para false nesta fase; resposta com estado atualizado.
- `GET /api/links/{id}/stats?from=YYYY-MM-DD&to=YYYY-MM-DD`: intervalo UTC de até 90 dias, fim exclusivo; retorna total de eventos e série diária preenchida com zeros.
- `GET /{code}`: redirecionamento público.
- `/login` e `/app`: interface; carregamento de formulário disponibiliza token CSRF antes do login.
- `/actuator/health`: disponibilidade sem detalhes sensíveis.

Erros de entrada em ProblemDetail: 400; credenciais inválidas 401; CSRF ou acesso proibido 403; recursos administrativos ausentes ou de outro workspace 404; rate limit 429. Tentativa de acesso a recursos alheios não revela sua existência.

## Estrutura proposta

Um único módulo Maven, pacote por funcionalidade: `auth`, `links`, `clicks` e `config`. Templates e recursos estáticos dentro da aplicação. `db/migration` para Flyway; testes espelham as funcionalidades. Na raiz: Dockerfile em múltiplos estágios, compose.yaml, .env.example, .gitignore, LICENSE MIT, README e workflow do GitHub Actions. Sem microserviços, SPA ou bibliotecas de mapeamento nesta etapa.

## Verificação e aceitação

Testes de unidade para composição/validação de URL, geração de código, expiração e limites da fila. Integração com Testcontainers e PostgreSQL/Redis reais: criar link autenticado, redirecionar, contar, desativar e observar TTL; testar Redis indisponível, limites entre workspaces e rejeição de hosts incorretos. Segurança: cookie, CSRF, autenticação e rate limit. Um roteiro reproduzível no navegador cobre o fluxo demonstrável.

GitHub Actions executará formatação/lint, compilação, testes de unidade e integração. README em inglês com seção recolhível em português, arquitetura Mermaid, decisões e limites, comandos de execução/teste, imagem real do painel e roadmap. Badge só apontará para um repositório efetivamente criado; não inventar URL de publicação, resultados de carga ou CI aprovado.

Aceite da primeira entrega: Compose sobe do zero, teste real com Redis parado continua em 302, cliques aparecem no painel, controles de segurança são verificados e os testes passam. Não afirmar nada não executado. Publicação no GitHub e alterações no perfil/LinkedIn não fazem parte desta primeira execução local.

## Etapas de implementação propostas

1. Base executável, Compose, migrations e seed demo.
2. Autenticação e controles de segurança, com testes.
3. Criação/listagem de links, composição de UTM e redirecionamento, com testes.
4. Cache com fallback e prova de indisponibilidade do Redis.
5. Worker de cliques, estatísticas e painel navegável, com testes.
6. CI, README, imagem do painel e ensaio completo de instalação limpa.

Commits pequenos e em inglês durante a implementação, sem incluir referências internas ou documentos privados.

## Evoluções do guia preservadas para depois

CRUD de workspaces e papéis OPERATOR, campanhas/canais/destinos como entidades próprias, Strategy por tipos de destino, importação/exportação CSV, domínio curto por workspace, estatísticas por origem/país, top links, partições, rollups e ensaio k6. O desenho atual evita prometer essas funcionalidades na primeira demonstração.

## Decisões do assistente para revisão

Primeira entrega com um workspace e ADMIN, Thymeleaf, fila interna best effort, cache de cinco segundos e sem extensões de arquitetura. Recorte aprovado pelo usuário em 27/10/2026, com requisito adicional de preservar o escopo completo, documentação abrangente, capturas reutilizáveis e revisão de exposição de propriedade intelectual.
