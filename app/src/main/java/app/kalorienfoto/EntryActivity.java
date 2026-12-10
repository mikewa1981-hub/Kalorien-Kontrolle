package app.kalorienfoto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EntryActivity extends Activity {

    private static final int REQ_CAMERA = 10;
    private static final int REQ_GALLERY = 11;

    private Entry entry;
    private String originalPhoto;
    private String photoPath;
    private String pendingCapture;
    private boolean saved;

    private ImageView photoView;
    private TextView photoHint, aiComment;
    private EditText note, name, kcal, protein, carbs, fat;
    private Button btnTime, btnAi;
    private ProgressBar aiProgress;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_entry);

        photoView = findViewById(R.id.photo);
        photoHint = findViewById(R.id.photoHint);
        aiComment = findViewById(R.id.aiComment);
        aiProgress = findViewById(R.id.aiProgress);
        note = findViewById(R.id.note);
        name = findViewById(R.id.name);
        kcal = findViewById(R.id.kcal);
        protein = findViewById(R.id.protein);
        carbs = findViewById(R.id.carbs);
        fat = findViewById(R.id.fat);
        btnTime = findViewById(R.id.btnTime);
        btnAi = findViewById(R.id.btnAi);

        long id = getIntent().getLongExtra("id", -1);
        if (id >= 0) {
            entry = Db.get(this).get(id);
            if (entry == null) {
                finish();
                return;
            }
            setTitle("Eintrag bearbeiten");
            findViewById(R.id.btnDelete).setVisibility(View.VISIBLE);
        } else {
            entry = new Entry();
            long day = getIntent().getLongExtra("day", Util.startOfDay(System.currentTimeMillis()));
            long now = System.currentTimeMillis();
            if (Util.startOfDay(now) == day) {
                entry.ts = now;
            } else {
                entry.ts = day + 12L * 3600 * 1000;
            }
            setTitle("Neuer Eintrag");
        }
        originalPhoto = entry.photo;
        photoPath = entry.photo;

        if (state != null) {
            entry.ts = state.getLong("ts", entry.ts);
            photoPath = state.getString("photoPath");
            pendingCapture = state.getString("pendingCapture");
        } else {
            note.setText(entry.note);
            name.setText(entry.name);
            if (entry.id >= 0) {
                kcal.setText(String.valueOf(entry.kcal));
                protein.setText(Util.num(entry.protein));
                carbs.setText(Util.num(entry.carbs));
                fat.setText(Util.num(entry.fat));
            }
        }
        showPhoto();
        updateTimeButton();

        findViewById(R.id.btnCamera).setOnClickListener(v -> openCamera());
        findViewById(R.id.btnGallery).setOnClickListener(v -> openGallery());
        findViewById(R.id.btnRemovePhoto).setOnClickListener(v -> {
            discardUnsavedPhoto();
            photoPath = null;
            showPhoto();
        });
        btnAi.setOnClickListener(v -> runAi());
        btnTime.setOnClickListener(v -> pickTime());
        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        findViewById(R.id.btnDelete).setOnClickListener(v -> confirmDelete());

        if (state == null && entry.id < 0) {
            String mode = getIntent().getStringExtra("mode");
            if ("camera".equals(mode)) {
                openCamera();
            } else {
                note.requestFocus();
                getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("ts", entry.ts);
        out.putString("photoPath", photoPath);
        out.putString("pendingCapture", pendingCapture);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isFinishing() && !saved) discardUnsavedPhoto();
        io.shutdownNow();
    }

    /** Löscht ein neu aufgenommenes, noch nicht gespeichertes Foto. */
    private void discardUnsavedPhoto() {
        if (photoPath != null && !photoPath.equals(originalPhoto)) {
            new File(photoPath).delete();
        }
    }

    // ---------------- Foto ----------------

    private void openCamera() {
        String fileName = "cap_" + System.currentTimeMillis() + ".jpg";
        pendingCapture = fileName;
        Uri uri = PhotoProvider.uriFor(fileName);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_CAMERA);
        } catch (ActivityNotFoundException e) {
            toast("Keine Kamera-App gefunden");
        }
    }

    private void openGallery() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "Foto auswählen"), REQ_GALLERY);
        } catch (ActivityNotFoundException e) {
            toast("Keine Galerie-App gefunden");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CAMERA) {
            final String cap = pendingCapture;
            pendingCapture = null;
            if (cap == null) return;
            final File f = new File(PhotoProvider.captureDir(this), cap);
            if (resultCode != RESULT_OK || !f.exists() || f.length() == 0) {
                f.delete();
                return;
            }
            importPhoto(ImageUtil.file(f), f);
        } else if (requestCode == REQ_GALLERY && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            importPhoto(() -> getContentResolver().openInputStream(uri), null);
        }
    }

    /** Verkleinert das Foto, speichert es dauerhaft und zeigt es an. */
    private void importPhoto(ImageUtil.Opener opener, File tempToDelete) {
        photoHint.setText("Foto wird geladen …");
        io.execute(() -> {
            try {
                Bitmap b = ImageUtil.load(opener, 1280);
                File out = new File(new File(getFilesDir(), "photos"), "p_" + System.currentTimeMillis() + ".jpg");
                ImageUtil.saveJpeg(b, out, 85);
                if (tempToDelete != null) tempToDelete.delete();
                main.post(() -> {
                    discardUnsavedPhoto();
                    photoPath = out.getAbsolutePath();
                    photoView.setImageBitmap(b);
                    photoHint.setVisibility(View.GONE);
                    // Direkt schätzen, wenn ein Schlüssel hinterlegt ist und noch keine Werte eingetragen sind
                    if (!Util.apiKey(this).isEmpty() && kcal.getText().toString().trim().isEmpty()) {
                        runAi();
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    showPhoto();
                    toast("Foto konnte nicht geladen werden: " + e.getMessage());
                });
            }
        });
    }

    private void showPhoto() {
        if (photoPath == null) {
            photoView.setImageDrawable(null);
            photoHint.setText("Kein Foto");
            photoHint.setVisibility(View.VISIBLE);
            return;
        }
        final String p = photoPath;
        io.execute(() -> {
            try {
                Bitmap b = ImageUtil.load(ImageUtil.file(new File(p)), 1280);
                main.post(() -> {
                    if (p.equals(photoPath)) {
                        photoView.setImageBitmap(b);
                        photoHint.setVisibility(View.GONE);
                    }
                });
            } catch (Exception ignored) {
            }
        });
    }

    // ---------------- KI ----------------

    private void runAi() {
        final String key = Util.apiKey(this);
        if (key.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Kein API-Schlüssel")
                    .setMessage("Für die KI-Schätzung brauchst du einen Anthropic API-Schlüssel. "
                            + "Du kannst ihn in den Einstellungen eintragen – oder die Kalorien selbst eingeben.")
                    .setPositiveButton("Einstellungen", (d, w) ->
                            startActivity(new Intent(this, SettingsActivity.class)))
                    .setNegativeButton("Abbrechen", null)
                    .show();
            return;
        }
        final String noteText = note.getText().toString();
        final String p = photoPath;
        if (p == null && noteText.trim().isEmpty()) {
            toast("Bitte ein Foto aufnehmen oder eine Notiz schreiben");
            return;
        }
        final String model = Util.model(this);
        setBusy(true);
        aiComment.setVisibility(View.GONE);
        io.execute(() -> {
            try {
                String b64 = null;
                if (p != null) {
                    Bitmap b = ImageUtil.load(ImageUtil.file(new File(p)), 1024);
                    b64 = ImageUtil.toBase64Jpeg(b, 85);
                    b.recycle();
                }
                ClaudeClient.Result r = ClaudeClient.estimate(key, model, b64, noteText);
                main.post(() -> {
                    setBusy(false);
                    if (!r.name.isEmpty()) name.setText(r.name);
                    kcal.setText(String.valueOf(r.kcal));
                    protein.setText(Util.num(r.protein));
                    carbs.setText(Util.num(r.carbs));
                    fat.setText(Util.num(r.fat));
                    if (!r.comment.isEmpty()) {
                        aiComment.setText("KI: " + r.comment);
                        aiComment.setVisibility(View.VISIBLE);
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    setBusy(false);
                    new AlertDialog.Builder(this)
                            .setTitle("Schätzung fehlgeschlagen")
                            .setMessage(String.valueOf(e.getMessage()))
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        });
    }

    private void setBusy(boolean busy) {
        if (isFinishing() || isDestroyed()) return;
        aiProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnAi.setEnabled(!busy);
        btnAi.setText(busy ? "Schätze …" : "✨ Kalorien mit KI schätzen");
    }

    // ---------------- Zeit, Speichern, Löschen ----------------

    private void updateTimeButton() {
        btnTime.setText("🕒 " + Util.dayLabel(Util.startOfDay(entry.ts)) + ", " + Util.time(entry.ts) + " Uhr");
    }

    private void pickTime() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(entry.ts);
        new TimePickerDialog(this, (v, h, m) -> {
            Calendar n = Calendar.getInstance();
            n.setTimeInMillis(entry.ts);
            n.set(Calendar.HOUR_OF_DAY, h);
            n.set(Calendar.MINUTE, m);
            entry.ts = n.getTimeInMillis();
            updateTimeButton();
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
    }

    private void save() {
        String n = name.getText().toString().trim();
        String nt = note.getText().toString().trim();
        String k = kcal.getText().toString().trim();
        if (n.isEmpty() && nt.isEmpty() && photoPath == null) {
            toast("Bitte Foto, Notiz oder Bezeichnung angeben");
            return;
        }
        if (k.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage("Noch keine Kalorien eingetragen. Trotzdem mit 0 kcal speichern?")
                    .setPositiveButton("Speichern", (d, w) -> doSave(n, nt))
                    .setNegativeButton("Abbrechen", null)
                    .show();
            return;
        }
        doSave(n, nt);
    }

    private void doSave(String n, String nt) {
        if (n.isEmpty()) {
            n = nt.isEmpty() ? "Mahlzeit" : (nt.length() > 40 ? nt.substring(0, 40) + "…" : nt);
        }
        entry.name = n;
        entry.note = nt;
        entry.kcal = Util.parseI(kcal.getText().toString());
        entry.protein = Util.parseD(protein.getText().toString());
        entry.carbs = Util.parseD(carbs.getText().toString());
        entry.fat = Util.parseD(fat.getText().toString());
        entry.photo = photoPath;
        Db.get(this).save(entry);
        if (originalPhoto != null && !originalPhoto.equals(photoPath)) {
            new File(originalPhoto).delete();
        }
        saved = true;
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Eintrag löschen?")
                .setPositiveButton("Löschen", (d, w) -> {
                    discardUnsavedPhoto();
                    if (originalPhoto != null) new File(originalPhoto).delete();
                    Db.get(this).delete(entry.id);
                    saved = true;
                    finish();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
