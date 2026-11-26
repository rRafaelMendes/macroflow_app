# Operação e publicação

Guia operacional para execução, segurança e publicação do Macroflow MVP.

## Requisitos de ambiente

- **Runtime:** JDK 17 ou superior (`jdk.httpserver` habilitado).
- **Banco de dados:** PostgreSQL 17 com as migrações [V1__initial_schema.sql](../database/migrations/V1__initial_schema.sql) e [V2__auth_sessions.sql](../database/migrations/V2__auth_sessions.sql) aplicadas.
- **Rede:** saída HTTPS liberada para `https://brolesi.github.io/taco/` (consulta estática da tabela TACO).

## Variáveis de ambiente obrigatórias

| Variável | Descrição | Exemplo em produção |
| --- | --- | --- |
| `PORT` | Porta HTTP do servidor Java (`127.0.0.1` por padrão) | `8080` |
| `DATABASE_URL` | URL JDBC PostgreSQL | `jdbc:postgresql://db-host:5432/macroflow` |
| `DATABASE_USER` | Usuário do banco | `macroflow` |
| `DATABASE_PASSWORD` | Senha forte do banco (nunca versionar) | *(segredo de ambiente)* |
| `COOKIE_SECURE` | Habilita flag `Secure` no cookie de sessão | `true` (obrigatório sob HTTPS) |

## Build e execução

```bash
mvn -f backend/pom.xml test
mvn -f backend/pom.xml -DskipTests package
```

Para executar em produção atrás de proxy reverso TLS (Nginx/Caddy/Cloudflare):

```bash
COOKIE_SECURE=true \
DATABASE_URL="jdbc:postgresql://127.0.0.1:5432/macroflow" \
DATABASE_USER="macroflow" \
DATABASE_PASSWORD="..." \
java -cp "backend/target/classes:$(cat backend/target/classpath.txt)" macroflow.TacoApiServer
```

## Verificações de segurança aplicadas

- Senhas derivadas com `PBKDF2WithHmacSHA256` (600.000 iterações, salt aleatório de 16 bytes) e validação constante contra enumeração de contas.
- Tokens de sessão aleatórios (256 bits) armazenados apenas como hash `SHA-256` no PostgreSQL, enviados em cookie `HttpOnly; SameSite=Strict` (e `Secure` quando `COOKIE_SECURE=true`).
- Isolamento estrito por `account_id` obtido exclusivamente da sessão em todas as rotas de planos (`/api/plans`) e consumo (`/api/consumption`).
- Cabeçalhos `X-Content-Type-Options: nosniff` e `Cache-Control: no-store` em todas as respostas.
- Limite de payload de 32 KiB por requisição JSON (`413` quando excedido).

## Retenção, exclusão de conta e atribuição de dados

- **Exclusão de conta (`DELETE /api/accounts/current`):** exige sessão válida e confirmação explícita (`{"confirm":true}`), removendo conta, sessões, planos e registros de consumo em cascata imediatamente no banco ativo.
- **Cópias de segurança:** backups automáticos do PostgreSQL devem adotar rotação máxima de **30 dias**, garantindo expurgo completo dos dados pessoais excluídos dentro desse prazo.
- **Atribuição TACO:** manter visível na interface a atribuição à *TACO, 4ª edição, NEPA/Unicamp (via brolesi/taco)*.
- **Pós-MVP antes de abertura pública:** implementar fluxo de recuperação de senha.
