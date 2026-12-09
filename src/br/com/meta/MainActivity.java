package br.com.meta;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = 0xfff5f8fd, INK = 0xff14233c, MUTED = 0xff4c607b,
            BLUE = 0xff1755d1, ICE = 0xffeaf1ff, LINE = 0xffdce5f2, WHITE = Color.WHITE,
            GREEN = 0xff126141, MINT = 0xffe1f6eb, RED = 0xffa52e3e, ROSE = 0xfffce9ed,
            AMBER = 0xff8a5a00, AMBER_BG = 0xfffdf0d3;
    private static final Locale PT = new Locale("pt", "BR");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("dd MMM", PT);
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu", PT);
    private final NumberFormat currency = NumberFormat.getCurrencyInstance(PT);
    private Ledger ledger;
    private LinearLayout root, body;
    private Runnable backAction;
    /** 0 = por vencimento, 1 = por valor (maior primeiro), 2 = por nome. */
    private int sortMode;
    /** 0 = todas, 1 = só pendentes, 2 = só vencidas, 3 = só vencem hoje. */
    private int filterMode;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ledger = new Ledger(this);
        home();
    }

    @Override protected void onDestroy() {
        if (ledger != null) ledger.close();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (backAction != null) backAction.run();
        else super.onBackPressed();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String money(long cents) { return currency.format(BigDecimal.valueOf(cents, 2)); }
    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }
    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setBaselineAligned(false);
        return view;
    }
    private void pad(View view, int x, int y) { view.setPadding(dp(x), dp(y), dp(x), dp(y)); }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void clickable(View view, int bg, int radius, int border, Runnable action) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x221755d1),
                shape(bg, radius, border), shape(WHITE, radius, 0)));
        view.setOnClickListener(v -> action.run());
        view.setFocusable(true);
    }

    private TextView text(String label, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        return view;
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        parent.addView(child, p);
    }

    private Button button(String label, int color, int bg, Runnable action) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setText(label);
        view.setTextSize(14);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(color);
        view.setStateListAnimator(null);
        view.setMinimumHeight(dp(48));
        view.setMinHeight(dp(48));
        pad(view, 10, 4);
        clickable(view, bg, 14, 0, action);
        return view;
    }

    private void screen(Runnable back) {
        backAction = back;
        root = column();
        root.setBackgroundColor(BG);
        root.setFocusableInTouchMode(true);
        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setFillViewport(true);
        body = column();
        body.setPadding(dp(24), dp(14), dp(24), dp(14));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestFocus();
    }

    private void back(String label, Runnable action) {
        TextView view = text(label, 14, MUTED, false);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinimumHeight(dp(48));
        clickable(view, Color.TRANSPARENT, 8, 0, action);
        body.addView(view, new LinearLayout.LayoutParams(dp(80), -2));
    }

    private LinearLayout title(String label, String sub) {
        LinearLayout view = column();
        add(view, text(label, 30, INK, true), 0);
        if (sub != null) add(view, text(sub, 14, MUTED, false), 5);
        return view;
    }

    private void footer(View action) {
        LinearLayout view = column();
        view.setBackgroundColor(BG);
        view.setPadding(dp(24), dp(12), dp(24), dp(8));
        add(view, action, 0);
        root.addView(view, new LinearLayout.LayoutParams(-1, -2));
    }

    private void footer(String label, Runnable action) { footer(button(label, WHITE, BLUE, action)); }

    private LinearLayout card() {
        LinearLayout view = column();
        view.setBackground(shape(WHITE, 12, LINE));
        pad(view, 16, 8);
        return view;
    }

    private LinearLayout hero(String label, String amount, String sub) {
        LinearLayout view = column();
        view.setBackground(shape(BLUE, 14, 0));
        pad(view, 20, 12);
        add(view, text(label, 14, WHITE, false), 0);
        add(view, text(amount, 28, WHITE, true), 4);
        add(view, text(sub, 13, 0xffcfe0ff, false), 4);
        return view;
    }

    private LinearLayout pair(TextView left, TextView right) {
        LinearLayout view = row();
        view.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(10);
        right.setMaxWidth(dp(180));
        right.setGravity(Gravity.END);
        view.addView(right, p);
        return view;
    }

    private void badge(LinearLayout view, String label, boolean good) {
        TextView badge = text(label, 12, good ? GREEN : RED, true);
        badge.setBackground(shape(good ? MINT : ROSE, 9, 0));
        pad(badge, 9, 3);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(5);
        view.addView(badge, p);
    }

    private String progress(Ledger.Bill bill) { return bill.paid + " de " + bill.total + " parcelas pagas"; }

    private void badge(LinearLayout view, String label, int fg, int bg) {
        TextView badge = text(label, 12, fg, true);
        badge.setBackground(shape(bg, 9, 0));
        pad(badge, 9, 3);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(5);
        view.addView(badge, p);
    }

    /** Retrato das faturas para a lógica pura de Summary (sem Android). */
    private List<Summary.BillView> views(List<Ledger.Bill> bills) {
        List<Summary.BillView> items = new java.util.ArrayList<>();
        for (Ledger.Bill bill : bills) {
            items.add(new Summary.BillView(bill.id, bill.name, bill.amount, bill.total, bill.paid, bill.due()));
        }
        return Summary.sort(items);
    }

    private void shareSummary() {
        long balance = ledger.balance();
        List<Ledger.Bill> bills = ledger.bills();
        Summary.Totals totals = Summary.totals(views(bills), LocalDate.now());
        StringBuilder out = new StringBuilder("Meta — resumo\n");
        out.append("Saldo em dinheiro: ").append(money(balance)).append("\n");
        out.append("Ainda falta pagar: ").append(money(totals.outstanding)).append("\n");
        out.append("Já pago em parcelas: ").append(money(totals.paidTotal)).append("\n\n");
        for (Ledger.Bill bill : bills) {
            out.append("• ").append(bill.name).append(" — ").append(money(bill.amount))
                    .append(" por parcela, ").append(progress(bill));
            if (!bill.complete()) out.append(", ").append(Rules.dueLabel(bill.due(), LocalDate.now()));
            out.append("\n");
        }
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, out.toString());
        startActivity(Intent.createChooser(share, "Compartilhar resumo do Meta"));
    }

    private void home() {
        screen(null);
        LinearLayout heading = row();
        heading.addView(title("Meta", "Seu saldo e seus próximos pagamentos"),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView options = text("⋮", 24, INK, true);
        options.setGravity(Gravity.CENTER);
        options.setContentDescription("Mais opções");
        clickable(options, Color.TRANSPARENT, 12, 0, () -> {
            PopupMenu popup = new PopupMenu(this, options, Gravity.END);
            popup.getMenu().add(0, 1, 0, "Saldo e histórico");
            popup.getMenu().add(0, 2, 1, "Movimentar saldo");
            popup.getMenu().add(0, 3, 2, "Exportar resumo");
            popup.getMenu().add(0, 4, 3, "Buscar fatura");
            popup.getMenu().add(0, 5, 4, "Ordenar por vencimento");
            popup.getMenu().add(0, 6, 5, "Ordenar por valor");
            popup.getMenu().add(0, 7, 6, "Ordenar por nome");
            popup.getMenu().add(0, 8, 7, "Mostrar: todas");
            popup.getMenu().add(0, 9, 8, "Mostrar: só pendentes");
            popup.getMenu().add(0, 10, 9, "Mostrar: só vencidas");
            popup.getMenu().add(0, 11, 10, "Mostrar: só vencem hoje");
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == 1) history();
                else if (id == 2) wallet();
                else if (id == 3) shareSummary();
                else if (id == 4) searchBill();
                else if (id == 5) { sortMode = 0; home(); }
                else if (id == 6) { sortMode = 1; home(); }
                else if (id == 7) { sortMode = 2; home(); }
                else if (id == 8) { filterMode = 0; home(); }
                else if (id == 9) { filterMode = 1; home(); }
                else if (id == 10) { filterMode = 2; home(); }
                else if (id == 11) { filterMode = 3; home(); }
                return true;
            });
            popup.show();
        });
        heading.addView(options, new LinearLayout.LayoutParams(dp(48), dp(48)));
        add(body, heading, 0);

        long balance = ledger.balance();
        List<Ledger.Bill> bills = ledger.bills();
        // Filtro do menu ⋮ (os totais do cartão acima continuam globais).
        LocalDate now = LocalDate.now();
        if (filterMode != 0) {
            List<Ledger.Bill> kept = new java.util.ArrayList<>();
            for (Ledger.Bill bill : bills) {
                boolean complete = bill.paid == bill.total;
                if (filterMode == 1 && !complete) kept.add(bill);
                else if (filterMode == 2 && !complete && Rules.isOverdue(bill.due(), now)) kept.add(bill);
                else if (filterMode == 3 && !complete && Rules.daysUntil(bill.due(), now) == 0) kept.add(bill);
            }
            bills = kept;
        }
        // Ordenação do menu ⋮, sempre com pendentes antes das quitadas.
        if (sortMode == 1) {
            bills.sort((a, b) -> {
                int c = Boolean.compare(a.paid == a.total, b.paid == b.total);
                if (c != 0) return c;
                c = Long.compare(b.amount, a.amount);
                if (c != 0) return c;
                return a.due().compareTo(b.due());
            });
        } else if (sortMode == 2) {
            bills.sort((a, b) -> {
                int c = Boolean.compare(a.paid == a.total, b.paid == b.total);
                if (c != 0) return c;
                c = a.name.toLowerCase(PT).compareTo(b.name.toLowerCase(PT));
                if (c != 0) return c;
                return a.due().compareTo(b.due());
            });
        }
        List<Summary.BillView> sorted = views(bills);
        Summary.BillView firstView = Summary.firstPending(sorted);
        Ledger.Bill first = firstView == null ? null : ledger.bill(firstView.id);
        String sub = first == null ? "Saldo disponível no Meta"
                : first.amount <= balance ? money(balance - first.amount) + " após a próxima parcela"
                : "Faltam " + money(first.amount - balance) + " para a próxima parcela";
        add(body, hero("Saldo em dinheiro", money(balance), sub), 14);

        // Totais: o que falta pagar, o que já foi pago, vencidas e de hoje.
        Summary.Totals totals = Summary.totals(sorted, LocalDate.now());
        LinearLayout summary = card();
        add(summary, pair(text("Ainda falta pagar", 14, MUTED, false),
                text(money(totals.outstanding), 16, INK, true)), 0);
        add(summary, pair(text("Já pago em parcelas", 14, MUTED, false),
                text(money(totals.paidTotal), 16, INK, true)), 6);
        String alert = totals.overdueCount > 0
                ? totals.overdueCount + (totals.overdueCount == 1 ? " fatura vencida" : " faturas vencidas")
                : totals.dueTodayCount > 0
                ? totals.dueTodayCount + (totals.dueTodayCount == 1 ? " fatura vence hoje" : " faturas vencem hoje")
                : totals.pendingCount == 0 ? "Nenhuma parcela pendente."
                : totals.pendingCount + (totals.pendingCount == 1 ? " parcela pendente" : " parcelas pendentes");
        add(summary, text(alert, 13, totals.overdueCount > 0 ? RED : MUTED, totals.overdueCount > 0), 6);
        add(body, summary, 10);

        add(body, text("Próximas parcelas", 19, INK, true), 14);
        if (filterMode != 0 || sortMode != 0) {
            String active = "Mostrando: "
                    + (filterMode == 1 ? "só pendentes" : filterMode == 2 ? "só vencidas"
                    : filterMode == 3 ? "só vencem hoje" : "todas")
                    + " • por " + (sortMode == 1 ? "valor" : sortMode == 2 ? "nome" : "vencimento");
            TextView clear = text(active + "  —  limpar", 13, BLUE, true);
            clear.setMinimumHeight(dp(40));
            clickable(clear, Color.TRANSPARENT, 8, 0, () -> { sortMode = 0; filterMode = 0; home(); });
            add(body, clear, 4);
        }
        if (first == null) add(body, text(filterMode != 0 ? "Nenhuma fatura nesse filtro." : "Nenhuma parcela pendente.", 14, MUTED, false), 10);
        boolean completedHeading = false;
        for (Ledger.Bill bill : bills) {
            boolean complete = bill.paid == bill.total;
            if (complete && !completedHeading) {
                add(body, text("Faturas quitadas", 19, INK, true), 16);
                completedHeading = true;
            }
            LocalDate today = LocalDate.now();
            LinearLayout item = card();
            add(item, pair(text(bill.name, 17, INK, true), text(money(bill.amount), 16, INK, true)), 0);
            add(item, text(complete ? progress(bill)
                    : Rules.dueLabel(bill.due(), today) + "  •  " + bill.due().format(SHORT) + "  •  " + progress(bill),
                    13, MUTED, false), 5);
            if (complete) badge(item, "Quitada", true);
            else {
                Rules.DueStatus status = Rules.status(bill.due(), today, false);
                if (status == Rules.DueStatus.OVERDUE) badge(item, "Vencida", RED, ROSE);
                else if (status == Rules.DueStatus.DUE_TODAY) badge(item, "Vence hoje", AMBER, AMBER_BG);
                else {
                    long gap = Summary.shortfallFor(sorted, balance,
                            new Summary.BillView(bill.id, bill.name, bill.amount, bill.total, bill.paid, bill.due()));
                    badge(item, gap == 0 ? "Saldo suficiente" : "Faltam " + money(gap), gap == 0);
                }
            }
            item.setContentDescription(bill.name + ", " + money(bill.amount) + " por parcela, "
                    + (complete ? "quitada" : Rules.dueLabel(bill.due(), today) + ", " + progress(bill)));
            clickable(item, WHITE, 12, LINE, () -> detail(bill.id));
            add(body, item, 10);
        }
        footer("+ Nova fatura", this::newBill);
    }

    private EditText field(String label, String hint, int inputType) {
        LinearLayout box = card();
        TextView caption = text(label, 12, MUTED, true);
        add(box, caption, 0);
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        input.setTextSize(16);
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setSingleLine(true);
        input.setRawInputType(inputType);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setPadding(0, 0, 0, 0);
        input.setMinimumHeight(dp(32));
        input.setHint(hint);
        add(box, input, 3);
        add(body, box, 14);
        return input;
    }

    private String value(EditText view) { return view.getText().toString().trim(); }

    private <T> T validate(EditText view, java.util.function.Supplier<T> parse) {
        try { return parse.get(); }
        catch (IllegalArgumentException error) {
            view.requestFocus();
            view.setError(error.getMessage());
            throw error;
        }
    }

    private void submit(Runnable save, Runnable next) {
        try { save.run(); }
        catch (IllegalArgumentException error) {
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        } catch (android.database.sqlite.SQLiteException error) {
            Toast.makeText(this, "Não foi possível salvar. Tente novamente.", Toast.LENGTH_LONG).show();
            return;
        }
        View focused = getCurrentFocus();
        if (focused != null) {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focused.getWindowToken(), 0);
        }
        next.run();
    }

    private void newBill() { billForm(null); }

    private void billForm(Ledger.Bill bill) {
        boolean editing = bill != null;
        Runnable backToPrevious = editing ? () -> detail(bill.id) : this::home;
        screen(backToPrevious);
        back("Voltar", backToPrevious);
        add(body, title(editing ? "Editar fatura" : "Nova fatura",
                editing ? "Atualize os dados do parcelamento." : "Informe os dados do parcelamento."), 10);
        EditText name = field("Nome da fatura", "Ex.: Farmácia", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText amount = field("Valor de cada parcela", "R$ 0,00", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText total = field("Total de parcelas", "Ex.: 12", InputType.TYPE_CLASS_NUMBER);
        EditText paid = field("Parcelas já pagas", "0", InputType.TYPE_CLASS_NUMBER);
        EditText date = field("Próximo vencimento", "DD/MM/AAAA", InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        boolean completeBill = editing && bill.paid == bill.total;
        if (editing) {
            name.setText(bill.name);
            amount.setText(BigDecimal.valueOf(bill.amount, 2).toPlainString().replace('.', ','));
            total.setText(Integer.toString(bill.total));
            paid.setText(Integer.toString(bill.paid));
            // Fatura quitada não tem próximo vencimento: o campo fica
            // desativado e não é exigido. Antes ele mostrava uma data
            // depois da última parcela, o que confundia.
            if (!completeBill) date.setText(bill.due().format(Rules.DATE));
        }
        date.setEnabled(!completeBill);
        date.setShowSoftInputOnFocus(false);
        date.setCursorVisible(false);
        date.setOnClickListener(v -> {
            if (completeBill) return;
            LocalDate current;
            try {
                current = value(date).isEmpty() ? LocalDate.now() : Rules.date(value(date));
            } catch (IllegalArgumentException error) {
                current = LocalDate.now();
            }
            DatePickerDialog picker = new DatePickerDialog(this, (view, y, m, d) ->
                    date.setText(LocalDate.of(y, m + 1, d).format(Rules.DATE)), current.getYear(),
                    current.getMonthValue() - 1, current.getDayOfMonth());
            picker.show();
        });
        date.setKeyListener(null);
        date.setFocusable(!completeBill);
        footer(editing ? "Salvar alterações" : "Salvar fatura", () -> submit(() -> {
            String label = validate(name, () -> Rules.name(value(name)));
            long cents = validate(amount, () -> Rules.money(value(amount)));
            int months = validate(total, () -> Rules.count(value(total), 1, Rules.MAX_INSTALLMENTS));
            int alreadyPaid = validate(paid, () -> value(paid).isEmpty() ? 0 : Rules.count(value(paid), 0, months));
            LocalDate due = alreadyPaid == months && value(date).isEmpty()
                    ? LocalDate.now() : validate(date, () -> Rules.date(value(date)));
            if (editing) ledger.edit(bill, label, cents, months, alreadyPaid, due);
            else ledger.add(label, cents, months, alreadyPaid, due);
        }, backToPrevious));
    }

    private void wallet() {
        screen(this::home);
        back("Voltar", this::home);
        add(body, title("Movimentar saldo", "Controle seu dinheiro em mãos."), 10);
        add(body, hero("Disponível agora", money(ledger.balance()), "Saldo registrado no Meta"), 14);
        LinearLayout actions = row();
        actions.addView(button("Adicionar dinheiro", BLUE, ICE, () -> movement(true)),
                new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -2, 1);
        right.leftMargin = dp(12);
        actions.addView(button("Retirar dinheiro", BLUE, ICE, () -> movement(false)), right);
        footer(actions);
    }

    private void movement(boolean deposit) {
        String label = deposit ? "Adicionar dinheiro" : "Retirar dinheiro";
        screen(this::wallet);
        back("Voltar", this::wallet);
        add(body, title(label, deposit ? "Registre uma entrada no seu saldo." : "Registre uma saída do seu saldo."), 10);
        EditText input = field("Valor", "R$ 0,00", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        footer(deposit ? "Confirmar entrada" : "Confirmar retirada", () -> submit(() -> {
            long amount = validate(input, () -> Rules.money(value(input)));
            try { ledger.move(amount, deposit); }
            catch (IllegalArgumentException error) {
                input.requestFocus();
                input.setError(error.getMessage());
                throw error;
            }
        }, this::wallet));
    }

    private void history() {
        screen(this::home);
        back("Voltar", this::home);
        add(body, title("Histórico", "Entradas e saídas do seu saldo. Toque num item para excluir um depósito ou uma retirada."), 10);
        List<Ledger.Entry> entries = ledger.history();
        long in = 0, out = 0;
        for (Ledger.Entry entry : entries) {
            if (entry.delta > 0) in += entry.delta;
            else out += -entry.delta;
        }
        LinearLayout summary = card();
        pad(summary, 14, 14);
        add(summary, pair(text("Saldo em dinheiro", 14, MUTED, false),
                text(money(ledger.balance()), 20, BLUE, true)), 0);
        add(summary, pair(text("Entradas", 14, MUTED, false),
                text("+ " + money(in), 14, GREEN, true)), 6);
        add(summary, pair(text("Saídas", 14, MUTED, false),
                text("− " + money(out), 14, MUTED, true)), 6);
        add(body, summary, 14);
        if (entries.isEmpty()) add(body, text("Nenhuma movimentação registrada.", 14, MUTED, false), 14);
        LocalDate current = null;
        for (Ledger.Entry entry : entries) {
            if (!entry.date.equals(current)) {
                current = entry.date;
                add(body, text(current.format(LONG), 14, MUTED, true), 14);
            }
            boolean credit = entry.delta > 0;
            LinearLayout item = card();
            add(item, pair(text(entry.label, 15, INK, true),
                    text((credit ? "+ " : "− ") + money(Math.abs(entry.delta)), 15, credit ? GREEN : MUTED, true)), 0);
            add(item, text(entry.isPayment() ? "Pagamento de parcela — para desfazer, abra a fatura."
                    : credit ? "Entrada" : "Saída", 13, MUTED, false), 4);
            item.setContentDescription(entry.label + ", " + (credit ? "entrada de " : "saída de ") + money(Math.abs(entry.delta)));
            if (!entry.isPayment()) clickable(item, WHITE, 12, LINE, () -> confirmDeleteMovement(entry));
            add(body, item, 8);
        }
    }

    private void confirmDeleteMovement(Ledger.Entry entry) {
        Runnable backToHistory = this::history;
        screen(backToHistory);
        back("Cancelar", backToHistory);
        add(body, title("Excluir movimentação", "Tem certeza? Essa ação não pode ser desfeita."), 10);
        LinearLayout summary = card();
        add(summary, text(entry.label, 16, INK, true), 0);
        add(summary, text((entry.delta > 0 ? "+ " : "− ") + money(Math.abs(entry.delta)) + "  •  " + entry.date.format(LONG),
                14, MUTED, false), 5);
        add(summary, text("Se excluir um depósito, o saldo diminui. A exclusão é bloqueada se o saldo ficaria negativo.",
                14, MUTED, false), 5);
        add(body, summary, 14);
        LinearLayout actions = column();
        add(actions, button("Excluir movimentação", WHITE, RED, () -> submit(() -> ledger.deleteMovement(entry.id), this::history)), 0);
        add(actions, button("Cancelar", BLUE, ICE, backToHistory), 8);
        footer(actions);
    }

    private void detail(long id) {
        Ledger.Bill bill = ledger.bill(id);
        screen(this::home);
        back("Voltar", this::home);
        add(body, title(bill.name, progress(bill)), 10);
        LocalDate today = LocalDate.now();
        if (bill.paid == bill.total) {
            LinearLayout done = card();
            badge(done, "Fatura quitada", true);
            add(done, text("Total pago: " + money(Rules.paidAmount(bill.amount, bill.paid)), 14, MUTED, false), 5);
            add(body, done, 14);
            LinearLayout actions = column();
            add(actions, button("Editar fatura", BLUE, ICE, () -> billForm(bill)), 0);
            add(actions, button("Duplicar fatura", BLUE, ICE, () -> duplicateBill(bill)), 8);
            add(actions, button("Ver pagamentos desta fatura", BLUE, ICE, () -> billPayments(bill)), 8);
            if (bill.paid > bill.initialPaid) {
                add(actions, button("Desfazer último pagamento", BLUE, ICE, () -> confirmUndoPay(bill)), 8);
            }
            add(actions, button("Excluir fatura", WHITE, RED, () -> confirmDeleteBill(bill)), 8);
            footer(actions);
            return;
        }
        // Saldo disponível para ESTA fatura, pulando as quitadas (Summary).
        long available = Summary.availableFor(views(ledger.bills()), ledger.balance(), id);
        long gap = Rules.shortfall(available, bill.amount);
        LinearLayout next = card();
        add(next, text("Próxima parcela", 13, MUTED, true), 0);
        add(next, text(money(bill.amount), 26, INK, true), 5);
        add(next, text(Rules.dueLabel(bill.due(), today) + " — " + bill.due().format(LONG), 14,
                Rules.isOverdue(bill.due(), today) ? RED : MUTED, Rules.isOverdue(bill.due(), today)), 5);
        if (Rules.status(bill.due(), today, false) == Rules.DueStatus.OVERDUE) badge(next, "Vencida", RED, ROSE);
        else if (Rules.status(bill.due(), today, false) == Rules.DueStatus.DUE_TODAY) badge(next, "Vence hoje", AMBER, AMBER_BG);
        else badge(next, gap == 0 ? "Saldo suficiente" : "Faltam " + money(gap), gap == 0);
        add(body, next, 14);
        LinearLayout remaining = card();
        int count = bill.total - bill.paid;
        add(remaining, text(count == 1 ? "Resta 1 parcela" : "Restam " + count + " parcelas", 16, INK, true), 0);
        add(remaining, text(money(Rules.outstanding(bill.amount, bill.total, bill.paid)) + " para quitar",
                14, MUTED, false), 5);
        add(remaining, text("Última parcela: " + Rules.lastDue(bill.firstPending, bill.total, bill.initialPaid).format(LONG)
                + "  •  Total do parcelamento: " + money(Rules.totalAmount(bill.amount, bill.total)),
                14, MUTED, false), 5);
        add(body, remaining, 14);
        LinearLayout actions = column();
        add(actions, button("Editar fatura", BLUE, ICE, () -> billForm(bill)), 0);
        add(actions, button("Marcar parcela como paga", WHITE, BLUE, () -> confirm(bill)), 8);
        add(actions, button("Quitar fatura (" + money(Rules.outstanding(bill.amount, bill.total, bill.paid)) + ")", WHITE, BLUE, () -> confirmPayAll(bill)), 8);
        add(actions, button("Duplicar fatura", BLUE, ICE, () -> duplicateBill(bill)), 8);
        add(actions, button("Ver pagamentos desta fatura", BLUE, ICE, () -> billPayments(bill)), 8);
        if (bill.paid > bill.initialPaid) {
            add(actions, button("Desfazer último pagamento", BLUE, ICE, () -> confirmUndoPay(bill)), 8);
        }
        add(actions, button("Excluir fatura", WHITE, RED, () -> confirmDeleteBill(bill)), 8);
        footer(actions);
    }

    /** Cria uma cópia da fatura com 0 pagas, para parcelamentos parecidos. */
    private void duplicateBill(Ledger.Bill bill) {
        String copy = bill.name + " (cópia)";
        if (copy.length() > 80) copy = bill.name.substring(0, 72) + " (cópia)";
        final String name = copy;
        submit(() -> ledger.add(name, bill.amount, bill.total, 0, bill.due()), this::home);
    }

    private void searchBill() {
        screen(this::home);
        back("Voltar", this::home);
        add(body, title("Buscar fatura", "Digite parte do nome e toque em Buscar."), 10);
        EditText query = field("Nome", "Ex.: Farmácia", InputType.TYPE_CLASS_TEXT);
        footer("Buscar", () -> {
            String q = value(query).toLowerCase(PT);
            List<Ledger.Bill> found = new java.util.ArrayList<>();
            for (Ledger.Bill bill : ledger.bills()) {
                if (bill.name.toLowerCase(PT).contains(q)) found.add(bill);
            }
            searchResults(q, found);
        });
    }

    private void searchResults(String query, List<Ledger.Bill> found) {
        screen(this::searchBill);
        back("Voltar", this::searchBill);
        add(body, title("Resultado da busca", found.isEmpty() ? "Nada encontrado." : found.size() + (found.size() == 1 ? " fatura encontrada." : " faturas encontradas.")), 10);
        if (found.isEmpty()) {
            add(body, text("Nenhuma fatura com \"" + query + "\". Tente outro nome.", 14, MUTED, false), 14);
            return;
        }
        for (Ledger.Bill bill : found) {
            LinearLayout item = card();
            add(item, pair(text(bill.name, 17, INK, true), text(money(bill.amount), 16, INK, true)), 0);
            add(item, text(bill.paid == bill.total ? "Quitada  •  " + progress(bill)
                    : Rules.dueLabel(bill.due(), LocalDate.now()) + "  •  " + progress(bill), 13, MUTED, false), 5);
            clickable(item, WHITE, 12, LINE, () -> detail(bill.id));
            add(body, item, 10);
        }
    }

    private void billPayments(Ledger.Bill bill) {
        screen(() -> detail(bill.id));
        back("Voltar", () -> detail(bill.id));
        add(body, title("Pagamentos — " + bill.name, progress(bill)), 10);
        List<Ledger.Entry> entries = ledger.historyForBill(bill.id);
        if (entries.isEmpty()) add(body, text("Nenhum pagamento registrado para esta fatura.", 14, MUTED, false), 14);
        for (Ledger.Entry entry : entries) {
            boolean credit = entry.delta > 0;
            LinearLayout item = card();
            add(item, pair(text(entry.label, 15, INK, true),
                    text((credit ? "+ " : "− ") + money(Math.abs(entry.delta)), 15, credit ? GREEN : MUTED, true)), 0);
            add(item, text(entry.date.format(LONG), 13, MUTED, false), 4);
            add(body, item, 8);
        }
    }

    private void confirmPayAll(Ledger.Bill bill) {
        long balance = ledger.balance();
        long remaining = Rules.outstanding(bill.amount, bill.total, bill.paid);
        Runnable backToDetail = () -> detail(bill.id);
        screen(backToDetail);
        back("Cancelar", backToDetail);
        add(body, title("Quitar fatura", "Pagar todas as parcelas restantes de " + bill.name + " de uma vez."), 10);
        LinearLayout summary = card();
        add(summary, text("Total restante", 13, MUTED, true), 0);
        add(summary, text(money(remaining), 26, INK, true), 5);
        boolean canPay = balance >= remaining;
        add(summary, text(canPay ? "Saldo após quitar: " + money(balance - remaining)
                : "Saldo insuficiente. Faltam " + money(remaining - balance) + ".", 14, canPay ? MUTED : RED, false), 5);
        add(body, summary, 14);
        if (canPay) {
            LinearLayout actions = column();
            add(actions, button("Confirmar quitação", WHITE, BLUE, () -> submit(() -> ledger.payAll(bill.id, bill.paid), () -> paymentDone(bill.id))), 0);
            add(actions, button("Cancelar", BLUE, ICE, backToDetail), 8);
            footer(actions);
        } else footer("Voltar à fatura", backToDetail);
    }

    private void confirmDeleteBill(Ledger.Bill bill) {
        Runnable backToDetail = () -> detail(bill.id);
        screen(backToDetail);
        back("Cancelar", backToDetail);
        add(body, title("Excluir fatura", "Tem certeza? Essa ação não pode ser desfeita."), 10);
        LinearLayout summary = card();
        add(summary, text(bill.name, 16, INK, true), 0);
        add(summary, text(money(bill.amount) + " por parcela  •  " + progress(bill), 14, MUTED, false), 5);
        add(summary, text("O histórico de pagamentos será mantido — só a fatura some da lista. "
                + "Se a ideia era corrigir um valor, prefira Editar fatura.",
                14, MUTED, false), 5);
        add(body, summary, 14);
        LinearLayout actions = column();
        add(actions, button("Excluir fatura", WHITE, RED, () -> submit(() -> ledger.deleteBill(bill.id), this::home)), 0);
        add(actions, button("Cancelar", BLUE, ICE, backToDetail), 8);
        footer(actions);
    }

    private void confirmUndoPay(Ledger.Bill bill) {
        Runnable backToDetail = () -> detail(bill.id);
        screen(backToDetail);
        back("Cancelar", backToDetail);
        add(body, title("Desfazer último pagamento", "O valor volta para o seu saldo e a parcela volta a ficar pendente."), 10);
        LinearLayout summary = card();
        add(summary, text(bill.name, 16, INK, true), 0);
        add(summary, text("Devolve " + money(bill.amount) + " ao saldo  •  " + progress(bill) + " hoje.",
                14, MUTED, false), 5);
        add(summary, text("O pagamento original continua no histórico, com um estorno registrado.",
                14, MUTED, false), 5);
        add(body, summary, 14);
        LinearLayout actions = column();
        add(actions, button("Desfazer pagamento", WHITE, BLUE, () -> submit(() -> ledger.undoPay(bill.id), backToDetail)), 0);
        add(actions, button("Cancelar", BLUE, ICE, backToDetail), 8);
        footer(actions);
    }

    private void confirm(Ledger.Bill bill) {
        long balance = ledger.balance();
        Runnable returnToDetail = () -> detail(bill.id);
        screen(returnToDetail);
        back("Cancelar", returnToDetail);
        add(body, title("Pagar parcela", "Confirme o pagamento de " + bill.name + "."), 10);
        LinearLayout summary = card();
        add(summary, text("Valor da parcela", 13, MUTED, true), 0);
        add(summary, text(money(bill.amount), 26, INK, true), 5);
        boolean canPay = balance >= bill.amount;
        add(summary, text(canPay ? "Saldo após o pagamento: " + money(balance - bill.amount)
                : "Saldo insuficiente. Faltam " + money(bill.amount - balance) + ".", 14, canPay ? MUTED : RED, false), 5);
        add(body, summary, 14);
        if (canPay) footer("Confirmar pagamento", () -> submit(
                () -> ledger.pay(bill.id, bill.paid), () -> paymentDone(bill.id)));
        else footer("Voltar à fatura", returnToDetail);
    }

    private void paymentDone(long id) {
        Ledger.Bill bill = ledger.bill(id);
        screen(this::home);
        add(body, title("Parcela paga", "O saldo e o progresso foram atualizados."), 0);
        add(body, hero("Saldo em dinheiro", money(ledger.balance()), bill.name + " · " + progress(bill)), 14);
        LinearLayout actions = column();
        if (bill.paid > bill.initialPaid) {
            add(actions, button("Desfazer este pagamento", BLUE, ICE, () -> confirmUndoPay(bill)), 0);
        }
        add(actions, button("Voltar ao início", WHITE, BLUE, this::home), 8);
        footer(actions);
    }
}