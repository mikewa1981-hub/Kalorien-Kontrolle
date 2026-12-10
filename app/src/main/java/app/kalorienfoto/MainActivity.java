package app.kalorienfoto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_HISTORY = 1;
    private static final int MENU_HISTORY = 1;
    private static final int MENU_SETTINGS = 2;

    private long day;
    private TextView dateText, totalText, remainText, macroText, emptyText;
    private ProgressBar progress;
    private EntryAdapter adapter;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);

        day = state != null ? state.getLong("day") : Util.startOfDay(System.currentTimeMillis());

        dateText = findViewById(R.id.dateText);
        totalText = findViewById(R.id.totalText);
        remainText = findViewById(R.id.remainText);
        macroText = findViewById(R.id.macroText);
        emptyText = findViewById(R.id.emptyText);
        progress = findViewById(R.id.progress);
        ListView list = findViewById(R.id.list);

        adapter = new EntryAdapter();
        list.setAdapter(adapter);
        list.setEmptyView(emptyText);

        findViewById(R.id.prevDay).setOnClickListener(v -> {
            day = Util.addDays(day, -1);
            refresh();
        });
        findViewById(R.id.nextDay).setOnClickListener(v -> {
            day = Util.addDays(day, 1);
            refresh();
        });
        dateText.setOnClickListener(v -> pickDate());

        findViewById(R.id.btnPhoto).setOnClickListener(v -> newEntry("camera"));
        findViewById(R.id.btnNote).setOnClickListener(v -> newEntry("note"));

        list.setOnItemClickListener((p, v, pos, id) -> {
            Intent i = new Intent(this, EntryActivity.class);
            i.putExtra("id", adapter.getItem(pos).id);
            startActivity(i);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            confirmDelete(adapter.getItem(pos));
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("day", day);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private void refresh() {
        List<Entry> entries = Db.get(this).between(day, Util.addDays(day, 1));
        adapter.setItems(entries);

        int total = 0;
        double p = 0, c = 0, f = 0;
        for (Entry e : entries) {
            total += e.kcal;
            p += e.protein;
            c += e.carbs;
            f += e.fat;
        }
        int goal = Util.goal(this);

        dateText.setText(Util.dayLabel(day));
        totalText.setText(Util.kcal(total) + " / " + Util.kcal(goal) + " kcal");
        progress.setMax(Math.max(goal, 1));
        progress.setProgress(Math.min(total, goal));
        if (total <= goal) {
            remainText.setText("Noch " + Util.kcal(goal - total) + " kcal übrig");
            remainText.setTextColor(getColor(R.color.primary_dark));
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.primary)));
        } else {
            remainText.setText(Util.kcal(total - goal) + " kcal über dem Ziel");
            remainText.setTextColor(getColor(R.color.over));
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.over)));
        }
        macroText.setText("Eiweiß " + Util.num(p) + " g · Kohlenhydrate " + Util.num(c)
                + " g · Fett " + Util.num(f) + " g");
    }

    private void pickDate() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(day);
        new DatePickerDialog(this, (v, y, m, d) -> {
            Calendar n = Calendar.getInstance();
            n.set(y, m, d, 12, 0, 0);
            day = Util.startOfDay(n.getTimeInMillis());
            refresh();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void newEntry(String mode) {
        Intent i = new Intent(this, EntryActivity.class);
        i.putExtra("mode", mode);
        i.putExtra("day", day);
        startActivity(i);
    }

    private void confirmDelete(Entry e) {
        new AlertDialog.Builder(this)
                .setTitle("Eintrag löschen?")
                .setMessage((e.name.isEmpty() ? "Mahlzeit" : e.name) + " (" + e.kcal + " kcal)")
                .setPositiveButton("Löschen", (d, w) -> {
                    if (e.photo != null) new File(e.photo).delete();
                    Db.get(this).delete(e.id);
                    refresh();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, MENU_HISTORY, 0, "Verlauf");
        menu.add(0, MENU_SETTINGS, 1, "Einstellungen");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_HISTORY) {
            startActivityForResult(new Intent(this, HistoryActivity.class), REQ_HISTORY);
            return true;
        } else if (item.getItemId() == MENU_SETTINGS) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HISTORY && resultCode == RESULT_OK && data != null) {
            day = data.getLongExtra("day", day);
            // refresh() folgt in onResume
        }
    }

    // ---------------- Liste ----------------

    private class EntryAdapter extends BaseAdapter {
        private List<Entry> items = new ArrayList<>();
        private final LruCache<String, Bitmap> thumbs = new LruCache<>(60);

        void setItems(List<Entry> list) {
            items = list;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Entry getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return items.get(position).id;
        }

        @Override
        public View getView(int position, View view, ViewGroup parent) {
            if (view == null) {
                view = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_entry, parent, false);
            }
            Entry e = getItem(position);
            TextView name = view.findViewById(R.id.name);
            TextView sub = view.findViewById(R.id.sub);
            TextView kcal = view.findViewById(R.id.kcal);
            ImageView img = view.findViewById(R.id.thumb);

            name.setText(e.name.isEmpty() ? "Mahlzeit" : e.name);
            String s = Util.time(e.ts);
            if (!e.note.isEmpty()) s += " · " + e.note.replace('\n', ' ');
            sub.setText(s);
            kcal.setText(Util.kcal(e.kcal) + " kcal");

            final String path = e.photo;
            img.setTag(path);
            if (path == null) {
                img.setImageDrawable(null);
            } else {
                Bitmap cached = thumbs.get(path);
                if (cached != null) {
                    img.setImageBitmap(cached);
                } else {
                    img.setImageDrawable(null);
                    io.execute(() -> {
                        try {
                            Bitmap b = ImageUtil.load(ImageUtil.file(new File(path)), 200);
                            thumbs.put(path, b);
                            main.post(() -> {
                                if (path.equals(img.getTag())) img.setImageBitmap(b);
                            });
                        } catch (Exception ignored) {
                        }
                    });
                }
            }
            return view;
        }
    }
}
