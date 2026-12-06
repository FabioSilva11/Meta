package br.com.meta;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

final class Rules {
    private static final long MAX_AMOUNT = 99_999_999_999L;
    static final int MAX_INSTALLMENTS = 1200;
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    static long money(String input) {
        String value = input.trim().replaceFirst("^R\\$\\s*", "");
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

    static int count(String input, int min, int max) {
        String value = input.trim();
        if (value.matches("[0-9]{1,4}")) {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        }
        throw new IllegalArgumentException("Digite um número inteiro de " + min + " a " + max + ".");
    }

    static LocalDate date(String input) {
        try {
            LocalDate result = LocalDate.parse(input.trim(), DATE);
            if (result.getYear() >= 1900 && result.getYear() <= 9999 - MAX_INSTALLMENTS / 12) return result;
        } catch (java.time.DateTimeException ignored) { }
        throw new IllegalArgumentException("Informe uma data válida no formato DD/MM/AAAA.");
    }

    static LocalDate due(LocalDate firstPending, int installmentsSinceRegistration) {
        return firstPending.plusMonths(installmentsSinceRegistration);
    }

    static long outstanding(long amount, int total, int paid) {
        if (amount <= 0 || amount > MAX_AMOUNT || total < 1 || total > MAX_INSTALLMENTS
                || paid < 0 || paid > total) throw new IllegalArgumentException("Parcelamento inválido.");
        return amount * (total - paid);
    }

    static long shortfall(long available, long amount) {
        return Math.max(0, amount - available);
    }

    static long debit(long available, long amount) {
        if (amount <= 0 || amount > available) throw new IllegalArgumentException("Saldo insuficiente.");
        return available - amount;
    }
}