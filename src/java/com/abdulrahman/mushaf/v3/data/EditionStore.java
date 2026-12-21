package com.abdulrahman.mushaf.v3.data;

import android.content.res.AssetManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.json.JSONArray;
import org.json.JSONException;

public final class EditionStore {
    private static final String[] FILES = {"Shamarly", "Hafs", "1422", "1439"};

    private EditionStore() {}

    public static JSONArray read(AssetManager assets, int edition) throws IOException, JSONException {
        try (InputStream input = assets.open(FILES[edition] + ".mushaf");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new JSONArray(output.toString("UTF-8"));
        }
    }
}