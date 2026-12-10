package app.kalorienfoto;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Schätzt Kalorien/Makros über die Anthropic Messages API (Foto und/oder Notiz). */
public final class ClaudeClient {
    private ClaudeClient() {
    }

    public static class Result {
        public String name = "";
        public int kcal;
        public double protein;
        public double carbs;
        public double fat;
        public String comment = "";
    }

    private static final String SYSTEM =
            "Du bist ein erfahrener Ernährungsberater. Du schätzt Kalorien und Makronährstoffe "
                    + "realistisch anhand von Fotos und Beschreibungen. Erkenne Lebensmittel, schätze "
                    + "Portionsgrößen anhand von Teller, Besteck und Verpackungen. Wenn Mengen unklar sind, "
                    + "nimm eine typische Portion an. Berücksichtige Öl, Saucen und Getränke, wenn erkennbar.";

    public static Result estimate(String apiKey, String model, String jpegBase64, String note) throws Exception {
        JSONArray content = new JSONArray();
        if (jpegBase64 != null) {
            JSONObject src = new JSONObject()
                    .put("type", "base64")
                    .put("media_type", "image/jpeg")
                    .put("data", jpegBase64);
            content.put(new JSONObject().put("type", "image").put("source", src));
        }

        StringBuilder p = new StringBuilder();
        p.append(jpegBase64 != null
                ? "Schätze die Nährwerte der Mahlzeit auf dem Foto."
                : "Schätze die Nährwerte der beschriebenen Mahlzeit.");
        if (note != null && !note.trim().isEmpty()) {
            p.append("\nNotiz des Nutzers (hat bei Mengen und Zutaten Vorrang vor dem Foto): ")
                    .append(note.trim());
        }
        p.append("\n\nAntworte ausschließlich mit einem JSON-Objekt, ohne weiteren Text, in genau diesem Format:\n")
                .append("{\"name\": \"kurze Bezeichnung auf Deutsch\", \"kcal\": 0, \"protein_g\": 0, ")
                .append("\"carbs_g\": 0, \"fat_g\": 0, \"comment\": \"1–2 Sätze: angenommene Portionsgröße und Unsicherheit\"}");
        content.put(new JSONObject().put("type", "text").put("text", p.toString()));

        JSONObject body = new JSONObject()
                .put("model", model)
                .put("max_tokens", 600)
                .put("system", SYSTEM)
                .put("messages", new JSONArray().put(new JSONObject()
                        .put("role", "user")
                        .put("content", content)));

        HttpURLConnection con = (HttpURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
        try {
            con.setRequestMethod("POST");
            con.setConnectTimeout(20000);
            con.setReadTimeout(90000);
            con.setDoOutput(true);
            con.setRequestProperty("content-type", "application/json");
            con.setRequestProperty("x-api-key", apiKey);
            con.setRequestProperty("anthropic-version", "2023-06-01");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            con.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream os = con.getOutputStream()) {
                os.write(bytes);
            }

            int code = con.getResponseCode();
            String resp = readAll(code >= 400 ? con.getErrorStream() : con.getInputStream());
            if (code >= 400) {
                String msg = resp;
                try {
                    msg = new JSONObject(resp).getJSONObject("error").getString("message");
                } catch (Exception ignored) {
                }
                if (code == 401) msg = "API-Schlüssel ungültig (" + msg + ")";
                throw new IOException("API-Fehler " + code + ": " + msg);
            }

            JSONArray parts = new JSONObject(resp).getJSONArray("content");
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject o = parts.getJSONObject(i);
                if ("text".equals(o.optString("type"))) text.append(o.optString("text"));
            }
            String t = text.toString();
            int s = t.indexOf('{');
            int e = t.lastIndexOf('}');
            if (s < 0 || e <= s) throw new IOException("Unerwartete Antwort: " + t);

            JSONObject j = new JSONObject(t.substring(s, e + 1));
            Result r = new Result();
            r.name = j.optString("name", "");
            r.kcal = (int) Math.round(j.optDouble("kcal", 0));
            r.protein = j.optDouble("protein_g", 0);
            r.carbs = j.optDouble("carbs_g", 0);
            r.fat = j.optDouble("fat_g", 0);
            r.comment = j.optString("comment", "");
            if (Double.isNaN(r.protein)) r.protein = 0;
            if (Double.isNaN(r.carbs)) r.carbs = 0;
            if (Double.isNaN(r.fat)) r.fat = 0;
            return r;
        } finally {
            con.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream is = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
