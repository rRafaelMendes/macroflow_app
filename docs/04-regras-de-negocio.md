# Regras de negócio

Regras atualizadas conforme as decisões do responsável pelo produto. Itens marcados como propostos aguardam aprovação.

| ID | Regra | Justificativa | Status |
| --- | --- | --- | --- |
| RN-01 | Cada conta individual pode acessar e gerenciar somente seus próprios planos e registros de consumo; não haverá acesso de nutricionistas no MVP. | Delimita permissões e privacidade no escopo atual. | Confirmada |
| RN-02 | Os alimentos usados em planos e registros devem ser selecionados pela API TACO do repositório brolesi/taco; não é permitido criar alimentos manualmente. | Decisão explícita de escopo e fonte escolhida. | Confirmada |
| RN-03 | A quantidade de cada alimento será informada em gramas (g), como unidade única de entrada no MVP. | A TACO apresenta composição nutricional em base de 100 g; usar uma unidade reduz conversões e ambiguidades. | Confirmada |
| RN-04 | Para nutrientes informados por 100 g, o valor correspondente à quantidade será calculado proporcionalmente; unidades incompatíveis ou alimentos sem base em massa utilizável não serão calculados. | Mantém coerência entre quantidade informada e base nutricional. | Confirmada |
| RN-05 | Os totais do plano prescrito e do consumo real devem ser calculados e apresentados separadamente. | O consumo pode divergir da dieta planejada. | Confirmada |
| RN-06 | Os totais por refeição e dia são somados usando valores não arredondados; apenas a apresentação é arredondada: calorias para kcal inteira e macronutrientes para 0,1 g, com regra half-up. | Evita acumular erro de arredondamento ao somar itens. | Confirmada |
| RN-07 | A aplicação não prescreve dietas nem recomenda alterações ou substituições por conta própria. | Mantém o app como ferramenta de registro e cálculo. | Confirmada |
| RN-08 | Ao registrar um consumo, guardar uma cópia da descrição, código TACO quando disponível, versão da tabela, quantidade e valores nutricionais usados no cálculo. | Alterações futuras na base não devem mudar silenciosamente o diário histórico. | Confirmada |
| RN-09 | Editar ou excluir dieta, refeição ou alimento do plano não altera nem exclui registros de consumo já salvos; um registro de consumo só é removido por ação explícita sobre esse registro. | Mantém o diário independente do plano e evita perda acidental do histórico. | Confirmada |
| RN-10 | Exibir TACO/NEPA-Unicamp como fonte dos dados nutricionais e não tratar alimentos ausentes na tabela como se tivessem valores conhecidos. | Mantém a origem dos dados e evita estimativas não verificadas. | Confirmada |
| RN-11 | Excluir uma conta somente após confirmação explícita e remover os dados pessoais associados, com expurgo de cópias de segurança em até 30 dias. | Evita exclusão acidental e aplica a decisão aprovada para encerramento de conta e retenção de backups. | Confirmada |
| RN-12 | Usar o e-mail como identificador único de login da conta. | Decisão aprovada pelo responsável pelo produto. | Confirmada |

## Exceções e casos especiais

- Alimento não encontrado pela busca da API TACO: informar a situação; não permitir substituir o resultado por um alimento cadastrado manualmente.
- Nutriente ausente na resposta da API (`null`): não apresentar esse nutriente como zero; exibir como `"N/D"` (Não disponível) na interface.
- Alimento ou nutriente sem valor na tabela: não apresentar o nutriente ausente como zero; exibir como `"N/D"` (Não disponível).
- Exclusão da conta: os dados pessoais da aplicação serão removidos imediatamente após confirmação; cópias de segurança serão expurgadas em até 30 dias (rotação padrão de backups).

## Verificação da API e da fonte

- O repositório brolesi/taco oferece uma API REST dinâmica em FastAPI e uma versão JSON estática publicada no GitHub Pages; a integração implementada usa os recursos estáticos `foods.json` e `foods/{id}.json`, sem API key.
- O catálogo contém 597 alimentos. Os valores nutricionais são expressos por 100 g de parte comestível; os campos da API incluem energia, proteína, carboidrato e lipídios, além de outros nutrientes.
- O JSON estático é gerado a partir da versão do repositório e não é atualizado em tempo real. A aplicação depende da disponibilidade do GitHub Pages.
- O código do repositório `brolesi/taco` declara licença MIT. Os dados nutricionais são da Tabela TACO (4ª edição, 2011) do NEPA/UNICAMP (além de fontes públicas como IBGE e Ministério da Saúde), disponibilizados gratuitamente para consulta pública e uso em sistemas mediante atribuição explícita à fonte (`TACO / NEPA-UNICAMP` e `brolesi/taco`), sem apropriação ou comercialização da tabela original como obra própria.
- Os valores ausentes são retornados como `null`; não devem ser convertidos para zero nos cálculos ou na interface (exibir `"N/D"`).

## Decisões de publicação e escopo pós-MVP

- **Termos dos dados TACO:** Confirmado uso com atribuição explícita à TACO/NEPA-UNICAMP (4ª ed., 2011) e ao repositório `brolesi/taco` (código MIT).
- **Retenção de backups:** Expurgo em até 30 dias após exclusão da conta (rotação padrão de backups).
- **Nutriente ausente na interface:** Exibir `"N/D"` (Não disponível), distinguindo de `0`.
- **Prescrição/substituições (RN-07):** Confirmado que o app não prescreve dietas nem sugere substituições.
- **Recuperação de senha:** Definido como fora do escopo do MVP; será implementado antes da publicação pública.
