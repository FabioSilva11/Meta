package br.com.meta;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Persistência do Meta (SQLite).
 *
 * Versão 2 do banco. A migração 1 -&gt; 2 só adiciona a coluna
 * {@code movement.bill_id}: ela liga um pagamento à fatura que o
 * originou, o que permite "Desfazer pagamento" com o valor exato
 * pago na época — mesmo que o valor da parcela tenha mudado depois.
 * Pagamentos feitos na versão 1 não têm bill_id; para eles o
 * desfazer informa que não foi possível identificar o pagamento.
 *
 * Regras de integridade que o banco garante:
 * - Excluir uma fatura NÃO apaga o histórico: os movimentos ficam,
 *   porque o dinheiro já entrou/saiu de verdade.
 * - Excluir um movimento de depósito/retirada não pode deixar o
 *   saldo negativo.
 * - Um movimento de pagamento não se exclui pelo histórico; ele se
 *   desfaz na fatura ("Desfazer pagamento"), que registra uma
 *   entrada de estorno em vez de apagar o pagamento original.
 *   Assim o histórico continua sendo uma trilha de auditoria.
 */
final class Ledger extends SQLiteOpenHelper {
    static final int VERSION = 2;

    static final class Bill {
        final long id, amount;
        final String name;
        final int total, initialPaid, paid;
        /** Data do primeiro vencimento pendente no cadastro. Não é a 1ª parcela histórica. */
        final LocalDate firstPending;

        Bill(Cursor row) {
            id = row.getLong(0);
            name = row.getString(1);
            amount = row.getLong(2);
            total = row.getInt(3);
            initialPaid = row.getInt(4);
            paid = row.getInt(5);
            firstPending = LocalDate.parse(row.getString(6));
        }

        LocalDate due() {
            return Rules.due(firstPending, paid - initialPaid);
        }

        boolean complete() { return paid == total; }
    }

    static final class Entry {
        final long id;
        final String label;
        final long delta;
        final LocalDate date;
        /** Fatura do pagamento, ou null para depósito/retirada. -1 no cursor vira null. */
        final Long billId;

        Entry(Cursor row) {
            id = row.getLong(0);
            label = row.getString(1);
            delta = row.getLong(2);
            date = LocalDate.parse(row.getString(3));
            billId = row.isNull(4) ? null : row.getLong(4);
        }

        boolean isPayment() { return billId != null; }
    }

    Ledger(Context context) { super(context, "meta.db", null, VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE bill (_id INTEGER PRIMARY KEY, name TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount>0), total INTEGER NOT NULL CHECK(total>0), initial_paid INTEGER NOT NULL CHECK(initial_paid>=0), paid INTEGER NOT NULL CHECK(paid>=initial_paid AND paid<=total), due TEXT NOT NULL)");
        db.execSQL("CREATE TABLE movement (_id INTEGER PRIMARY KEY, label TEXT NOT NULL, delta INTEGER NOT NULL CHECK(delta<>0), day TEXT NOT NULL, bill_id INTEGER)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion >= 2) {
            db.execSQL("ALTER TABLE movement ADD COLUMN bill_id INTEGER");
            return;
        }
        throw new IllegalStateException("Versão de banco de dados incompatível.");
    }

    private long balance(SQLiteDatabase db) {
        return DatabaseUtils.longForQuery(db, "SELECT COALESCE(SUM(delta),0) FROM movement", null);
    }

    long balance() { return balance(getReadableDatabase()); }

