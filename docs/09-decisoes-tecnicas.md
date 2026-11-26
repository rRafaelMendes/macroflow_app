# Decisões técnicas

Registre decisões relevantes usando o formato abaixo, mantendo decisões anteriores para consulta. O status de cada ADR indica se a decisão foi aprovada ou se ainda requer validação.

## ADR-001: Fonte de dados nutricionais

- **Status:** Aprovada
- **Data:** 2026-11-24
- **Contexto:** O app precisa pesquisar alimentos e dados de calorias e macronutrientes.
- **Decisão:** Consumir a API estática JSON publicada em GitHub Pages pelo repositório `brolesi/taco`, usando Java 17 `HttpClient` no backend e endpoints locais de proxy. Não há API key; o navegador não acessa diretamente o host upstream.
- **Alternativas consideradas:** Importar a planilha TACO localmente; executar a API dinâmica Python/FastAPI do repositório; consultar USDA FoodData Central; cadastro manual, rejeitado pelo escopo.
- **Consequências:** A API publica 597 alimentos, com composição por 100 g, e pode não refletir mudanças em tempo real. O código do repositório declara MIT e os dados da TACO (4ª ed., 2011, NEPA/UNICAMP) são de acesso público gratuito para sistemas mediante atribuição explícita à fonte (`TACO/NEPA-Unicamp` e `brolesi/taco`), sem comercialização da tabela original como obra própria.

## ADR-002: Unidade de massa para quantidades

- **Status:** Aprovada
- **Data:** 2026-11-24
- **Contexto:** O sistema precisa comparar quantidades informadas com os valores da TACO, apresentados em base de 100 g.
- **Decisão:** Usar somente gramas (g) como unidade de entrada no MVP; não oferecer kg, mg, volume ou porções caseiras.
- **Alternativas consideradas:** Permitir várias unidades e conversões; rejeitada inicialmente para reduzir ambiguidades.
- **Consequências:** Interface e modelo usam uma única base de massa e não precisam converter unidades de volume.

## ADR-003: Precisão e arredondamento exibidos

- **Status:** Aprovada
- **Data:** 2026-11-24
- **Contexto:** A soma de valores nutricionais arredondados item a item pode introduzir diferenças acumuladas.
- **Decisão:** Preservar precisão durante cálculo e soma; exibir energia em kcal inteiras e macronutrientes com uma casa decimal em gramas, arredondando half-up apenas na apresentação.
- **Alternativas consideradas:** Arredondar cada item antes de somar; rejeitada por acumular erro.
- **Consequências:** O total exibido pode diferir da soma visual dos valores individuais já arredondados por até algumas décimas. A interface foi ajustada para kcal inteiras e macronutrientes com uma casa decimal.

## ADR-004: Preservação do histórico de consumo

- **Status:** Aprovada
- **Data:** 2026-11-24
- **Contexto:** O plano pode ser alterado ou excluído, e uma futura versão da tabela pode mudar valores nutricionais.
- **Decisão:** Salvar no registro de consumo um snapshot da descrição, código TACO quando disponível, edição da tabela, quantidade e nutrientes usados no cálculo. Alterar ou excluir o plano não altera registros de consumo; remover um registro exige ação explícita sobre ele.
- **Alternativas consideradas:** Recalcular registros antigos a partir do plano ou de dados atuais da API; rejeitadas por mudar o histórico sem ação da pessoa.
- **Consequências:** O banco preserva dados suficientes para exibir registros anteriores. A remoção de dados da conta será confirmada pelo usuário; cópias de segurança serão expurgadas em até 30 dias.

## ADR-005: Exclusão da conta

- **Status:** Aprovada
- **Data:** 2026-11-24
- **Contexto:** O usuário precisa poder encerrar sua conta individual e remover seus dados pessoais.
- **Decisão:** Exigir confirmação explícita antes da exclusão e remover os dados pessoais associados à conta.
- **Alternativas consideradas:** Exclusão sem confirmação; rejeitada para reduzir remoções acidentais.
- **Consequências:** A aplicação deve implementar a exclusão em todas as entidades associadas. Cópias de segurança serão expurgadas em até 30 dias (rotação padrão de backups).

## ADR-006: Banco de dados

- **Status:** Escolha técnica para o MVP
- **Data:** 2026-11-24
- **Contexto:** Contas individuais, planos, refeições e registros datados de consumo têm relações e precisam de integridade transacional.
- **Decisão:** Usar PostgreSQL relacional com JDBC.
- **Alternativas consideradas:** MySQL, também relacional; SQLite, mais simples para uso local mas menos adequado à concorrência e implantação multiusuário prevista.
- **Consequências:** Usar chaves estrangeiras, restrições, transações e tipos `NUMERIC` para quantidades e nutrientes. O driver JDBC PostgreSQL aprovado está declarado no Maven.

## ADR-007: Parser JSON e dependências do backend

- **Status:** Aprovada e adicionada ao Maven
- **Data:** 2026-11-24
- **Contexto:** O cliente TACO do backend desserializa respostas JSON tipadas com Jackson; PostgreSQL requer um driver JDBC.
- **Decisão:** Usar Maven, PostgreSQL JDBC Driver (`org.postgresql:postgresql`) versão 42.7.15 e Jackson Databind versão 2.23.0. Não adotar frameworks de backend.
- **Alternativas consideradas:** Gson no lugar de Jackson; MySQL Connector/J se o banco mudar; SQLite JDBC para implantação local simples; parser manual de JSON, não recomendado.
- **Consequências:** As dependências são pequenas e não mudam Java SE nem introduzem um framework. O build Maven compila para Java 17.

## ADR-008: Senhas e sessões de autenticação

- **Status:** Aprovada para o MVP
- **Data:** 2026-11-25
- **Contexto:** O MVP precisa autenticar contas individuais sem expor credenciais ou aceitar identificadores de conta fornecidos pelo navegador.
- **Decisão:** Derivar senhas com PBKDF2-HMAC-SHA-256, salt aleatório de 16 bytes e 600.000 iterações. Criar tokens de sessão aleatórios de 256 bits, armazenar somente seu SHA-256 no PostgreSQL e enviá-los em cookie `HttpOnly; SameSite=Strict`, com validade de oito horas. A flag `Secure` é configurável por `COOKIE_SECURE` e deve ser ativada em HTTPS.
- **Alternativas consideradas:** Armazenar senha em texto ou hash rápido, rejeitados por não proteger adequadamente credenciais; guardar token de sessão em texto no banco, rejeitado para reduzir exposição em vazamentos.
- **Consequências:** Senhas devem ter de 12 a 128 caracteres. A tabela de sessão é removida em cascata ao excluir a conta. Expiração e encerramento explícito invalidam sessões.

## Referência oficial

- [Repositório brolesi/taco](https://github.com/brolesi/taco)
- [Documentação da API estática TACO](https://brolesi.github.io/taco/api.dc.html)
- [Índice JSON da API TACO](https://brolesi.github.io/taco/index.json)
- [NEPA/Unicamp: Tabela TACO (Excel)](https://nepa.unicamp.br/publicacoes/tabela-taco-excel/)
