# Visão geral

## Objetivo

Permitir que cada pessoa registre uma dieta recebida de um nutricionista e acompanhe, separadamente, o plano e o que realmente consumiu, com cálculos de calorias e macronutrientes.

O aplicativo é uma ferramenta de registro e cálculo; não prescreve dietas nem substitui a orientação de um profissional.

## Público-alvo

Pessoas com contas individuais que desejam organizar uma dieta prescrita e registrar o próprio consumo. No escopo atual, nutricionistas não terão acesso ao sistema.

## Escopo inicial

- Contas individuais e isolamento dos dados de cada pessoa.
- Cadastro, edição e exclusão de dietas, refeições e itens alimentares.
- Pesquisa e seleção de alimentos pela API estática do repositório brolesi/taco, baseada na TACO do NEPA/Unicamp; não haverá cadastro manual de alimentos.
- Registro, por data, do consumo real, separado do plano alimentar.
- Cálculo de calorias, proteínas, carboidratos e gorduras por alimento, refeição e dia, conforme os dados disponíveis na fonte.
- Quantidades informadas em gramas (g), unidade única aprovada para o MVP.

## Fora de escopo

- Acesso de nutricionistas às contas ou às dietas de usuários.
- Prescrição automática de dietas e recomendações automáticas de substituição de alimentos.
- Cadastro manual de alimentos.
- Funcionalidades adicionais não validadas, como lembretes, exportação e acompanhamento de peso.

## Decisões ainda pendentes

- Confirmação das condições de uso/licença dos dados TACO fornecidos pelo repositório brolesi/taco antes da publicação.
- Validação de que os 597 alimentos da 4ª edição atendem à cobertura desejada; a edição publicada é de 2011.

## Glossário

| Termo | Definição |
| --- | --- |
| Macroflow | Nome provisório do projeto. |
| Plano alimentar | Dieta e refeições prescritas que a pessoa registra no aplicativo. |
| Consumo real | Alimentos e quantidades que a pessoa informa ter consumido em uma data. |
