# Estado para retomada — Link Tracker

Atualizado em 27/10/2026. **Primeira entrega concluída e verificada localmente. O escopo completo continua preservado para evolução.**

## Para testar agora

- Abra `http://localhost:8080`.
- Conta fictícia: `admin@example.com` / `DemoLink2026!`.
- `docker compose up --build` inicia tudo; projeto Compose padrão `link-tracker`.
- `./mvnw verify`: 38 testes Java.
- `python3 scripts/smoke.py --redis-outage`: prova de redirecionamento e coleta com Redis parado.
- `npm ci`, `npx playwright install chromium`, `npm run test:e2e`: seis verificações reais desktop/mobile.
- Prints e reprodução: `docs/screenshots/README.md` (14 PNGs originais).

## O que foi resolvido desde o checkpoint

O ciclo de CSRF com JWT stateless foi corrigido e coberto por tokens/cookies reais. A revisão independente identificou desvio de rate limit por caminho codificado, estatísticas antigas após falha/resposta atrasada e contagem incorreta no PATCH; todos foram reproduzidos e corrigidos. Falhas ao abrir transações também entram nas tentativas limitadas da fila.

As verificações finais passaram: formatação/compilação/empacotamento, 38 testes Java, seis testes Chromium, instalação limpa com Compose, smoke com Redis desligado e galeria real. Resultados e limites estão em `docs/TESTING.md` e `docs/REVIEW.md`.

## Arquivos para revisar

- `README.md`: apresentação EN, resumo PT e execução.
- `docs/PROJECT_SCOPE.md`: escopo inteiro, sem apagar funcionalidades futuras.
- `docs/ROADMAP.md`: primeira etapa entregue e demais etapas pendentes.
- `docs/API.md`, `ARCHITECTURE.md`, `DECISIONS.md`, `OPERATIONS.md`, `SECURITY.md`: contratos, dados, decisões, operação e limites.
- `docs/IMPLEMENTATION_LOG.md`: decisões de implementação.

## Limites importantes

Um workspace demonstrativo e ADMIN; demais workspaces/papéis/CRUDs/CSV/relatórios avançados ficam no roadmap. Cliques usam fila local best effort e podem ser perdidos em queda abrupta ou sobrecarga. Desativação pode levar até cinco segundos. Não há alegação de carga, segurança certificada ou titularidade jurídica certificada.

O código é independente e os exemplos são fictícios. O guia privado foi atualizado com regras de prints, documentação, escopo rastreável e exposição de propriedade intelectual. Não copiar o guia/inventário nem regras proprietárias para este repositório. A análise privada de procedência está fora dele.

## Git e ambiente

Branch `feat/first-test`, sem remoto/publicação/PR. O checkpoint antigo é `592e3d1`; a correção de CSRF está em `76b93c5` e as correções da revisão em `aa64fe9`. Há commits de documentação/evidências posteriores.

O projeto padrão fica em execução na porta 8080. A antiga instância `link-tracker-demo` foi parada e seu volume preservado. A instância isolada de galeria da porta 18080 foi encerrada e seu volume preservado. Nunca remover dados de outro projeto.

O usuário autorizou também construir depois o segundo projeto menos complexo, `funnel-analytics`, com as mesmas regras de documentação, prints reutilizáveis, escopo e independência. Nenhuma publicação foi autorizada para qualquer projeto.


## Segunda entrega concluída

O `funnel-analytics` também está concluído localmente, porta 3001, branch `feat/first-delivery`. Possui 17 testes unitários, quatro testes Chromium, 11 verificações reais de RLS, smoke HTTP e 17 PNGs originais. README/HANDOFF desse repositório descrevem a entrega e a pendência de baixa severidade no audit de uma dependência transitiva. Continua sem remoto/publicação. O roteiro privado conjunto para revisão está em `portfolio-plans/REVISAO-DA-ENTREGA.md`, fora dos repositórios.
