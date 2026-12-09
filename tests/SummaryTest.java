package br.com.meta;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Testes da lógica da tela inicial / detalhe, sem Android.
 * Cobre a regra que antes vivia no MainActivity e era frágil:
 * só faturas pendentes consomem o saldo, na ordem de vencimento,
 * e faturas quitadas nunca entram na conta — mesmo que apareçam
 * no meio da lista.
 */
public final class SummaryTest {
    private static int checks;

    static void equal(Object expected, Object actual) {
        checks++;
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }

    static Summary.BillView bill(long id, String name, long amount, int total, int paid, LocalDate due) {
        return new Summary.BillView(id, name, amount, total, paid, due);
    }

    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 8, 15);
        Summary.BillView farmacia = bill(1, "Farmácia", 1919, 12, 3, LocalDate.of(2026, 8, 20));
        Summary.BillView aluguel = bill(2, "Aluguel", 10000, 12, 0, LocalDate.of(2026, 8, 10));
        Summary.BillView quitada = bill(3, "TV", 5000, 10, 10, LocalDate.of(2026, 8, 1));
        Summary.BillView internet = bill(4, "Internet", 2500, 6, 5, LocalDate.of(2026, 8, 15));

        // --- ordenação: pendentes por vencimento, quitadas por último ---
        List<Summary.BillView> sorted = Summary.sort(Arrays.asList(farmacia, aluguel, quitada, internet));
        equal(2L, sorted.get(0).id); // Aluguel, vence 10/08 (vencida)
        equal(4L, sorted.get(1).id); // Internet, vence hoje
        equal(1L, sorted.get(2).id); // Farmácia, vence 20/08
        equal(3L, sorted.get(3).id); // TV quitada, por último
        equal(2L, Summary.firstPending(sorted).id);
        equal(null, Summary.firstPending(Arrays.asList(quitada)));

        // --- saldo disponível: só pendentes anteriores consomem ---
        // Saldo 15000. Para a Farmácia (3ª pendente): 15000 - 10000 (Aluguel) - 2500 (Internet) = 2500.
        equal(2500L, Summary.availableFor(sorted, 15000, 1));
        // Para o Aluguel (1ª pendente): saldo cheio.
        equal(15000L, Summary.availableFor(sorted, 15000, 2));
        // Para a Internet: 15000 - 10000 = 5000.
        equal(5000L, Summary.availableFor(sorted, 15000, 4));
        // Quitada no meio da lista não consome nada: ordem embaralhada de propósito.
        List<Summary.BillView> shuffled = Arrays.asList(quitada, farmacia, aluguel, internet);
        List<Summary.BillView> resorted = Summary.sort(shuffled);
        equal(2500L, Summary.availableFor(resorted, 15000, 1));

        // --- falta para pagar a próxima parcela ---
        equal(0L, Summary.shortfallFor(sorted, 15000, farmacia)); // 2500 >= 1919
        equal(0L, Summary.shortfallFor(sorted, 15000, aluguel));
        // Saldo 2000: Aluguel consome 10000 -> disponível 0 para Internet e Farmácia.
        equal(0L, Summary.availableFor(sorted, 2000, 4));
        equal(2500L, Summary.shortfallFor(sorted, 2000, internet));
        equal(1919L, Summary.shortfallFor(sorted, 2000, farmacia));

        // --- totais ---
        Summary.Totals totals = Summary.totals(Arrays.asList(farmacia, aluguel, quitada, internet), today);
        // A pagar: Farmácia 9x1919=17271 + Aluguel 12x10000=120000 + TV 0 + Internet 1x2500=2500
        equal(139771L, totals.outstanding);
        // Já pago: Farmácia 3x1919=5757 + Aluguel 0 + TV 10x5000=50000 + Internet 5x2500=12500
        equal(68257L, totals.paidTotal);
        equal(3L, totals.pendingCount);
        equal(1L, totals.overdueCount); // só o Aluguel
        equal(1L, totals.dueTodayCount); // só a Internet

        // --- soma do que vence em até N dias (inclui vencidas) ---
        equal(12500L, Summary.dueWithin(Arrays.asList(farmacia, aluguel, quitada, internet), today, 0));
        // até 7 dias: Aluguel (vencida) + Internet (hoje) + Farmácia (em 5 dias) = 14419
        equal(14419L, Summary.dueWithin(Arrays.asList(farmacia, aluguel, quitada, internet), today, 7));
        // lista vazia não quebra nada
        Summary.Totals empty = Summary.totals(Arrays.asList(), today);
        equal(0L, empty.outstanding);
        equal(0L, empty.paidTotal);
        equal(0L, empty.pendingCount);
        equal(null, Summary.firstPending(Arrays.asList()));
        equal(0L, Summary.dueWithin(Arrays.asList(), today, 7));

        System.out.println(checks + " verificações de ordenação, saldo disponível, totais e vencimentos passaram.");
    }
}
