package app.kalorienfoto;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Lokale SQLite-Datenbank für alle Einträge. */
public class Db extends SQLiteOpenHelper {

    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) {
        super(c, "kalorien.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entries ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "ts INTEGER NOT NULL,"
                + "name TEXT,"
                + "note TEXT,"
                + "kcal INTEGER NOT NULL DEFAULT 0,"
                + "protein REAL DEFAULT 0,"
                + "carbs REAL DEFAULT 0,"
                + "fat REAL DEFAULT 0,"
                + "photo TEXT)");
        db.execSQL("CREATE INDEX idx_entries_ts ON entries(ts)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    public long save(Entry e) {
        ContentValues v = new ContentValues();
        v.put("ts", e.ts);
        v.put("name", e.name);
        v.put("note", e.note);
        v.put("kcal", e.kcal);
        v.put("protein", e.protein);
        v.put("carbs", e.carbs);
        v.put("fat", e.fat);
        if (e.photo == null) v.putNull("photo"); else v.put("photo", e.photo);
        SQLiteDatabase db = getWritableDatabase();
        if (e.id < 0) {
            e.id = db.insert("entries", null, v);
        } else {
            db.update("entries", v, "id=?", new String[]{String.valueOf(e.id)});
        }
        return e.id;
    }

    public void delete(long id) {
        getWritableDatabase().delete("entries", "id=?", new String[]{String.valueOf(id)});
    }

    public Entry get(long id) {
        Cursor c = getReadableDatabase().query("entries", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    /** Einträge mit from <= ts < to, aufsteigend nach Zeit. */
    public List<Entry> between(long from, long to) {
        List<Entry> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("entries", null, "ts>=? AND ts<?",
                new String[]{String.valueOf(from), String.valueOf(to)}, null, null, "ts ASC");
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    private static Entry read(Cursor c) {
        Entry e = new Entry();
        e.id = c.getLong(c.getColumnIndexOrThrow("id"));
        e.ts = c.getLong(c.getColumnIndexOrThrow("ts"));
        e.name = nz(c.getString(c.getColumnIndexOrThrow("name")));
        e.note = nz(c.getString(c.getColumnIndexOrThrow("note")));
        e.kcal = c.getInt(c.getColumnIndexOrThrow("kcal"));
        e.protein = c.getDouble(c.getColumnIndexOrThrow("protein"));
        e.carbs = c.getDouble(c.getColumnIndexOrThrow("carbs"));
        e.fat = c.getDouble(c.getColumnIndexOrThrow("fat"));
        int pi = c.getColumnIndexOrThrow("photo");
        e.photo = c.isNull(pi) ? null : c.getString(pi);
        return e;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
