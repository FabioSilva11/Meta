package br.com.meta;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;

/**
 * Regras puras do Meta, sem nenhuma dependência do Android.
 *
 * Tudo aqui pode (e deve) ser testado na JVM comum, sem emulador.
 *
 * <h2>Valores em dinheiro</h2>
 * O Meta guarda valores em centavos (long) para não perder precisão.
 * A entrada é brasileira, e a regra é explícita para acabar com a
 * ambiguidade do ponto:
 * <ul>
 *   <li>Ponto seguido de exatamente 3 dígitos é separador de milhar:
 *       {@code "1.234"} = R$ 1.234,00 e {@code "1.234,56"} = R$ 1.234,56.</li>
 *   <li>Ponto ou vírgula seguido de 1 ou 2 dígitos é separador decimal:
 *       {@code "19,19"} e {@code "19.19"} = R$ 19,19. O ponto como decimal
 *       é aceito porque muitos teclados devolvem ponto em vez de vírgula.</li>
 *   <li>Formato americano {@code "1,234.56"} é rejeitado, justamente para
 *       não confundir milhar com decimal.</li>
 *   <li>{@code "R$"} / {@code "r$"} no início é opcional, com ou sem espaço.</li>
 *   <li>Valor mínimo: R$ 0,01. Valor máximo: R$ 999.999.999,99.</li>
 * </ul>
 *
 * <h2>Datas e vencimentos</h2>
 * Data de entrada: {@code DD/MM/AAAA}, ano entre 1900 e 2100, dia real
 * no calendário (31/02 e 29/02 em ano não bissexto são inválidos).
 * O vencimento da próxima parcela é sempre calculado a partir da data
 * do primeiro vencimento pendente somando meses inteiros, e não
 * encadeando mês a mês. Por isso 31/01 + 1 mês = 28/02 e
 * 31/01 + 2 meses = 31/03 (e não 28/03).
 *
 * <h2>Status de vencimento</h2>
 * {@link #dueLabel(LocalDate, LocalDate)} e {@link #status(LocalDate, LocalDate, boolean)}
 * usam sempre a data de hoje informada por quem chama, para que o
 * resultado seja testável e não dependa do relógio do aparelho.
 */
final class Rules {
    private static final long MAX_AMOUNT = 99_999_999_999L;
    static final int MAX_INSTALLMENTS = 1200;
    /** Último ano aceito para uma data digitada. 2100 cobre qualquer parcelamento. */
    static final int MAX_YEAR = 2100;
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    /** Situação de uma parcela em relação a hoje. */
    enum DueStatus { PAID, OVERDUE, DUE_TODAY, DUE_SOON, UPCOMING }

    private Rules() { }

