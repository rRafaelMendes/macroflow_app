# Backlog

Backlog inicial do MVP. Complexidade e dependências são estimativas preliminares e serão refinadas após a modelagem.

| ID | Tarefa | Descrição | Prioridade | Complexidade | Dependência | Critério de conclusão | Status |
| --- | --- | --- | --- | --- | --- | --- | --- |
| BL-01 | Validar requisitos e regras de dados | Registrar decisões aprovadas de gramas, arredondamento, snapshot e exclusão de conta; verificar condições de uso dos dados TACO e pendências de backups/nutrientes ausentes. | Alta | Média | Decisões do responsável pelo produto | Decisões aprovadas documentadas; termos dos dados verificados; tratamento de backups e valores ausentes definido antes da publicação. | Concluído |
| BL-02 | Definir arquitetura e modelo de dados | Detalhar camadas Java SE, integração TACO, contas, plano, refeições, consumo e snapshots históricos. | Alta | Grande | Requisitos do MVP | Arquitetura e ER documentados; e-mail, PostgreSQL, Maven, driver e parser JSON validados. | Concluído |
| BL-03 | Preparar banco de dados | Preparar conexão JDBC por ambiente e migração SQL inicial do PostgreSQL. | Alta | Média | BL-02 | Build Maven compila; conexão testada contra PostgreSQL; migração aplicada e conferida. | Concluído; validação em PostgreSQL 17 descartável |
| BL-04 | Implementar contas e isolamento | Criar autenticação e garantir acesso de cada pessoa somente aos próprios dados. | Alta | Grande | BL-03 | Testes confirmam isolamento entre contas e credenciais protegidas. | Concluído; autenticação e isolamento validados em planos e consumo |
| BL-05 | Integrar API TACO | Consumir JSON estático do repositório brolesi/taco pelo backend Java e disponibilizar busca, detalhes e cálculo de nutrientes no frontend. | Alta | Grande | BL-01, BL-02 | Busca, detalhe e cálculo por gramas funcionam; falhas e nutrientes ausentes são tratados; fonte é atribuída. | Concluído; cálculo, tratamento de falhas, `"N/D"` e atribuição de fonte validados |
| BL-06 | Implementar plano alimentar | Criar, consultar, editar e excluir planos, refeições e itens selecionados na API. | Alta | Grande | BL-03, BL-04, BL-05 | Fluxos aprovados funcionam com cálculos por refeição e plano. | Concluído; API CRUD, isolamento por conta e cálculos validados |
| BL-07 | Implementar registro de consumo | Registrar, consultar, editar e excluir consumo real por data, separado do plano. | Alta | Grande | BL-03, BL-04, BL-05 | Totais por refeição e dia refletem os registros de consumo sem alterar o plano. | Concluído; API CRUD, snapshot nutricional, isolamento e testes HTTP em PostgreSQL validados |
| BL-08 | Construir interface web | Implementar telas responsivas com HTML, CSS puro e JavaScript para contas, planos, busca e consumo. | Alta | Grande | BL-04, BL-05; pode avançar em paralelo após contratos de tela/API | Fluxos principais utilizáveis em celular e computador. | Concluído; interface responsiva HTML/CSS/JS implementada para contas, TACO, planos e consumo |
| BL-09 | Validar qualidade e publicar | Executar testes, corrigir problemas e preparar implantação e documentação operacional. | Média | Grande | BL-06, BL-07, BL-08 | Critérios de aceite e verificações de segurança atendidos; publicação documentada. | Concluído; exclusão de conta (`RF-08`), suíte de testes, validação HTTP/segurança e guia operacional concluídos |

## Definição de pronto

Cada tarefa deve atender ao seu critério de conclusão, ter testes adequados à mudança e atualizar a documentação afetada. Nenhuma funcionalidade avança para a etapa seguinte sem validação do responsável pelo produto.
