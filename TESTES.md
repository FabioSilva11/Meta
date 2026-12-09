# TESTES.md — roteiro manual (aparelho ou emulador)

Os testes automatizados (`sh test.sh`, 129 verificações) cobrem as
regras puras. O que precisa do Android — banco, telas, navegação —
se testa com este roteiro. Marque cada item ao passar.

## Antes de começar

- Instale o `Meta.apk` gerado por `build.sh` / `build.ps1`.
- Comece com o app limpo (desinstale antes, para não misturar dados).

## 1. Tela inicial vazia

- [ ] Abre mostrando “Saldo em dinheiro R$ 0,00”, “Nenhuma parcela
      pendente.”, totais zerados e botão “+ Nova fatura”.
- [ ] Menu ⋮ tem “Saldo e histórico”, “Movimentar saldo” e
      “Exportar resumo”.

## 2. Saldo

- [ ] Adicionar R$ 100,00 → saldo R$ 100,00; histórico mostra
      “Dinheiro adicionado + R$ 100,00”.
- [ ] Retirar R$ 150,00 → bloqueado com “Saldo insuficiente.”.
- [ ] Retirar R$ 40,00 → saldo R$ 60,00.
- [ ] Adicionar “0” ou “-10” → rejeitado. Adicionar “19,19” e
      “19.19” → ambos somam R$ 19,19. Adicionar “1.234” → soma
      R$ 1.234,00. Adicionar “1,234.56” → rejeitado.

## 3. Criar fatura

- [ ] Nome vazio → “Informe um nome para a fatura.”. Nome com 81
      caracteres → “O nome pode ter no máximo 80 caracteres.”.
- [ ] Valor “0” → rejeitado. Total “0” ou “1201” → rejeitado.
      Pagas maior que o total → rejeitado.
- [ ] Data inválida (31/02/2026) → rejeitada. Vencimento no passado
      é aceito (vira “Vencida há X dias”, não erro).
- [ ] Criar “Farmácia”, R$ 19,19, 12 parcelas, 3 pagas, vencimento
      daqui a 5 dias → aparece na lista com “Vence em 5 dias”,
      “3 de 12 parcelas pagas” e “Saldo suficiente” ou “Faltam R$ X”.
- [ ] Criar fatura com vencimento ontem → selo “Vencida” vermelho.
- [ ] Criar fatura com vencimento hoje → selo “Vence hoje” âmbar.
- [ ] Criar fatura com todas as parcelas pagas → vai para
      “Faturas quitadas”, sem pedir vencimento, com selo “Quitada”.

## 4. Detalhe, pagar e desfazer

- [ ] Abrir a fatura → mostra próxima parcela, vencimento por
      extenso, “Restam N parcelas”, “R$ X para quitar”, última
      parcela e total do parcelamento.
- [ ] Pagar com saldo insuficiente → tela diz quanto falta e só
      oferece “Voltar à fatura”.
- [ ] Pagar com saldo suficiente → confirmação mostra o saldo após
      o pagamento; confirmar → “Parcela paga”, saldo e progresso
      atualizados, histórico com “Parcela paga · Farmácia”.
- [ ] Na tela “Parcela paga”, “Desfazer este pagamento” → o valor
      volta, a parcela volta a ficar pendente e o histórico ganha
      “Pagamento desfeito · Farmácia”.
- [ ] Pagar a última parcela → fatura vai para “Faturas quitadas”.

- [ ] Menu ⋮ → “Buscar fatura” → digitar “farm” → acha “Farmácia”;
      buscar um nome que não existe → “Nada encontrado.”.
- [ ] Menu ⋮ → ordenar por valor → maior parcela primeiro (quitadas
      por último); ordenar por nome → ordem alfabética; ordenar por
      vencimento → volta ao padrão.
- [ ] Menu ⋮ → “Mostrar: só vencidas” → só as vencidas; “só vencem
      hoje” → só as de hoje; “limpar” → volta a mostrar todas.
- [ ] No detalhe: “Duplicar fatura” → cria cópia com 0 pagas.
- [ ] No detalhe: “Quitar fatura” com saldo insuficiente → bloqueado
      mostrando quanto falta; com saldo → confirmação e fatura
      quitada com um único movimento no histórico.
- [ ] No detalhe: “Ver pagamentos desta fatura” → só os pagamentos
      e estornos daquela fatura.

## 5. Editar e excluir fatura

- [ ] Editar só o nome → vencimento original é mantido.
- [ ] Editar o valor → o total “para quitar” muda; o histórico
      antigo não muda (é trilha de auditoria).
- [ ] Editar uma fatura quitada → o campo de vencimento está
      desativado.
- [ ] Excluir fatura → pede confirmação, avisa que o histórico é
      mantido; confirmar → some da lista, pagamentos continuam
      no histórico.
- [ ] Voltar (botão do aparelho) nas telas de formulário, detalhe
      e confirmação volta para a tela anterior, sem salvar nada.

## 6. Histórico

- [ ] Mostra saldo, total de entradas e total de saídas, agrupado
      por dia, mais recentes primeiro.
- [ ] Tocar num depósito/retirada → confirmação de exclusão;
      excluir um depósito que deixaria o saldo negativo → bloqueado.
- [ ] Pagamento no histórico diz que se desfaz na fatura (não é
      clicável para excluir).

## 7. Exportar e girar a tela

- [ ] Menu ⋮ → “Exportar resumo” abre o compartilhamento com saldo,
      totais e faturas.
- [ ] Girar o aparelho em cada tela → nada some, nenhum campo perde
      o que foi digitado (o app segura a orientação).
- [ ] Voltar para a tela inicial depois de cada ação → valores
      batem com o histórico (saldo = entradas − saídas).

## 8. Atualização (migração v1 → v2)

- [ ] Instale a versão 1.1, crie uma fatura e pague uma parcela.
- [ ] Instale a 1.2 por cima, sem desinstalar → o app abre, os
      dados estão lá, e “Desfazer pagamento” de um pagamento antigo
      (v1) informa que não foi possível identificar o pagamento,
      sem quebrar nada.
