package com.likefr.sqlstudio.common;

import com.likefr.sqlstudio.sqlModel.PostgreSqlConnection;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 全局数据库连接池管理器（单例）
 */
public class DatabaseConnectionManager {

    private static volatile DatabaseConnectionManager instance;

    // 连接池：connectionId -> connection
    private final Map<String, PostgreSqlConnection> connectionPool = new ConcurrentHashMap<>();

    private DatabaseConnectionManager() {}

    public static DatabaseConnectionManager getInstance() {
        if (instance == null) {
            synchronized (DatabaseConnectionManager.class) {
                if (instance == null) {
                    instance = new DatabaseConnectionManager();
                }
            }
        }
        return instance;
    }

    /**
     * 添加新连接到池中
     */
    public void addConnection(PostgreSqlConnection conn) {
        connectionPool.put(conn.getConnectionId(), conn);
    }

    /**
     * 获取指定连接
     */
    public PostgreSqlConnection getConnection(String connectionId) {
        return connectionPool.get(connectionId);
    }

    /**
     * 移除指定连接
     */
    public void removeConnection(String connectionId) {
        PostgreSqlConnection conn = connectionPool.remove(connectionId);
        if (conn != null) {
            conn.closeDataBase();
        }
    }

    /**
     * 检查连接是否存在
     */
    public boolean containsConnection(String connectionId) {
        if (connectionId == null) {
            return false;
        }
        return connectionPool.containsKey(connectionId);
    }
}
