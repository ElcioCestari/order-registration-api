# ADR-0002: Compensação exata em vez de transação multidocumento na reserva de estoque

- **Status:** Aceita
- **Data:** 2026-12-11
- **Referência:** [Especificação de domínio e requisitos v1.0](../especificacao-dominio-e-requisitos-v1.0.pdf), seções 8 e 14;
  experimento em `ReservationContentionExperimentTest`

## Contexto

Reservar o estoque de um pedido grava vários documentos: a reserva e um documento de estoque por produto. Cada
gravação é atômica sozinha, mas não juntas. É um *dual write*: se o processo cair no meio, parte do estoque fica
segura e ninguém sabe qual.

O projeto resolveu isso por compensação, sem transação:

- cada documento de estoque guarda quem segura unidades (`holds: [{orderId, quantity}]`), e segurar, devolver e
  consumir filtram por esse registro, então cada operação mexe no estoque no máximo uma vez por pedido (passo 16.1);
- se falta estoque num item, a própria requisição devolve o que já segurou;
- se o processo cai no meio, a reserva fica em `RESERVING` e uma rotina devolve o que o pedido segura depois de
  5 minutos (passo 16.2);
- as outras gravações duplas (pedido × reserva, pagamento × pedido) têm suas rotinas de reconciliação (passo 15).

O MongoDB oferece outra saída: uma transação multidocumento. A reserva e todos os itens fazem *commit* juntos ou
somem juntos, e uma queda não deixa nada pela metade. O preço: exige replica set, e duas transações que escrevem
no mesmo documento entram em conflito (`WriteConflict`). O banco aborta uma delas e ela precisa ser refeita do
começo. O Spring não refaz sozinho.

A pergunta desta ADR: qual das duas vai para produção?

## Decisão

**A reserva de estoque continua com compensação exata.** A versão com transação existe só nos testes
(`TransactionalStockReservation`), como base do experimento abaixo. O MongoDB do Compose continua standalone.

## Experimento

As duas versões correram as mesmas disputas, no mesmo MongoDB 6.0 (replica set de um nó, Testcontainers),
no runner `ubuntu-latest` do GitHub Actions, em 2026-12-11. Em cada disputa, 50 threads começam juntas, uma por
pedido. Houve uma disputa de aquecimento por versão, descartada, e depois 7 disputas alternando as versões. A
versão com transação refaz a transação quando recebe `TransientTransactionError`, depois de uma pausa aleatória de
1 a 5 ms. Nas duas versões, o teste confere que foi vendido exatamente o estoque.

| Cenário | Versão | Mediana | Mín. – máx. | Transações refeitas |
|---|---|---|---|---|
| 50 pedidos × 1 unidade, 10 em estoque | Compensação | 76 ms | 60 – 107 ms | — |
| 50 pedidos × 1 unidade, 10 em estoque | Transação | 142 ms | 114 – 185 ms | 93 por disputa (~1,9 por pedido) |
| 50 pedidos × 3 produtos, 100 em estoque | Compensação | 81 ms | 62 – 110 ms | — |
| 50 pedidos × 3 produtos, 100 em estoque | Transação | 683 ms | 564 – 840 ms | 850 por disputa (~17 por pedido) |

O runner é uma máquina compartilhada, então o valor absoluto dos tempos varia de uma execução para outra. O que
vale é a relação entre as versões, medidas lado a lado: a transação levou cerca de 1,9 vez o tempo no primeiro
cenário e cerca de 8,4 vezes no segundo.

**Por que a diferença.** Na compensação, cada item é uma atualização condicional num documento só. O MongoDB
serializa escritas no mesmo documento: quem chega depois espera alguns microssegundos e vê o valor novo, sem
abortar nada. Na transação, a escrita fica pendente até o *commit*. Outra transação que tente escrever no mesmo
documento nesse intervalo é abortada e começa de novo. Com três produtos por pedido, cada transação segura três
documentos por mais tempo e cruza com mais transações. Por isso o número de transações refeitas cresce muito
mais que o número de pedidos.

