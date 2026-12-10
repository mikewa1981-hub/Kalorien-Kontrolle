package app.kalorienfoto;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Übersicht der letzten 30 Tage. Tippen auf einen Tag öffnet ihn. */
public class HistoryActivity extends Activity {

    private static final int DAYS = 30;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_history);

        long today = Util.startOfDay(System.currentTimeMillis());
        long from = Util.addDays(today, -(DAYS - 1));
        int goal = Util.goal(this);

        // Tage absteigend vorbelegen
        Map<Long, int[]> perDay = new LinkedHashMap<>(); // [kcal, anzahl]
        for (int i = 0; i < DAYS; i++) perDay.put(Util.addDays(today, -i), new int[]{0, 0});
        for (Entry e : Db.get(this).between(from, Util.addDays(today, 1))) {
            int[] v = perDay.get(Util.startOfDay(e.ts));
            if (v != null) {
                v[0] += e.kcal;
                v[1]++;
            }
        }

        final List<Long> days = new ArrayList<>();
        List<String> rows = new ArrayList<>();
        int sum7 = 0, n7 = 0, sum30 = 0, n30 = 0, idx = 0;
        for (Map.Entry<Long, int[]> me : perDay.entrySet()) {
            int k = me.getValue()[0];
            int count = me.getValue()[1];
            days.add(me.getKey());
            String label = Util.shortDay(me.getKey());
            if (count == 0) {
                rows.add(label + "   –");
            } else {
                int pct = Math.round(100f * k / Math.max(goal, 1));
                String mark = k > goal ? "  ▲" : "  ✓";
                rows.add(label + "   " + Util.kcal(k) + " kcal  (" + pct + " %)" + mark);
                sum30 += k;
                n30++;
                if (idx < 7) {
                    sum7 += k;
                    n7++;
                }
            }
            idx++;
        }

        TextView summary = findViewById(R.id.summary);
        summary.setText("Ziel: " + Util.kcal(goal) + " kcal/Tag\n"
                + "Ø letzte 7 Tage: " + (n7 > 0 ? Util.kcal(sum7 / n7) + " kcal" : "–")
                + "\nØ letzte 30 Tage: " + (n30 > 0 ? Util.kcal(sum30 / n30) + " kcal" : "–")
                + "\n(Durchschnitt nur über Tage mit Einträgen)");

        ListView list = findViewById(R.id.list);
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows));
        list.setOnItemClickListener((p, v, pos, id) -> {
            setResult(RESULT_OK, new Intent().putExtra("day", days.get(pos)));
            finish();
        });
    }
}
