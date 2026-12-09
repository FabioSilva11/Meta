# CHANGELOG — Meta 1.2

Data: 2026-12-08. Base: commit inicial (v1.1, versionCode 2).
Versão nova: 1.2, versionCode 3, banco de dados versão 2.

## Testes rodados aqui

- `sh test.sh` (ou o equivalente manual): **129 verificações passaram**
  - `RulesTest`: 102 — valores, nomes, parcelas, saldo, datas, vencimento.
  - `SummaryTest`: 27 — ordenação, saldo disponível, totais, vencimento.
- Build completo do APK (aapt2 + d8 + zipalign + apksigner):
  **ok em 2026-12-08** — `Meta.apk` (41 KB, assinatura de debug,
  verificada v2/v3), compilado com Android SDK Platform 34 e
  Build Tools 34.0.0. Um erro de compilação nas opções novas
  (`today` declarado duas vezes em `home()`) foi corrigido e o
  build passou. Não foi testado em aparelho/emulador — ver
  `TESTES.md`.

## O que era ambíguo e foi resolvido

1. **Ponto no valor:** `1.234` era R$ 1.234,00 e `19.19` era R$ 19,19,
   sem nenhuma explicação. Agora a regra está escrita no `Rules.java`
   e no README, e há testes para os dois casos — e o formato
   americano `1,234.56` é rejeitado de propósito.
2. **`r$` minúsculo** era rejeitado. Agora `R$`/`r$` são aceitos.
3. **“Vence em …” para data passada:** o detalhe dizia “Vence em”
   mesmo com a parcela vencida. Agora mostra “Vencida há X dias”,
   “Vence hoje” ou “Vence amanhã”, com selo vermelho/âmbar.
4. **Nome vazio vs. nome longo:** a mesma mensagem servia para os
   dois. Agora são mensagens diferentes.
5. **Data de fatura quitada:** o formulário mostrava uma data depois
   da última parcela. Agora o campo fica desativado e não é exigido.
6. **Data aceita até o ano 9899:** sem sentido para um vencimento.
   Agora o limite é 2100.
7. **Saldo disponível no detalhe:** subtraía faturas anteriores sem
   pular as quitadas, contando com a ordenação. Agora a regra vive
   em `Summary.availableFor`, é explícita e tem teste.
8. **Atualização do banco quebrava o app:** `onUpgrade` jogava
   exceção. Agora a migração 1 → 2 adiciona `movement.bill_id`.

## O que faltava e foi adicionado

- **Menu ⋮ com mais opções:** buscar fatura por nome, ordenar por
  vencimento / valor / nome, mostrar só pendentes / só vencidas /
  só vencem hoje / todas (com “limpar” na lista).
- **Quitar fatura de uma vez** (com confirmação e checagem de saldo;
  registra um único movimento “Fatura quitada”).
- **Duplicar fatura** (cópia com 0 pagas, para parcelamentos parecidos).
- **Ver pagamentos desta fatura** (histórico só daquela fatura).
- **Excluir fatura** (com confirmação; histórico mantido).
- **Desfazer último pagamento** (com confirmação; devolve o valor
  exato pago, registra estorno, não apaga o pagamento original).
- **Excluir depósito/retirada no histórico** (com confirmação;
  bloqueada se o saldo ficaria negativo; pagamento não se exclui
  por aqui — desfaz-se na fatura).
- **Totais na tela inicial:** ainda falta pagar, já pago em parcelas,
  quantas vencidas / vencem hoje / pendentes.
- **Totais no histórico:** entradas e saídas do período.
- **Última parcela e total do parcelamento** no detalhe.
- **Exportar resumo** (menu ⋮ → texto para compartilhar).
- **Acessibilidade:** cartões de fatura com descrição para TalkBack.
- **Build no Linux/macOS** (`build.sh`) e **testes sem SDK**
  (`test.sh`), além deste README e do roteiro manual `TESTES.md`.

## Próximos passos (não feitos nesta revisão)

- Lembrete/notificação de vencimento.
- Backup/exportação em arquivo (CSV) e importação.
- Categorias, gráficos e modo escuro.
- Testes automatizados de `Ledger` e de telas (precisam de
  emulador/aparelho — ver `TESTES.md`).
