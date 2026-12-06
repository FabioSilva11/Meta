package br.com.meta;
import java.time.LocalDate;

public final class RulesTest {
    static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    static void invalid(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Entrada inválida foi aceita");
    }
    public static void main(String[] args) {
        equal(1919L, Rules.money("19,19"));
        equal(123456L, Rules.money("R$ 1.234,56"));
        equal(1919L, Rules.money("19.19"));
        equal(17271L, Rules.outstanding(1919, 12, 3));
        equal(1081L, Rules.debit(3000, 1919));
        equal(1419L, Rules.shortfall(1081, 2500));
        equal(LocalDate.of(2026, 2, 28), Rules.due(LocalDate.of(2026, 1, 31), 1));
        equal(LocalDate.of(2026, 3, 31), Rules.due(LocalDate.of(2026, 1, 31), 2));
        equal(LocalDate.of(2028, 2, 29), Rules.date("29/02/2028"));
        equal(0, Rules.count("0", 0, 12));
        invalid(() -> Rules.count("13", 0, 12));
        invalid(() -> Rules.money("19,190"));
        invalid(() -> Rules.money("-10"));
        invalid(() -> Rules.money("0"));
        invalid(() -> Rules.money("9999999999"));
        invalid(() -> Rules.money("1.2.34"));
        invalid(() -> Rules.money(""));
        invalid(() -> Rules.date("31/02/2026"));
        invalid(() -> Rules.debit(100, 101));
        invalid(() -> Rules.outstanding(100, 3, 4));
        System.out.println("20 verificações de valores, parcelas, saldo e datas passaram.");
    }
}