package com.likefr.sqlstudio.data;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class ConnectionManager {
    private static final String PREFS_NAME = "sql_studio_connections";
    private static final String KEY = "connections";
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public ConnectionManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public List<DatabaseConnection> getConnections() {
        String json = prefs.getString(KEY, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<DatabaseConnection>>() {}.getType();
        List<DatabaseConnection> list = gson.fromJson(json, type);
        return list != null ? list : new ArrayList<>();
    }

    public void saveConnections(List<DatabaseConnection> list) {
        prefs.edit().putString(KEY, gson.toJson(list)).apply();
    }

    public void addConnection(DatabaseConnection conn) {
        List<DatabaseConnection> list = new ArrayList<>(getConnections());
        list.add(conn);
        saveConnections(list);
    }

    public void updateConnection(int index, DatabaseConnection conn) {
        List<DatabaseConnection> list = new ArrayList<>(getConnections());
        if (index >= 0 && index < list.size()) {
            list.set(index, conn);
            saveConnections(list);
        }
    }

    public void deleteConnection(int index) {
        List<DatabaseConnection> list = new ArrayList<>(getConnections());
        if (index >= 0 && index < list.size()) {
            list.remove(index);
            saveConnections(list);
        }
    }

    public DatabaseConnection getConnectionById(String id) {
        for (DatabaseConnection c : getConnections()) {
            if (c.getId().equals(id)) return c;
        }
        return null;
    }
}