    static long money(String input) {
        if (input == null) throw new IllegalArgumentException("Digite um valor positivo com até duas casas decimais.");
        String value = input.trim().replaceFirst("(?i)^R\\$\\s*", "");
        String message = "Digite um valor positivo com até duas casas decimais.";
        if (value.length() > 20) throw new IllegalArgumentException(message);
        if (value.matches("[0-9]{1,3}(\\.[0-9]{3})+(,[0-9]{1,2})?")) {
            value = value.replace(".", "");
        } else if (!value.matches("[0-9]{1,9}([,.][0-9]{1,2})?")) {
            throw new IllegalArgumentException(message);
        }
        String[] parts = value.replace(',', '.').split("\\.");
        if (parts[0].length() > 9) throw new IllegalArgumentException(message);
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length == 2) cents += Integer.parseInt(parts[1]) * (parts[1].length() == 1 ? 10 : 1);
        if (cents < 1 || cents > MAX_AMOUNT) throw new IllegalArgumentException(message);
        return cents;
    }

    /** Valida o nome de uma fatura. Mensagens diferentes para vazio e para longo demais. */
    static String name(String input) {
        String result = input == null ? "" : input.trim();
        if (result.isEmpty()) throw new IllegalArgumentException("Informe um nome para a fatura.");
        if (result.length() > 80) throw new IllegalArgumentException("O nome pode ter no máximo 80 caracteres.");
        return result;
    }

    static int count(String input, int min, int max) {
        String value = input == null ? "" : input.trim();
        if (value.matches("[0-9]{1,4}")) {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        }
        throw new IllegalArgumentException("Digite um número inteiro de " + min + " a " + max + ".");
    }

    static LocalDate date(String input) {
        try {
            LocalDate result = LocalDate.parse(input == null ? "" : input.trim(), DATE);
            if (result.getYear() >= 1900 && result.getYear() <= MAX_YEAR) return result;
        } catch (java.time.DateTimeException ignored) { }
        throw new IllegalArgumentException("Informe uma data válida no formato DD/MM/AAAA.");
    }

    static LocalDate due(LocalDate firstPending, int installmentsSinceRegistration) {
        return firstPending.plusMonths(installmentsSinceRegistration);
    }

    /** Data da última parcela de um parcelamento. Só faz sentido quando ainda há parcelas. */
    static LocalDate lastDue(LocalDate firstPending, int total, int initialPaid) {
        if (total < 1 || initialPaid < 0 || initialPaid >= total) {
            throw new IllegalArgumentException("Parcelamento inválido.");
        }
        return firstPending.plusMonths(total - initialPaid - 1);
    }

    static long outstanding(long amount, int total, int paid) {
        if (amount <= 0 || amount > MAX_AMOUNT || total < 1 || total > MAX_INSTALLMENTS
                || paid < 0 || paid > total) throw new IllegalArgumentException("Parcelamento inválido.");
        return amount * (total - paid);
    }

    /** Valor total do parcelamento (todas as parcelas, pagas ou não). */
    static long totalAmount(long amount, int total) {
        return outstanding(amount, total, 0);
    }

    /** Quanto já foi pago em parcelas (amount x paid). */
    static long paidAmount(long amount, int paid) {
        if (amount <= 0 || amount > MAX_AMOUNT || paid < 0 || paid > MAX_INSTALLMENTS) {
            throw new IllegalArgumentException("Parcelamento inválido.");
        }
        return amount * paid;
    }

    static long shortfall(long available, long amount) {
        return Math.max(0, amount - available);
    }

    static long debit(long available, long amount) {
        if (amount <= 0 || amount > available) throw new IllegalArgumentException("Saldo insuficiente.");
        return available - amount;
    }

    /** Dias de hoje até o vencimento. Negativo = vencido há N dias. 0 = vence hoje. */
    static long daysUntil(LocalDate dueDate, LocalDate today) {
        return ChronoUnit.DAYS.between(today, dueDate);
    }

    static boolean isOverdue(LocalDate dueDate, LocalDate today) {
        return dueDate.isBefore(today);
    }

    static DueStatus status(LocalDate dueDate, LocalDate today, boolean complete) {
        if (complete) return DueStatus.PAID;
        long days = daysUntil(dueDate, today);
        if (days < 0) return DueStatus.OVERDUE;
        if (days == 0) return DueStatus.DUE_TODAY;
        if (days <= 7) return DueStatus.DUE_SOON;
        return DueStatus.UPCOMING;
    }

    /**
     * Texto em pt-BR para o vencimento, sempre em relação a {@code today}.
     * Ex.: "Vencida há 2 dias", "Vencida há 1 dia", "Vence hoje",
     * "Vence amanhã", "Vence em 3 dias", "Vence em 1 dia".
     * Para fatura quitada, devolve "Quitada".
     */
    static String dueLabel(LocalDate dueDate, LocalDate today, boolean complete) {
        if (complete) return "Quitada";
        long days = daysUntil(dueDate, today);
        if (days < 0) {
            long overdue = -days;
            return overdue == 1 ? "Vencida há 1 dia" : "Vencida há " + overdue + " dias";
        }
        if (days == 0) return "Vence hoje";
        if (days == 1) return "Vence amanhã";
        return "Vence em " + days + " dias";
    }

    /** Atalho para fatura pendente. */
    static String dueLabel(LocalDate dueDate, LocalDate today) {
        return dueLabel(dueDate, today, false);
    }
}
