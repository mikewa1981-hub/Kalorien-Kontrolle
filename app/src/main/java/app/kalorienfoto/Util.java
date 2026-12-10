package app.kalorienfoto;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Hilfsfunktionen für Datum, Zahlen und Einstellungen. */
public final class Util {
    private Util() {
    }

    public static final String DEFAULT_MODEL = "claude-sonnet-5-5";

    public static long startOfDay(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static long addDays(long dayStart, int n) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayStart);
        c.add(Calendar.DAY_OF_MONTH, n);
        return c.getTimeInMillis();
    }

    public static String dayLabel(long dayStart) {
        long today = startOfDay(System.currentTimeMillis());
        if (dayStart == today) return "Heute";
        if (dayStart == addDays(today, -1)) return "Gestern";
        if (dayStart == addDays(today, 1)) return "Morgen";
        return new SimpleDateFormat("EEE, dd.MM.yyyy", Locale.GERMAN).format(new Date(dayStart));
    }

    public static String shortDay(long dayStart) {
        return new SimpleDateFormat("EE, dd.MM.", Locale.GERMAN).format(new Date(dayStart));
    }

    public static String time(long ts) {
        return new SimpleDateFormat("HH:mm", Locale.GERMAN).format(new Date(ts));
    }

    /** Zahl ohne überflüssige Nachkommastellen, z. B. 12 oder 12.5 */
    public static String num(double d) {
        if (Math.abs(d - Math.round(d)) < 0.05) return String.valueOf(Math.round(d));
        return String.format(Locale.US, "%.1f", d);
    }

    /** Tausendertrennzeichen im deutschen Stil: 1.850 */
    public static String kcal(int k) {
        return String.format(Locale.GERMAN, "%,d", k);
    }

    public static double parseD(String s) {
        if (s == null) return 0;
        s = s.trim().replace(',', '.');
        if (s.isEmpty()) return 0;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static int parseI(String s) {
        return (int) Math.round(parseD(s));
    }

    // ---- Einstellungen ----

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static int goal(Context c) {
        return prefs(c).getInt("goal", 2000);
    }

    public static String apiKey(Context c) {
        return prefs(c).getString("api_key", "").trim();
    }

    public static String model(Context c) {
        String m = prefs(c).getString("model", "").trim();
        return m.isEmpty() ? DEFAULT_MODEL : m;
    }
}
