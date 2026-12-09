# Meta — seu saldo e suas parcelas

App Android (Java, sem Gradle, sem bibliotecas externas) para controlar
dinheiro em mãos e faturas parceladas. Uma tela inicial com saldo,
próximas parcelas e totais; detalhe por fatura; histórico de entradas
e saídas; e pagamento de parcela com confirmação.

Versão 1.2 — o que mudou nesta revisão, ver `CHANGELOG.md`.

## O que o app faz

- **Saldo em dinheiro:** adicionar e retirar dinheiro, com o saldo
  sempre em centavos (sem erro de arredondamento).
- **Faturas parceladas:** nome, valor da parcela, total de parcelas,
  parcelas já pagas e próximo vencimento. O vencimento seguinte é
  sempre a data informada + meses inteiros (31/01 → 28/02 → 31/03).
- **Tela inicial:** saldo, quanto ainda falta pagar, quanto já foi
  pago em parcelas, quantas faturas estão vencidas ou vencem hoje,
  e a lista ordenada — pendentes por vencimento, quitadas por último.
- **Status de vencimento:** “Vencida há X dias”, “Vence hoje”,
  “Vence amanhã”, “Vence em X dias”, “Saldo suficiente” ou
  “Faltam R$ X” para a próxima parcela, considerando as faturas
  anteriores na ordem de vencimento.
- **Pagar parcela:** tela de confirmação com o saldo após o pagamento.
  Só permite pagar se o saldo cobre a parcela. Depois de pagar, dá
  para **desfazer** o pagamento — o valor volta e o pagamento
  original continua no histórico, com um estorno registrado.
- **Editar e excluir fatura:** editar nome, valor, total, pagas e
  vencimento. Excluir remove só a fatura; o histórico de pagamentos
  é mantido, porque o dinheiro já entrou/saiu de verdade.
- **Histórico:** entradas e saídas por dia, com totais de entradas
  e saídas. Dá para excluir um depósito ou uma retirada (não um
  pagamento — pagamento se desfaz na fatura). A exclusão é bloqueada
  se o saldo ficaria negativo.
- **Tela inicial com opções:** buscar fatura por nome, ordenar por
  vencimento / valor / nome, e filtrar só pendentes, só vencidas,
  só vencem hoje ou todas.
- **No detalhe da fatura:** editar, duplicar, ver só os pagamentos
  daquela fatura, quitar tudo de uma vez, desfazer o último
  pagamento e excluir a fatura.

## O que o app NÃO faz (de propósito)

- Não é banco, não move dinheiro de verdade e não tem login, senha,
  nuvem ou sincronização. Os dados ficam só no aparelho, no banco
  SQLite `meta.db`. Não há backup automático.
- Não envia lembretes/notificações de vencimento. O status de
  vencimento aparece na tela; se quiser lembrete, é um próximo passo.
- Não tem categorias, gráficos nem modo escuro.
  Estão listados como próximos passos em `CHANGELOG.md`.

## Regras de valores e datas (sem ambiguidade)

- **Dinheiro:** entrada brasileira. Ponto com exatamente 3 dígitos
  é milhar (`1.234` = R$ 1.234,00; `1.234,56` = R$ 1.234,56).
  Ponto ou vírgula com 1–2 dígitos é decimal (`19,19` e `19.19` =
  R$ 19,19 — o ponto é aceito porque muitos teclados devolvem
  ponto). Formato americano `1,234.56` é rejeitado. `R$`/`r$`
  no início é opcional. Mínimo R$ 0,01, máximo R$ 999.999.999,99.
- **Data:** `DD/MM/AAAA`, ano 1900–2100, dia real no calendário
  (31/02 e 29/02 em ano não bissexto são inválidos). A data é
  escolhida no seletor de data, não digitada.
- **Nome da fatura:** obrigatório, até 80 caracteres. Vazio e
  longo demais têm mensagens diferentes.
- **Parcelas:** total de 1 a 1200; pagas de 0 até o total. Se todas
  já estão pagas, o vencimento não é exigido.
- **Saldo:** retirar ou pagar acima do saldo é bloqueado com
  “Saldo insuficiente.”.

## Rodar os testes (sem Android SDK)

```sh
sh test.sh
```

São 129 verificações puras em Java (valores, nomes, parcelas,
saldo, datas, vencimento, ordenação e totais). Elas rodam na JVM
comum, sem emulador. Se uma falhar, o programa aborta dizendo o
que era esperado.

O `Ledger` (SQLite) e as telas não têm teste automatizado aqui:
eles precisam do Android. O roteiro manual está em `TESTES.md` —
rode-o no aparelho/emulador antes de considerar o app pronto.

## Montar o APK

Precisa do Android SDK com Platform 34 e Build Tools 34.0.0.

Linux/macOS:

```sh
export ANDROID_SDK_ROOT=$HOME/Android/sdk
sh build.sh
# saída: Meta.apk (assinado com chave de debug)
```

Windows (PowerShell):

```powershell
.\build.ps1
# saída: Meta.apk (assinado com chave de debug)
```

O `build.sh` roda os testes puros antes de montar o APK.

## Banco de dados

`meta.db`, versão 2. A migração 1 → 2 só adiciona `movement.bill_id`,
que liga um pagamento à fatura. Faturas e movimentos nunca são
apagados juntos: excluir fatura mantém o histórico.

## Estrutura

```
AndroidManifest.xml
build.ps1 / build.sh   — montagem do APK (Windows / Linux-macOS)
test.sh                — testes puros, sem Android SDK
res/                   — ícone e tema
src/br/com/meta/
  MainActivity.java    — todas as telas (interface programática)
  Ledger.java          — SQLite: faturas, saldo, pagamentos
  Rules.java           — regras puras (valores, datas, vencimento)
  Summary.java         — lógica pura da tela inicial (totais, saldo disponível)
tests/
  RulesTest.java       — 102 verificações
  SummaryTest.java     — 27 verificações
README.md / CHANGELOG.md / TESTES.md
```
