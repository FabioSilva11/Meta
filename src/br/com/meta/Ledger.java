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

final class Ledger extends SQLiteOpenHelper {
    static final class Bill {
        final long id, amount;
        final String name;
        final int total, initialPaid, paid;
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
    }

    static final class Entry {
        final String label;
        final long delta;
        final LocalDate date;

        Entry(Cursor row) {
            label = row.getString(0);
            delta = row.getLong(1);
            date = LocalDate.parse(row.getString(2));
        }
    }

    Ledger(Context context) { super(context, "meta.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE bill (_id INTEGER PRIMARY KEY, name TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount>0), total INTEGER NOT NULL CHECK(total>0), initial_paid INTEGER NOT NULL CHECK(initial_paid>=0), paid INTEGER NOT NULL CHECK(paid>=initial_paid AND paid<=total), due TEXT NOT NULL)");
        db.execSQL("CREATE TABLE movement (_id INTEGER PRIMARY KEY, label TEXT NOT NULL, delta INTEGER NOT NULL CHECK(delta<>0), day TEXT NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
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

    private ContentValues billValues(String name, long amount, int total, int paid, LocalDate due) {
        name = name.trim();
        if (name.isEmpty() || name.length() > 80) throw new IllegalArgumentException("Informe um nome de até 80 caracteres.");
        Rules.outstanding(amount, total, paid);
        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("amount", amount);
        values.put("total", total);
        values.put("initial_paid", paid);
        values.put("paid", paid);
        values.put("due", due.toString());
        return values;
    }

    private void record(SQLiteDatabase db, String label, long delta) {
        ContentValues values = new ContentValues();
        values.put("label", label);
        values.put("delta", delta);
        values.put("day", LocalDate.now().toString());
        db.insertOrThrow("movement", null, values);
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
            record(db, "Parcela paga · " + bill.name, -bill.amount);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    List<Entry> history() {
        List<Entry> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT label,delta,day FROM movement ORDER BY day DESC,_id DESC", null)) {
            while (rows.moveToNext()) items.add(new Entry(rows));
        }
        return items;
    }
}