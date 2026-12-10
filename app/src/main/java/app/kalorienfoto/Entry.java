package app.kalorienfoto;

/** Ein Mahlzeit-Eintrag. */
public class Entry {
    public long id = -1;
    public long ts;
    public String name = "";
    public String note = "";
    public int kcal;
    public double protein;
    public double carbs;
    public double fat;
    /** Absoluter Pfad zum gespeicherten Foto oder null. */
    public String photo;
}
