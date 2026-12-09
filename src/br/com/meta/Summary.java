package br.com.meta;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lógica pura da tela inicial e do detalhe, sem Android.
 *
 * Antes essa lógica vivia espalhada no MainActivity e tinha um defeito
 * frágil: o detalhe subtraía o valor de faturas anteriores sem pular
 * as quitadas, contando com a ordenação para isso nunca acontecer.
 * Aqui a regra é explícita e testável: só faturas pendentes consomem
 * o saldo, na ordem de vencimento.
 *
 * Um {@link BillView} é um retrato imutável de uma fatura no momento
 * da consulta: id, nome, valor da parcela, total, pagas e próximo
 * vencimento. {@code due} é a data do próximo vencimento pendente;
 * para fatura quitada, é a data que seria o próximo vencimento
 * (não usada para ordenar pagamento).
 */
final class Summary {

    static final class BillView {
        final long id;
        final long amount;
        final String name;
        final int total;
        final int paid;
        final LocalDate due;

        BillView(long id, String name, long amount, int total, int paid, LocalDate due) {
            this.id = id;
            this.name = name;
            this.amount = amount;
            this.total = total;
            this.paid = paid;
            this.due = due;
        }

        boolean complete() { return paid == total; }

        long outstanding() { return Rules.outstanding(amount, total, paid); }

        long paidTotal() { return Rules.paidAmount(amount, paid); }
    }

    static final class Totals {
        final long outstanding;
        final long paidTotal;
        final long pendingCount;
        final long overdueCount;
        final long dueTodayCount;

        Totals(long outstanding, long paidTotal, long pendingCount, long overdueCount, long dueTodayCount) {
            this.outstanding = outstanding;
            this.paidTotal = paidTotal;
            this.pendingCount = pendingCount;
            this.overdueCount = overdueCount;
            this.dueTodayCount = dueTodayCount;
        }
    }

    private Summary() { }

    /** Pendentes primeiro (por vencimento, depois por id), quitadas por último. */
    static List<BillView> sort(List<BillView> bills) {
        List<BillView> items = new ArrayList<>(bills);
        items.sort(Comparator.comparing(BillView::complete)
                .thenComparing(b -> b.due).thenComparingLong(b -> b.id));
        return items;
    }

    static BillView firstPending(List<BillView> sorted) {
        for (BillView bill : sorted) {
            if (!bill.complete()) return bill;
        }
        return null;
    }

    /**
     * Saldo que sobra para {@code billId} depois que as parcelas das
     * faturas pendentes anteriores (na ordem de vencimento) são reservadas.
     * Faturas quitadas nunca consomem saldo.
     */
    static long availableFor(List<BillView> sorted, long balance, long billId) {
        long available = balance;
        for (BillView bill : sorted) {
            if (bill.id == billId) break;
            if (!bill.complete()) available = Math.max(0, available - bill.amount);
        }
        return available;
    }

    /** Quanto falta para pagar {@code billId}, considerando as anteriores. */
    static long shortfallFor(List<BillView> sorted, long balance, BillView target) {
        return Rules.shortfall(availableFor(sorted, balance, target.id), target.amount);
    }

    static Totals totals(List<BillView> bills, LocalDate today) {
        long outstanding = 0;
        long paidTotal = 0;
        long pending = 0;
        long overdue = 0;
        long dueToday = 0;
        for (BillView bill : bills) {
            outstanding += bill.outstanding();
            paidTotal += bill.paidTotal();
            if (!bill.complete()) {
                pending++;
                if (Rules.isOverdue(bill.due, today)) overdue++;
                else if (Rules.daysUntil(bill.due, today) == 0) dueToday++;
            }
        }
        return new Totals(outstanding, paidTotal, pending, overdue, dueToday);
    }

    /** Soma das próximas parcelas que vencem até {@code days} dias (inclui vencidas). */
    static long dueWithin(List<BillView> bills, LocalDate today, int days) {
        long sum = 0;
        for (BillView bill : bills) {
            if (!bill.complete() && Rules.daysUntil(bill.due, today) <= days) sum += bill.amount;
        }
        return sum;
    }
}
