package br.com.meta;
import java.time.LocalDate;

/**
 * Testes das regras puras. Rodam na JVM comum, sem Android:
 *   javac -d build/test src/br/com/meta/Rules.java tests/RulesTest.java
 *   java -cp build/test br.com.meta.RulesTest
 *
 * Cada verificação conta. Se uma falhar, o programa aborta com
 * AssertionError dizendo o que era esperado e o que veio.
 */
public final class RulesTest {
    private static int checks;

    static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    static void invalid(Runnable action) {
        checks++;
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Entrada inválida foi aceita");
    }
    static void invalidMessage(String expected, Runnable action) {
        checks++;
        try { action.run(); } catch (IllegalArgumentException e) {
            if (!expected.equals(e.getMessage())) {
                throw new AssertionError("mensagem '" + e.getMessage() + "' != '" + expected + "'");
            }
            return;
        }
        throw new AssertionError("Entrada inválida foi aceita");
    }

    public static void main(String[] args) {
        // --- dinheiro: formato brasileiro, ponto ambíguo resolvido ---
        equal(1919L, Rules.money("19,19"));
        equal(1919L, Rules.money("19.19"));
        equal(1919L, Rules.money("R$ 19,19"));
        equal(1919L, Rules.money("r$ 19,19"));
        equal(1919L, Rules.money("R$19,19"));
        equal(1919L, Rules.money(" 19,19 "));
        equal(1910L, Rules.money("19,1"));
        equal(1900L, Rules.money("19"));
        equal(1L, Rules.money("0,01"));
        equal(10L, Rules.money("00,10"));
        equal(123400L, Rules.money("1.234"));
        equal(100000L, Rules.money("1.000"));
        equal(123456L, Rules.money("R$ 1.234,56"));
        equal(100000L, Rules.money("1.000,00"));
        equal(123456789L, Rules.money("1.234.567,89"));
        equal(99999999999L, Rules.money("999.999.999,99"));
        equal(99999999999L, Rules.money("999999999,99"));
        // formato americano é rejeitado de propósito
        invalid(() -> Rules.money("1,234.56"));
        invalid(() -> Rules.money("19,190"));
        invalid(() -> Rules.money("-10"));
        invalid(() -> Rules.money("0"));
        invalid(() -> Rules.money("0,00"));
        invalid(() -> Rules.money("9999999999"));
        invalid(() -> Rules.money("1000000000"));
        invalid(() -> Rules.money("1.2.34"));
        invalid(() -> Rules.money(""));
        invalid(() -> Rules.money("19,"));
        invalid(() -> Rules.money("19."));
        invalid(() -> Rules.money(".19"));
        invalid(() -> Rules.money(",19"));
        invalid(() -> Rules.money("1 234,56"));
        invalid(() -> Rules.money(null));

        // --- nome da fatura: vazio e longo têm mensagens diferentes ---
        equal("Farmácia", Rules.name("  Farmácia  "));
        invalidMessage("Informe um nome para a fatura.", () -> Rules.name(""));
        invalidMessage("Informe um nome para a fatura.", () -> Rules.name("   "));
        invalidMessage("Informe um nome para a fatura.", () -> Rules.name(null));
        invalidMessage("O nome pode ter no máximo 80 caracteres.", () -> Rules.name("x".repeat(81)));
        equal("x".repeat(80), Rules.name("x".repeat(80)));

        // --- contagem de parcelas ---
        equal(0, Rules.count("0", 0, 12));
        equal(12, Rules.count(" 12 ", 0, 12));
        equal(12, Rules.count("012", 0, 12));
        equal(1200, Rules.count("1200", 1, 1200));
        invalid(() -> Rules.count("13", 0, 12));
        invalid(() -> Rules.count("1201", 1, 1200));
        invalid(() -> Rules.count("-1", 0, 12));
        invalid(() -> Rules.count("1.5", 0, 12));
        invalid(() -> Rules.count("", 0, 12));
        invalid(() -> Rules.count(null, 0, 12));

        // --- datas: dia real, ano 1900..2100, formato DD/MM/AAAA ---
        equal(LocalDate.of(2028, 2, 29), Rules.date("29/02/2028"));
        equal(LocalDate.of(1900, 1, 1), Rules.date("01/01/1900"));
        equal(LocalDate.of(2100, 12, 31), Rules.date("31/12/2100"));
        invalid(() -> Rules.date("31/02/2026"));
        invalid(() -> Rules.date("29/02/2027"));
        invalid(() -> Rules.date("01/01/2101"));
        invalid(() -> Rules.date("01/01/1899"));
        invalid(() -> Rules.date("2026-08-15"));
        invalid(() -> Rules.date("15-08-2026"));
        invalid(() -> Rules.date("1/1/2026"));
        invalid(() -> Rules.date("01/01/26"));
        invalid(() -> Rules.date(""));
        invalid(() -> Rules.date(null));

        // --- vencimento: soma meses ao primeiro vencimento, não encadeia ---
        equal(LocalDate.of(2026, 2, 28), Rules.due(LocalDate.of(2026, 1, 31), 1));
        equal(LocalDate.of(2026, 3, 31), Rules.due(LocalDate.of(2026, 1, 31), 2));
        equal(LocalDate.of(2027, 1, 31), Rules.due(LocalDate.of(2026, 1, 31), 12));
        equal(LocalDate.of(2029, 2, 28), Rules.due(LocalDate.of(2028, 2, 29), 12));
        equal(LocalDate.of(2026, 3, 31), Rules.lastDue(LocalDate.of(2026, 1, 31), 3, 0));
        equal(LocalDate.of(2026, 2, 28), Rules.lastDue(LocalDate.of(2026, 1, 31), 3, 1));
        invalid(() -> Rules.lastDue(LocalDate.of(2026, 1, 31), 3, 3));

        // --- parcelas e saldo ---
        equal(17271L, Rules.outstanding(1919, 12, 3));
        equal(23028L, Rules.outstanding(1919, 12, 0));
        equal(0L, Rules.outstanding(1919, 12, 12));
        equal(23028L, Rules.totalAmount(1919, 12));
        equal(5757L, Rules.paidAmount(1919, 3));
        equal(0L, Rules.paidAmount(1919, 0));
        equal(1081L, Rules.debit(3000, 1919));
        equal(0L, Rules.debit(100, 100));
        equal(1419L, Rules.shortfall(1081, 2500));
        equal(0L, Rules.shortfall(3000, 1919));
        equal(0L, Rules.shortfall(0, 0));
        invalid(() -> Rules.debit(100, 101));
        invalid(() -> Rules.debit(100, 0));
        invalid(() -> Rules.outstanding(100, 3, 4));
        invalid(() -> Rules.outstanding(0, 3, 0));
        invalid(() -> Rules.outstanding(100, 0, 0));
        invalid(() -> Rules.outstanding(100, 1201, 0));

        // --- status de vencimento, sempre em relação a "hoje" ---
        LocalDate today = LocalDate.of(2026, 8, 15);
        equal(-2L, Rules.daysUntil(LocalDate.of(2026, 8, 13), today));
        equal(0L, Rules.daysUntil(today, today));
        equal(3L, Rules.daysUntil(LocalDate.of(2026, 8, 18), today));
        equal(true, Rules.isOverdue(LocalDate.of(2026, 8, 14), today));
        equal(false, Rules.isOverdue(today, today));
        equal(Rules.DueStatus.OVERDUE, Rules.status(LocalDate.of(2026, 8, 13), today, false));
        equal(Rules.DueStatus.DUE_TODAY, Rules.status(today, today, false));
        equal(Rules.DueStatus.DUE_SOON, Rules.status(LocalDate.of(2026, 8, 18), today, false));
        equal(Rules.DueStatus.DUE_SOON, Rules.status(LocalDate.of(2026, 8, 22), today, false));
        equal(Rules.DueStatus.UPCOMING, Rules.status(LocalDate.of(2026, 8, 23), today, false));
        equal(Rules.DueStatus.PAID, Rules.status(LocalDate.of(2026, 8, 13), today, true));
        equal("Vencida há 2 dias", Rules.dueLabel(LocalDate.of(2026, 8, 13), today));
        equal("Vencida há 1 dia", Rules.dueLabel(LocalDate.of(2026, 8, 14), today));
        equal("Vence hoje", Rules.dueLabel(today, today));
        equal("Vence amanhã", Rules.dueLabel(LocalDate.of(2026, 8, 16), today));
        equal("Vence em 3 dias", Rules.dueLabel(LocalDate.of(2026, 8, 18), today));
        equal("Quitada", Rules.dueLabel(LocalDate.of(2026, 8, 13), today, true));

        System.out.println(checks + " verificações de valores, nomes, parcelas, saldo, datas e vencimentos passaram.");
    }
}
