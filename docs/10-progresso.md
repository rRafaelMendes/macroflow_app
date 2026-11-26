# Progresso

## Estado atual

Fase atual: MVP concluído (BL-01 a BL-09 concluídas no repositório). Restam apenas itens pós-MVP definidos fora do escopo inicial (recuperação de senha antes da abertura pública).

Conclusão estimada do projeto: 20%. Estimativa inicial após concluir o protótipo TACO, arquitetura e modelo lógico; será revisada conforme as funcionalidades forem implementadas.

## Concluído

- Estrutura inicial do repositório e documentação criada.
- Confirmados: contas individuais sem acesso de nutricionistas; registro do plano e do consumo real; alimentos consultados por fonte definida, sem cadastro manual pelo usuário; edição e exclusão; calorias e macronutrientes; unidades de massa.
- Escolhida a API estática brolesi/taco, baseada na TACO/NEPA-Unicamp; não exige API key externa.
- Protótipo implementado: servidor Java 17 serve a tela e encaminha listagem/detalhes; frontend busca alimentos e calcula nutrientes por gramas.
- Validado manualmente: página e endpoints HTTP, busca sem acentos, detalhe nutricional, cálculo proporcional, ID inválido e resposta de saúde do backend.
- Aprovados: gramas como unidade única; kcal inteiras e macros com uma casa decimal, arredondamento half-up só na apresentação; snapshot e preservação do consumo; exclusão de conta com confirmação e remoção dos dados pessoais.
- Aprovados: e-mail como identificador de login; Maven, PostgreSQL JDBC Driver e Jackson.
- Build Maven para Java 17 validado; cliente TACO tipado com Jackson, configuração JDBC por variáveis de ambiente e migração SQL inicial criados.
- PostgreSQL 17 descartável: migração aplicada; seis tabelas criadas; JDBC conectado; cascata de exclusão testada.
- BL-02 concluído: arquitetura em camadas e modelo ER documentados.
- Requisitos funcionais, não funcionais e regras de negócio atualizados com as decisões recebidas.
- Compose local criado com volume persistente, credenciais por ambiente e migrações de inicialização.
- API de cadastro, login, sessão atual e logout implementada; senha derivada com PBKDF2 e token de sessão guardado como hash.
- BL-06 implementada: endpoints autenticados de CRUD para planos, refeições e itens TACO; quantidades em gramas, ordenação automática e totais nutricionais exatos por refeição/plano.
- Isolamento entre contas validado em todas as rotas de plano; totais mantêm `null` quando a TACO não fornece um nutriente.
- BL-01 concluída: termos de uso TACO verificados (atribuição NEPA/UNICAMP e MIT do `brolesi/taco`), expurgo de backups definido em até 30 dias, nutrientes ausentes definidos como `"N/D"`, RN-07/RNFs aprovados e recuperação de senha definida como pós-MVP.
- BL-05 concluída: exibição de nutrientes ausentes ajustada para `"N/D"` e atribuição `TACO / NEPA-UNICAMP (via brolesi/taco)` no frontend; suíte de testes unitários da integração TACO (`TacoApiClientTest`) adicionada e validada via Maven.
- BL-07 implementada e validada no backend: endpoints autenticados `/api/consumption` para CRUD de registros por data e alimentos consumidos com snapshot nutricional (`consumed_food`), independência do plano alimentar, `ConsumptionServiceTest` e testes HTTP ponta a ponta em PostgreSQL 17.
- BL-04 concluída: isolamento entre duas contas validado via HTTP em planos (`BL-06`) e consumo (`BL-07`).
- BL-08 concluída: interface web responsiva em HTML5, CSS3 puro e JavaScript (`frontend/`) cobrindo cadastro/login/logout, consulta TACO com `"N/D"`, planos alimentares (verde) e consumo real por data (âmbar).
- BL-09 concluída: exclusão confirmada de conta (`DELETE /api/accounts/current`) implementada no backend e frontend, `README.md` e `docs/11-operacao-e-publicacao.md` atualizados, testes Maven e validação HTTP/segurança ponta a ponta aprovados.

## Em andamento