    List<Bill> bills() {
        List<Bill> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery("SELECT * FROM bill", null)) {
            while (rows.moveToNext()) items.add(new Bill(rows));
        }
        items.sort(Comparator.comparing((Bill b) -> b.paid == b.total)
                .thenComparing(Bill::due).thenComparingLong(b -> b.id));
        return items;
    }

    private Bill bill(SQLiteDatabase db, long id) {
        try (Cursor row = db.rawQuery("SELECT * FROM bill WHERE _id=?", new String[]{Long.toString(id)})) {
            if (row.moveToFirst()) return new Bill(row);
        }
        throw new IllegalArgumentException("Fatura não encontrada.");
    }

    Bill bill(long id) { return bill(getReadableDatabase(), id); }

    void add(String name, long amount, int total, int paid, LocalDate due) {
        getWritableDatabase().insertOrThrow("bill", null, billValues(name, amount, total, paid, due));
    }

    void edit(Bill original, String name, long amount, int total, int paid, LocalDate due) {
        ContentValues values = billValues(name, amount, total, paid, due);
        if (paid == original.paid && due.equals(original.due())) {
            // Keep the original billing day when only the name, amount or total changed.
            values.put("initial_paid", original.initialPaid);
            values.put("due", original.firstPending.toString());
        }
        if (getWritableDatabase().update("bill", values, "_id=? AND paid=?", new String[]{
                Long.toString(original.id), Integer.toString(original.paid)}) != 1) {
            throw new IllegalArgumentException("A fatura foi atualizada. Abra novamente para editar.");
        }
    }

    /** Exclui a fatura. O histórico de pagamentos é mantido. */
    void deleteBill(long id) {
        if (getWritableDatabase().delete("bill", "_id=?", new String[]{Long.toString(id)}) != 1) {
            throw new IllegalArgumentException("Fatura não encontrada.");
        }
    }

    private ContentValues billValues(String name, long amount, int total, int paid, LocalDate due) {
        String clean = Rules.name(name);
        Rules.outstanding(amount, total, paid);
        ContentValues values = new ContentValues();
        values.put("name", clean);
        values.put("amount", amount);
        values.put("total", total);
        values.put("initial_paid", paid);
        values.put("paid", paid);
        values.put("due", due.toString());
        return values;
    }

    private void record(SQLiteDatabase db, String label, long delta, Long billId) {
        ContentValues values = new ContentValues();
        values.put("label", label);
        values.put("delta", delta);
        values.put("day", LocalDate.now().toString());
        if (billId != null) values.put("bill_id", billId);
        db.insertOrThrow("movement", null, values);
    }

    private void record(SQLiteDatabase db, String label, long delta) {
        record(db, label, delta, null);
    }

    void move(long amount, boolean deposit) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long current = balance(db);
            if (amount <= 0) throw new IllegalArgumentException("Informe um valor positivo.");
            if (deposit) {
                // Bound the balance so all currency arithmetic and formatting stay exact.
                if (current > 999_999_999_999_999L - amount) throw new IllegalArgumentException("Limite de saldo atingido.");
            } else Rules.debit(current, amount);
            record(db, deposit ? "Dinheiro adicionado" : "Dinheiro retirado", deposit ? amount : -amount);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    void pay(long id, int expectedPaid) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Bill bill = bill(db, id);
            if (bill.paid != expectedPaid || bill.paid >= bill.total) {
                throw new IllegalArgumentException("Esta parcela já foi atualizada.");
            }
            Rules.debit(balance(db), bill.amount);
            ContentValues values = new ContentValues();
            values.put("paid", bill.paid + 1);
            if (db.update("bill", values, "_id=? AND paid=?", new String[]{
                    Long.toString(id), Integer.toString(expectedPaid)}) != 1) {
                throw new IllegalArgumentException("Esta parcela já foi atualizada.");
            }
            record(db, "Parcela paga · " + bill.name, -bill.amount, id);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    /**
     * Quita a fatura de uma vez: paga todas as parcelas restantes
     * numa única transação. Exige saldo para o total restante e
     * registra um único movimento "Fatura quitada · nome".
     */
    void payAll(long id, int expectedPaid) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Bill bill = bill(db, id);
            if (bill.paid != expectedPaid || bill.paid >= bill.total) {
                throw new IllegalArgumentException("Esta parcela já foi atualizada.");
            }
            long remaining = Rules.outstanding(bill.amount, bill.total, bill.paid);
            Rules.debit(balance(db), remaining);
            ContentValues values = new ContentValues();
            values.put("paid", bill.total);
            if (db.update("bill", values, "_id=? AND paid=?", new String[]{
                    Long.toString(id), Integer.toString(expectedPaid)}) != 1) {
                throw new IllegalArgumentException("Esta parcela já foi atualizada.");
            }
            record(db, "Fatura quitada · " + bill.name, -remaining, id);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    /**
     * Desfaz o último pagamento feito no app para esta fatura.
     * Devolve o valor exato do último pagamento (lido do histórico),
     * decrementa as parcelas pagas e registra um estorno — não apaga
     * o pagamento original. Só desfaz pagamentos feitos no app
     * (paid &gt; initialPaid) e com bill_id registrado (versão 2+).
     */
    void undoPay(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Bill bill = bill(db, id);
            if (bill.paid <= bill.initialPaid) {
                throw new IllegalArgumentException("Não há pagamento feito no app para desfazer.");
            }
            long refund;
            try (Cursor row = db.rawQuery(
                    "SELECT delta FROM movement WHERE bill_id=? AND delta<0 ORDER BY _id DESC LIMIT 1",
                    new String[]{Long.toString(id)})) {
                if (!row.moveToFirst()) {
                    throw new IllegalArgumentException("Não foi possível identificar o último pagamento.");
                }
                refund = -row.getLong(0);
            }
            ContentValues values = new ContentValues();
            values.put("paid", bill.paid - 1);
            if (db.update("bill", values, "_id=? AND paid=?", new String[]{
                    Long.toString(id), Integer.toString(bill.paid)}) != 1) {
                throw new IllegalArgumentException("Esta parcela já foi atualizada.");
            }
            record(db, "Pagamento desfeito · " + bill.name, refund, id);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    private Entry entry(SQLiteDatabase db, long id) {
        try (Cursor row = db.rawQuery(
                "SELECT _id,label,delta,day,bill_id FROM movement WHERE _id=?",
                new String[]{Long.toString(id)})) {
            if (row.moveToFirst()) return new Entry(row);
        }
        throw new IllegalArgumentException("Movimentação não encontrada.");
    }

    /**
     * Exclui um depósito ou uma retirada do histórico.
     * Pagamentos não passam por aqui: use {@link #undoPay(long)}.
     * Não deixa o saldo ficar negativo.
     */
    void deleteMovement(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Entry entry = entry(db, id);
            if (entry.isPayment()) {
                throw new IllegalArgumentException("Para desfazer um pagamento, use 'Desfazer pagamento' na fatura.");
            }
            if (balance(db) - entry.delta < 0) {
                throw new IllegalArgumentException("Não é possível excluir: o saldo ficaria negativo.");
            }
            if (db.delete("movement", "_id=?", new String[]{Long.toString(id)}) != 1) {
                throw new IllegalArgumentException("Movimentação não encontrada.");
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    List<Entry> history() {
        List<Entry> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT _id,label,delta,day,bill_id FROM movement ORDER BY day DESC,_id DESC", null)) {
            while (rows.moveToNext()) items.add(new Entry(rows));
        }
        return items;
    }

    /** Movimentos de uma fatura (pagamentos, estornos e quitação), mais recentes primeiro. */
    List<Entry> historyForBill(long billId) {
        List<Entry> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT _id,label,delta,day,bill_id FROM movement WHERE bill_id=? ORDER BY day DESC,_id DESC",
                new String[]{Long.toString(billId)})) {
            while (rows.moveToNext()) items.add(new Entry(rows));
        }
        return items;
    }
}