A pausa entre tentativas também pesa no tempo da transação. Sem ela, as transações abortadas voltam todas juntas
e entram em conflito de novo. Qualquer estratégia de retry teria esse custo de alguma forma.

## Por que compensação

1. **Disputa é o caso normal do estoque.** Muitos pedidos querendo o mesmo produto popular é exatamente o cenário
   em que a transação mais perde, como mostra a tabela.
2. **A transação não elimina as rotinas.** O pagamento conversa com um gateway externo, que nenhuma transação do
   banco alcança. As reconciliações do passo 15 continuam necessárias. A transação só eliminaria a rotina do
   passo 16.2.
3. **Infraestrutura.** A transação exige replica set em todo ambiente: Compose, homologação e produção.
4. **Fronteira entre módulos.** Com transação disponível, a tentação é abrir uma só que cruze Ordering, Inventory
   e Payment. Isso acopla os módulos (ver ADR-0001) e atrapalha a Fase 4 (eventos com *outbox*), em que cada
   módulo grava só os próprios dados e avisa os outros por evento.
5. **Um só padrão.** O projeto inteiro já usa "uma atualização atômica por documento + idempotência +
   reconciliação". Uma segunda forma de garantir consistência só na reserva tornaria o código mais difícil de
   entender.

## Alternativas consideradas

- **Transação multidocumento em produção:** desfaz uma queda na hora e remove o status `RESERVING`. Rejeitada
  pelos números acima e pelos pontos 2 a 4.
- **As duas versões atrás de uma flag:** dobra o código a manter e a testar, sem ganho para quem usa o sistema.
- **Comparar só no texto, sem experimento:** mais rápido, mas a ADR ficaria sem evidência. O custo do
  `WriteConflict` é fácil de subestimar sem medir.

## Consequências

- **Positivas:** a reserva escala com a disputa sem retry; não há replica set para operar; cada módulo continua
  dono das próprias gravações.
- **Negativas / custos:**
  - uma queda no meio da reserva deixa estoque preso por até ~6 minutos (5 de espera e até 1 até a próxima
    execução da rotina);
  - existe o campo `holds`, que cresce com as reservas ativas de cada produto (~50 bytes cada);
  - há quatro rotinas de reconciliação para manter e monitorar;
  - fica um limite conhecido: os `holds` são por pedido, não por tentativa. Uma requisição parada há mais de
    5 minutos que acorde no exato momento em que o mesmo pedido é repetido (mesma `Idempotency-Key`) pode
    devolver unidades que a repetição acabou de segurar. Fechar esse caso exige registrar a tentativa no `holds`.
- **Testes:** o MongoDB compartilhado pelos testes é standalone, como o do Compose. O Testcontainers 2 só sobe
  replica set quando pedido com `withReplicaSet()`. Só o experimento sobe um replica set próprio (propriedade
  `tests.shared-mongodb=false`). Ele roda no CI a cada build e falha se uma das versões vender estoque a mais
  ou a menos.

## Como ligar o replica set no Compose, se um dia for preciso

Os dados do volume atual continuam válidos: um standalone vira replica set de um nó reiniciando com `--replSet` e
rodando `rs.initiate` uma vez.

```yaml
  mongodb:
    image: mongo:6.0
    command: ["--replSet", "rs0", "--bind_ip_all"]
    healthcheck:
      # inicia o replica set na primeira vez; depois só confere que ele responde
      test: ["CMD", "mongosh", "--quiet", "--eval",
             "try { rs.status().ok } catch (e) { rs.initiate({_id: 'rs0', members: [{_id: 0, host: 'mongodb:27017'}]}).ok }"]
      interval: 10s
      timeout: 5s
      retries: 5
```

A aplicação passa a usar `MONGODB_URI: mongodb://mongodb:27017/order-registration?replicaSet=rs0`. Ferramentas
na máquina local (fora da rede do Compose) não resolvem o nome `mongodb`. Elas conectam com
`mongodb://localhost:27017/?directConnection=true`.

Para usar transações no código: registrar um `MongoTransactionManager` e refazer a transação quando a exceção
trouxer o rótulo `TransientTransactionError`, como faz `TransactionalStockReservation`.
