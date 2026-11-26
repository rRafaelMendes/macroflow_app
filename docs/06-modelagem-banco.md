# Modelagem do banco de dados

## Tecnologia e convenções

Banco escolhido: PostgreSQL relacional. O esquema abaixo é uma proposta para o MVP e usa UUIDs como chaves primárias, `NUMERIC` para quantidades/valores nutricionais e `TIMESTAMPTZ` para auditoria. As datas do diário são datas locais (`DATE`), sem horário.

Regras confirmadas: quantidades em gramas; plano e consumo real separados; cada registro pertence a uma conta; consumo guarda snapshot nutricional; exclusão confirmada da conta remove seus dados pessoais.

## Entidades

| Entidade | Descrição | Atributos principais |
| --- | --- | --- |
| Conta (`account`) | Identidade individual e proprietária dos dados; login por e-mail. | `id` UUID PK; `email` UNIQUE; `password_hash`; `created_at` |
| Plano alimentar (`diet_plan`) | Dieta prescrita cadastrada pela pessoa. | `id` UUID PK; `account_id` FK; `name`; `created_at`; `updated_at` |
| Refeição do plano (`planned_meal`) | Refeição que compõe um plano. | `id` UUID PK; `diet_plan_id` FK; `name`; `display_order` |
| Item do plano (`planned_food`) | Alimento TACO e quantidade previstos na refeição. | `id` UUID PK; `planned_meal_id` FK; `taco_food_id`; `quantity_g NUMERIC(10,3)` |
| Registro de consumo (`consumption_record`) | Consumo real de uma conta em uma data e refeição, independente do plano. | `id` UUID PK; `account_id` FK; `consumed_on DATE`; `meal_name`; `created_at` |
| Item consumido (`consumed_food`) | Alimento e quantidade consumidos, com snapshot nutricional. | `id` UUID PK; `consumption_record_id` FK; `taco_food_id`; `food_description`; `source_version`; `quantity_g NUMERIC(10,3)`; `energy_kcal_per_100g NUMERIC(12,5)`; `protein_g_per_100g NUMERIC(12,5)`; `carbohydrate_g_per_100g NUMERIC(12,5)`; `lipids_g_per_100g NUMERIC(12,5)` |

Os valores de nutrientes no snapshot podem ser `NULL` quando a API não os fornece; não usar zero como substituto. Os campos de snapshot devem usar precisão decimal suficiente para preservar os valores retornados.

## Relacionamentos

```mermaid
erDiagram
ACCOUNT ||--o{ DIET_PLAN : owns
DIET_PLAN ||--|{ PLANNED_MEAL : contains
PLANNED_MEAL ||--o{ PLANNED_FOOD : includes
ACCOUNT ||--o{ CONSUMPTION_RECORD : logs
CONSUMPTION_RECORD ||--|{ CONSUMED_FOOD : contains
```

Os itens consumidos não têm FK para o plano: apagar ou editar o plano não altera o diário. O snapshot em `consumed_food` permite reexibir os nutrientes usados mesmo se a API ou o alimento mudar.

## Índices, integridade e retenção

- FKs de `diet_plan` e `consumption_record` apontam para `account`; as tabelas filhas apontam para seus respectivos pais.
- `CHECK (quantity_g > 0)` em itens planejados e consumidos.
- Exclusão de um plano remove suas refeições e itens planejados; exclusão de um registro de consumo remove seus itens. Consumo não é apagado ao excluir um plano.
- Índices em `diet_plan.account_id`, `consumption_record(account_id, consumed_on)` e nas FKs das tabelas filhas.
- Exclusão da conta remove os dados pessoais associados após confirmação; prazo de expurgo de cópias de segurança permanece pendente.

## Pontos para detalhar

- Fluxo de recuperação de senha.
- Se `display_order` é necessário para ordenar refeições e qual regra de ordenação usar.
- Precisão decimal final no PostgreSQL e como apresentar nutrientes ausentes na interface.
- Como obter e persistir a versão da API TACO usada no snapshot.
