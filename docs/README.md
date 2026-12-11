# Documentação

| Documento | Conteúdo |
|-----------|----------|
| [Especificação de domínio e requisitos v1.0](especificacao-dominio-e-requisitos-v1.0.pdf) | Referência de negócio: perfis, regras de produto, estoque, pedido e pagamento, arquitetura, roadmap e critérios do MVP |
| [ADRs](adr/) | Registros de decisões de arquitetura |

## ADRs (Architecture Decision Records)

Um ADR registra **uma** decisão de arquitetura: o contexto, a decisão, as alternativas
consideradas e as consequências. Uma decisão aceita não é editada depois; se ela mudar,
um novo ADR a substitui e o antigo passa a ter o status "Substituída por ADR-XXXX".

| ADR | Título | Status |
|-----|--------|--------|
| [0001](adr/0001-monolito-modular.md) | Monólito modular em uma única aplicação Spring Boot | Aceita |
| [0002](adr/0002-compensacao-em-vez-de-transacao.md) | Compensação exata em vez de transação multidocumento na reserva de estoque | Aceita |