- Nenhuma tarefa em andamento no momento.

## Pendente

- Implementar fluxo de recuperação de senha antes da publicação pública (definido como fora do escopo do MVP).

## Problemas e riscos

- A API estática expõe 597 alimentos e depende da disponibilidade do GitHub Pages; o catálogo e a atualização podem não cobrir todos os alimentos desejados.
- Dados de conta e alimentação exigem isolamento adequado, proteção de credenciais e cumprimento da política de exclusão imediata no banco com expurgo de backups em até 30 dias.

## Próximos passos

1. Definir com o responsável qual tarefa iniciar em seguida (ex.: BL-07 registro de consumo, validação final da BL-05 ou BL-08 interface web).
2. Implementar o registro de consumo (BL-07), isolado por sessão e com snapshot nutricional.
3. Construir a interface web para cadastro/login, planos e consumo (BL-08).

## Histórico

| Data | Atualização |
| --- | --- |
| 2026-11-24 | Criação da estrutura inicial de documentação e diretórios. |
| 2026-11-24 | Escopo do MVP atualizado com as decisões do responsável; requisitos e backlog inicial registrados. |
| 2026-11-24 | Fonte definida como API estática brolesi/taco, baseada na TACO; integração Java/HTML/JS inicial implementada sem chave externa. |
| 2026-11-24 | Smoke tests confirmaram página HTTP 200, listagem de 597 alimentos, detalhe nutricional e rejeição de ID inválido. |
| 2026-11-24 | Responsável aprovou unidade, arredondamento, snapshot do consumo e exclusão de conta; BL-01 permanece parcial por termos de dados e pendências operacionais. |
| 2026-11-24 | E-mail e dependências aprovados; Maven compilou o backend; arquitetura/modelo BL-02 concluídos e migração PostgreSQL preparada. |
| 2026-11-24 | Cliente TACO tipado com Jackson integrado; build Maven e endpoints de lista/detalhe validados. |
| 2026-11-24 | BL-03 validada em PostgreSQL 17 descartável: migração, JDBC e cascata de exclusão verificados; sem credenciais persistidas. |
| 2026-11-25 | Iniciada BL-04 após autorização; API de contas e sessões e Compose local preparados para validação. |
| 2026-11-25 | Maven test passou (2 testes); Compose aplicou as sete tabelas; fluxos HTTP de conta validados e volume PostgreSQL preservou o esquema após reinício. Contas de teste removidas. |
| 2026-11-25 | BL-06 concluída no backend: CRUD autenticado de planos/refeições/itens, cálculo e totais validados; integração HTTP confirmou isolamento entre duas contas e limpeza dos dados de teste. |
| 2026-11-25 | BL-01 concluída: termos TACO verificados (NEPA/UNICAMP + MIT do `brolesi/taco`), expurgo de backups em até 30 dias, `"N/D"` para nutrientes ausentes, RN-07/RNFs aprovados e recuperação de senha definida como pós-MVP. |
| 2026-11-25 | BL-05 concluída: `"N/D"` para nutrientes ausentes e atribuição de fonte atualizados no frontend; `TacoApiClientTest` adicionado e `mvn test` passou (10 testes). |
| 2026-11-25 | BL-07 implementada no backend: `/api/consumption` com CRUD por data, snapshot nutricional TACO e `ConsumptionServiceTest`; `mvn test` passou (14 testes). |
| 2026-11-25 | Validação HTTP ponta a ponta em PostgreSQL 17 (`compose.yaml`): CRUD de consumo, snapshot TACO, independência após exclusão do plano e isolamento entre duas contas verificados (`BL-07` e `BL-04` concluídas). |
| 2026-11-25 | BL-08 concluída: interface web responsiva (`index.html`, `taco-calculator.css`, `taco-calculator.js`) para contas, busca TACO, planos alimentares e consumo diário. |
| 2026-11-25 | BL-09 concluída: exclusão confirmada de conta (`DELETE /api/accounts/current`), guia operacional (`docs/11-operacao-e-publicacao.md`), `mvn test` (14 testes) e validação HTTP/segurança aprovados. |
