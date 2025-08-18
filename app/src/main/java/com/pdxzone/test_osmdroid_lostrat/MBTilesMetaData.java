package com.pdxzone.test_osmdroid_lostrat;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import org.osmdroid.util.BoundingBox;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class MBTilesMetaData {

    private static final String TAG = "MBTilesMetaData";
    private static final boolean DEBUG = true;

    private final SQLiteDatabase mDatabase;

    public MBTilesMetaData(File file) {
        this.mDatabase = SQLiteDatabase.openDatabase(file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
    }

    public Map<String, String> getMetaDataAll() {
        Map<String, String> metaData = new HashMap<>();
        final String MY_QUERY = "SELECT name, value FROM metadata;";
        try (Cursor cursor = this.mDatabase.rawQuery(MY_QUERY, null)) {
            cursor.moveToFirst();
            while (!cursor.isAfterLast()) {
                String name = cursor.getString(cursor.getColumnIndexOrThrow("name"));
                String value = cursor.getString(cursor.getColumnIndexOrThrow("value"));
                metaData.put(name, value);
                if (DEBUG) Log.e(TAG, "name value: " + name + " " + value);
                cursor.moveToNext();
            }
            return metaData;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public BoundingBox getBounds() {
        Map<String, String> metadata = getMetaDataAll();
        if (metadata != null && metadata.containsKey("bounds")) {
            String[] boundsParts = metadata.get("bounds").split(",");
            if (boundsParts.length == 4) {
                double west = Double.parseDouble(boundsParts[0]);
                double south = Double.parseDouble(boundsParts[1]);
                double east = Double.parseDouble(boundsParts[2]);
                double north = Double.parseDouble(boundsParts[3]);
                return new BoundingBox(north, east, south, west);
            }
        }
        return null;
    }

    public void close() {
        if (mDatabase != null) {
            mDatabase.close();
        }
    }

    public int getMinZoom() {
        Map<String, String> metadata = getMetaDataAll();
        if (metadata != null && metadata.containsKey("minzoom")) {
            return Integer.parseInt(metadata.get("minzoom"));
        }
        return 0;
    }

    public int getMaxZoom() {
        Map<String, String> metadata = getMetaDataAll();
        if (metadata != null && metadata.containsKey("maxzoom")) {
            return Integer.parseInt(metadata.get("maxzoom"));
        }
        return 22;
    }
    public String getFormat() {
        Map<String, String> metadata = getMetaDataAll();
        if (metadata != null && metadata.containsKey("format")) {
            return metadata.get("format");
        }
        return null;
    }
}
