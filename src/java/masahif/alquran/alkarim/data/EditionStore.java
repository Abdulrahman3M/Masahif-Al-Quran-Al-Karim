package masahif.alquran.alkarim.data;

import android.content.res.AssetManager;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.InputStream;
import org.json.JSONArray;
import org.json.JSONException;

public final class EditionStore {
    private static final String[] FILES = {"Shamarly", "Hafs", "1422", "1439"};

    private EditionStore() {}

    public static JSONArray verses(AssetManager assets) throws IOException, JSONException {
        return read(assets, "verses.json");
    }

    public static JSONArray pages(AssetManager assets, int edition) throws IOException, JSONException {
        return read(assets, FILES[edition] + ".mushaf");
    }

    private static JSONArray read(AssetManager assets, String name) throws IOException, JSONException {
        try (InputStream input = assets.open("editions/" + name, AssetManager.ACCESS_STREAMING);
             InputStreamReader reader = new InputStreamReader(input, "UTF-8")) {
            char[] buffer = new char[16384];
            StringBuilder text = new StringBuilder();
            int count;
            while ((count = reader.read(buffer)) != -1) text.append(buffer, 0, count);
            return new JSONArray(text.toString());
        }
    }
}