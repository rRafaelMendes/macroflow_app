# Arquitetura

## Visão arquitetural

Proposta: aplicação web em monólito modular, com frontend HTML/CSS/JavaScript, backend Java SE e PostgreSQL. O backend concentra autenticação, regras de negócio, acesso a dados e integração com a API TACO; o navegador comunica-se somente com o backend do Macroflow.

```mermaid
flowchart LR
Browser[Frontend HTML CSS JS] -->|HTTP same-origin| Http[Java HttpServer]
Http --> Controller[Controllers]
Controller --> Service[Services]
Service --> Repo[Repositories JDBC]
Repo --> DB[(PostgreSQL)]
Service --> Auth[Autenticação e sessões]
Service --> TacoClient[Cliente TACO]
TacoClient -->|HTTPS JSON estático| TacoAPI[brolesi/taco GitHub Pages]
```

## Componentes

| Componente | Responsabilidade | Tecnologias |
| --- | --- | --- |
| Frontend | Busca alimentos, exibe nutrientes e oferece fluxos de conta, dieta e consumo. | HTML5, CSS3 puro, JavaScript |
| HTTP adapter | Recebe requisições e entrega respostas HTTP; mantém os endpoints same-origin. | `com.sun.net.httpserver.HttpServer` do JDK |
| Controllers | Validam protocolo e parâmetros, delegando operações aos serviços. | Java SE |
| Services | Aplicam regras de conta, plano alimentar, consumo, totais e validações. | Java SE |
| Planos alimentares | Implementam CRUD de planos, refeições e itens, isolamento por conta e cálculo nutricional. | Java SE, JDBC, cliente TACO |
| Autenticação | Deriva hashes de senha, valida sessões e associa a requisição à conta autenticada. | PBKDF2-HMAC-SHA-256, cookie HttpOnly |
| Repositories/DAOs | Persistem entidades e transações sem expor SQL aos serviços. | JDBC |
| Cliente TACO | Consulta listagem e detalhes estáticos, valida IDs e traduz falhas upstream. | `java.net.http.HttpClient` |
| Banco de dados | Mantém contas individuais, planos e registros de consumo com integridade referencial. | PostgreSQL |

## Comunicação e integrações

O protótipo atual usa `GET /api/foods` e `GET /api/foods/{id}` no backend Java, que encaminha para `foods.json` e `foods/{id}.json` do repositório brolesi/taco. A aplicação não envia a chave externa porque esses arquivos estáticos são públicos.

Nas funcionalidades persistentes, o frontend continuará chamando somente endpoints do Macroflow. Os services usam JDBC para transações locais e o cliente TACO para obter os valores nutricionais usados em dietas e snapshots de consumo.

O cadastro e a autenticação usam `POST /api/accounts` e `POST /api/sessions`. A sessão é um token aleatório enviado em cookie `HttpOnly; SameSite=Strict`, com validade de oito horas; o banco guarda somente o SHA-256 do token. A senha é derivada com PBKDF2-HMAC-SHA-256 e salt aleatório. Operações futuras sobre dados privados devem obter o `account_id` da sessão validada, nunca do corpo ou de parâmetros enviados pelo navegador.

Planos são acessados por `/api/plans` e todas as consultas e mutações incluem o `account_id` autenticado nas operações JDBC. A API calcula nutrientes proporcionalmente em gramas sem arredondar durante as somas; um nutriente ausente em qualquer item não é convertido em zero no total.

## Organização proposta

Estrutura proposta: `backend/src/main/java/macroflow/{auth,config,http,controllers,services,repositories,models,plans,integrations/taco}`, `backend/src/test/java/macroflow`, `frontend/` e `database/migrations/`.

Manter o protótipo atual pequeno enquanto houver apenas a busca TACO; separar classes por camada ao implementar contas e persistência.

## Banco de dados

Recomendação: PostgreSQL relacional. Contas, planos, refeições e itens têm relações claras, e chaves estrangeiras, restrições e transações ajudam a impedir que dados de uma conta se misturem com os de outra. O esquema inicial está no documento de [modelagem do banco](06-modelagem-banco.md).

## Dependências aprovadas

O backend usa o PostgreSQL JDBC Driver (`org.postgresql:postgresql`) para conexão ao banco e Jackson Databind para ler/serializar os JSON da TACO. Maven gerencia essas dependências. Versões estão fixadas em `backend/pom.xml`.

O parser JSON é necessário porque Java SE 17 não inclui uma API JSON padrão; o driver JDBC é necessário para conectar ao PostgreSQL. As alternativas consideradas foram Gson para JSON, MySQL Connector/J ou SQLite JDBC para outros bancos. Não foi adotado framework de backend.

## Implantação e ambientes

Desenvolvimento local: servir frontend e API pela mesma instância Java, como no protótipo. Produção, domínio, TLS, backups e gestão de segredos serão definidos antes da publicação. A integração TACO requer saída HTTPS para GitHub Pages. A preparação do ambiente de produção será detalhada na etapa de publicação.
