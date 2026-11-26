# Requisitos não funcionais

Requisitos e restrições atualizados conforme as decisões do responsável pelo produto. Metas mensuráveis de desempenho, disponibilidade e compatibilidade ainda precisam ser definidas.

| ID | Categoria | Requisito ou restrição | Prioridade | Status |
| --- | --- | --- | --- | --- |
| RNF-01 | Tecnologias | O frontend será implementado com HTML5, CSS3 puro e JavaScript; o backend será Java SE. Não serão adotados frameworks ou bibliotecas restritos sem autorização prévia. | Alta | Confirmado como restrição |
| RNF-02 | Privacidade e acesso | Os dados de cada pessoa devem ser isolados por conta e acessíveis somente à própria pessoa no escopo atual; nutricionistas não terão acesso. | Alta | Confirmado |
| RNF-03 | Segurança | Senhas não devem ser armazenadas em texto puro; credenciais e segredos de implantação não devem ser incluídos no código-fonte ou versionados. | Alta | Confirmado como diretriz |
| RNF-04 | Integridade | Cálculos devem usar valores numéricos, unidades e bases nutricionais explícitas; valores intermediários não devem ser arredondados. | Alta | Confirmado |
| RNF-05 | Resiliência | Falhas ou ausência de resposta da API TACO devem ser comunicadas sem exibir valores nutricionais inventados. | Alta | Confirmado |
| RNF-06 | Usabilidade | A interface deverá distinguir visualmente o plano alimentar do consumo real e identificar calorias e macronutrientes. | Média | Confirmado |
| RNF-07 | Integridade | Nutrientes ausentes na fonte (`null`) não devem ser tratados como zero; a interface deve exibi-los como `"N/D"` (Não disponível), distinguindo-os de valores iguais a zero. | Alta | Confirmado |

O endpoint JSON estático consultado não exige API key. A integração depende de conectividade com o GitHub Pages; o backend deve informar indisponibilidade sem inventar valores. Após exclusão de conta, cópias de segurança são expurgadas em até 30 dias. Metas de tempo de resposta, navegadores suportados, acessibilidade e disponibilidade serão definidas antes da publicação (BL-09).
