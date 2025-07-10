package com.likefr.sqlstudio.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.likefr.sqlstudio.sqlModel.PostgreSql;

import java.util.List;

public class DBConfigManager {

    private static final String PREFS_NAME = "db_prefs";
    private static final String KEY_LAST_CONFIG = "last_db_config";
    private static final String KEY_HISTORY_LIST = "db_history_list";

    private SharedPreferences sharedPreferences;

    public DBConfigManager(Context context) {
        sharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // ====== 保存最近一次连接配置 ======
    public void saveLastConnectionConfig() {
        JSONObject config = new JSONObject();
        config.put("ip", PostgreSql.ip);
        config.put("port", PostgreSql.port);
        config.put("database", PostgreSql.database);
        config.put("user", PostgreSql.user);
        config.put("password", PostgreSql.pw);

        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_LAST_CONFIG, config.toJSONString());
        editor.apply();
    }

    // ====== 获取上次保存的连接配置 ======
    public JSONObject getLastConnectionConfig() {
        String json = sharedPreferences.getString(KEY_LAST_CONFIG, null);
        return JSON.parseObject(json);
    }

    // ====== 添加一条历史记录 ======
    public void addHistoryConnection(JSONObject config) {
        List<JSONObject> historyList = getHistoryConnectionList();

        // 防止重复添加
//        boolean exists = false;
//        for (JSONObject item : historyList) {
//            if (item.getString("ip").equals(config.getString("ip")) &&
//                item.getString("port").equals(config.getString("port")) &&
//                item.getString("database").equals(config.getString("database"))) {
//                exists = true;
//                break;
//            }
//        }
//
//        if (!exists) {
            historyList.add(0, config); // 插入到最前面
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString(KEY_HISTORY_LIST, JSON.toJSONString(historyList));
            editor.apply();
//        }
    }

    // ====== 更新历史记录中的一项 ======
    public void updateHistoryConnection(int index, JSONObject newConfig) {
        List<JSONObject> historyList = getHistoryConnectionList();

        if (index >= 0 && index < historyList.size()) {
            historyList.set(index, newConfig);

            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString(KEY_HISTORY_LIST, JSON.toJSONString(historyList));
            editor.apply();
        }
    }

    // ====== 获取所有历史连接记录 ======
    public List<JSONObject> getHistoryConnectionList() {
        String json = sharedPreferences.getString(KEY_HISTORY_LIST, "[]");
        return JSON.parseArray(json, JSONObject.class);
    }

    // ====== 清除所有历史记录 ======
    public void clearHistoryConnections() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.remove(KEY_HISTORY_LIST);
        editor.apply();
    }
}
