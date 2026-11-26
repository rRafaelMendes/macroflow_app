# Requisitos funcionais

Requisitos atualizados conforme as decisões do responsável pelo produto. A consulta será feita pela API estática do repositório brolesi/taco, que publica dados da TACO do NEPA/Unicamp em JSON. Unidades, arredondamento, histórico e exclusão de conta foram aprovados.

| ID | Requisito | Prioridade | Status |
| --- | --- | --- | --- |
| RF-01 | Permitir que cada pessoa crie uma conta individual usando e-mail como identificador de login e acesse somente seus próprios dados. Não haverá acesso de nutricionistas no MVP. | Alta | Confirmado |
| RF-02 | Permitir cadastrar, editar e excluir um plano alimentar, suas refeições e os itens alimentares associados. | Alta | Confirmado |
| RF-03 | Permitir pesquisar e selecionar alimentos da API TACO, exibindo a descrição, categoria e ID retornados. Não permitir cadastro manual pelo usuário. | Alta | Confirmado; integração inicial implementada |
| RF-04 | Permitir informar quantidades positivas de alimentos em gramas (g). | Alta | Confirmado |
| RF-05 | Calcular calorias, proteínas, carboidratos e gorduras para a quantidade informada, com base nos valores e na unidade de referência da fonte. | Alta | Confirmado; depende dos nutrientes disponíveis por alimento |
| RF-06 | Permitir registrar, editar e excluir o consumo real de alimentos por data e refeição, separado do plano alimentar. | Alta | Confirmado |
| RF-07 | Exibir os valores nutricionais por alimento, refeição e dia, distinguindo os totais do plano dos totais do consumo real. | Alta | Confirmado |
| RF-08 | Permitir excluir uma conta mediante confirmação e remover os dados pessoais associados. | Média | Confirmado |

## Critérios de aceite

- **RF-01:** Uma pessoa cria a conta com e-mail, autentica-se e consulta apenas os dados associados à própria conta; não existe perfil ou acesso de nutricionista no MVP.
- **RF-02:** A pessoa consegue criar, alterar e excluir planos, refeições e itens alimentares de acordo com as regras de histórico que serão definidas.
- **RF-03:** A pesquisa retorna alimentos da listagem TACO e carrega os detalhes pelo ID; não há fluxo para criar alimentos manualmente; falhas e ausência de resultados são informadas.
- **RF-04:** A quantidade aceita é maior que zero e informada em gramas; não são aceitas unidades de volume ou porções caseiras.
- **RF-05:** Para cada nutriente disponível, o valor calculado é proporcional à quantidade e pode ser conferido com exemplos de teste definidos antes da implementação. Nutriente ausente não é apresentado como zero.
- **RF-06:** Um registro de consumo fica associado à conta, data e refeição e pode ser consultado independentemente do plano prescrito.
- **RF-07:** Cada total corresponde à soma dos itens da refeição ou do dia e mantém separados os valores planejados e os efetivamente registrados. Excluir ou editar o plano não altera os valores já registrados no consumo real.
- **RF-08:** A exclusão exige confirmação explícita e remove os dados pessoais da conta; cópias de segurança são expurgadas em até 30 dias (rotação padrão de backups).

## Fora do escopo atual

Não estão aprovados no MVP: acesso de nutricionistas, cadastro manual de alimentos, prescrição automática, recomendações automáticas de substituição, lembretes, exportação, acompanhamento de peso e fluxo de recuperação de senha (previsto para antes da publicação pública).
