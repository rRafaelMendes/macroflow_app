# Macroflow

Aplicativo web para organizar dietas prescritas e registrar o consumo alimentar individual.

## Estrutura

- `docs/`: visão geral, requisitos, arquitetura, planejamento e progresso.
- `frontend/`: ponto de entrada e arquivos da interface web.
- `backend/`: código da aplicação no servidor.
- `database/`: scripts e migrações do banco de dados.
- `tests/`: testes automatizados.

## Documentação

Comece por [docs/01-visao-geral.md](docs/01-visao-geral.md) e consulte o índice de documentos em `docs/`.

## Executar localmente

Requer JDK 17 ou superior, Maven 3.9 ou superior, Docker Compose e conexão com a internet para consultar os JSON estáticos da TACO.

```bash
if [ ! -f .env ]; then cp .env.example .env; fi
# Em uma instalação nova, edite .env e substitua DATABASE_PASSWORD por uma senha local forte.
docker compose up -d
set -a
. ./.env
set +a
MAVEN_OPTS='--add-modules=jdk.httpserver' mvn -f backend/pom.xml compile exec:java
```

Abra `http://127.0.0.1:8080`. O PostgreSQL fica exposto somente em `127.0.0.1:5432`; o volume `macroflow-postgres` preserva os dados entre reinicializações. As migrações são executadas automaticamente apenas na primeira inicialização do volume. Para aplicar migrações posteriores a um banco já existente, execute-as manualmente com `psql`.

O backend encaminha `GET /api/foods` e `GET /api/foods/{id}` para a API estática do repositório [brolesi/taco](https://github.com/brolesi/taco). Não é necessária API key. A conexão JDBC usa `DATABASE_URL`, `DATABASE_USER` e `DATABASE_PASSWORD` do ambiente; não grave credenciais no código ou no Git.

## API de contas

- `POST /api/accounts` recebe `{"email":"...","password":"..."}` e cria uma conta. E-mails são normalizados para minúsculas; senhas devem ter de 12 a 128 caracteres.
- `DELETE /api/accounts/current` exige sessão autenticada e `{"confirm":true}` para excluir a conta e todos os dados pessoais associados em cascata.
- `POST /api/sessions` autentica e cria uma sessão de oito horas em cookie `HttpOnly` e `SameSite=Strict`.
- `GET /api/session` retorna a conta da sessão atual.
- `DELETE /api/sessions/current` encerra a sessão.

As senhas são armazenadas com PBKDF2-HMAC-SHA-256; tokens de sessão são armazenados somente como hashes. Em desenvolvimento, `COOKIE_SECURE=false` permite HTTP local. Configure `COOKIE_SECURE=true` quando servir a aplicação por HTTPS.

## API de planos alimentares

Todas as rotas abaixo exigem uma sessão autenticada. O `account_id` é obtido exclusivamente da sessão:

- `GET /api/plans`, `POST /api/plans` (`{"name":"..."}`).
- `GET`, `PUT` (`{"name":"..."}`) e `DELETE /api/plans/{planId}`.
- `POST /api/plans/{planId}/meals` (`{"name":"...","displayOrder":0}`); a ordem é atribuída automaticamente quando omitida.
- `PUT` (`{"name":"...","displayOrder":0}`) e `DELETE /api/plans/{planId}/meals/{mealId}`.
- `POST /api/plans/{planId}/meals/{mealId}/foods` (`{"tacoFoodId":1,"quantityG":100}`).
- `PUT` (`{"quantityG":150}`) e `DELETE /api/plans/{planId}/meals/{mealId}/foods/{foodId}`.

Leituras e alterações de plano retornam a árvore do plano com itens e totais nutricionais por item, refeição e plano. Os cálculos preservam a precisão e nutrientes ausentes permanecem `null`; o frontend arredonda somente para exibição e exibe `"N/D"` para valores ausentes. Operações em recursos de outra conta respondem como não encontrados.

## API de registro de consumo

Todas as rotas exigem sessão autenticada e mantêm o diário independente dos planos alimentares:

- `GET /api/consumption` (ou `GET /api/consumption?date=AAAA-MM-DD` para resumo diário com totais) e `POST /api/consumption` (`{"consumedOn":"AAAA-MM-DD","mealName":"..."}`).
- `GET`, `PUT` (`{"consumedOn":"AAAA-MM-DD","mealName":"..."}`) e `DELETE /api/consumption/{recordId}`.
- `POST /api/consumption/{recordId}/foods` (`{"tacoFoodId":1,"quantityG":150}`) grava snapshot nutricional da TACO.
- `PUT` (`{"quantityG":200}`) e `DELETE /api/consumption/{recordId}/foods/{foodId}`.

Para implantação e operação em produção, consulte [docs/11-operacao-e-publicacao.md](docs/11-operacao-e-publicacao.md).
