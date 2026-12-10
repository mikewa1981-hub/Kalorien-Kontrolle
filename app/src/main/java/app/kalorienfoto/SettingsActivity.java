package app.kalorienfoto;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private EditText goal, apiKey, model;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);

        goal = findViewById(R.id.goal);
        apiKey = findViewById(R.id.apiKey);
        model = findViewById(R.id.model);

        if (state == null) {
            goal.setText(String.valueOf(Util.goal(this)));
            apiKey.setText(Util.apiKey(this));
            model.setText(Util.model(this));
        }

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            int g = Util.parseI(goal.getText().toString());
            if (g < 500 || g > 10000) {
                Toast.makeText(this, "Bitte ein Tagesziel zwischen 500 und 10.000 kcal eingeben", Toast.LENGTH_LONG).show();
                return;
            }
            Util.prefs(this).edit()
                    .putInt("goal", g)
                    .putString("api_key", apiKey.getText().toString().trim())
                    .putString("model", model.getText().toString().trim())
                    .apply();
            Toast.makeText(this, "Gespeichert", Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}
