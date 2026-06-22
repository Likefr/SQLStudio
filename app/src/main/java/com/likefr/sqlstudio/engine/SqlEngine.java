package com.likefr.sqlstudio.engine;

import com.likefr.sqlstudio.data.DatabaseConnection;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SqlEngine {

    public static class QueryResult {
        public final List<String> columns;
        public final List<List<String>> rows;
        public final int rowCount;
        public final int affectedRows;
        public final String error;
        public final long executionTimeMs;

        private QueryResult(List<String> columns, List<List<String>> rows, int rowCount,
                            int affectedRows, String error, long ms) {
            this.columns = columns; this.rows = rows; this.rowCount = rowCount;
            this.affectedRows = affectedRows; this.error = error; this.executionTimeMs = ms;
        }

        public boolean isSuccess() { return error == null; }

        public static QueryResult success(List<String> cols, List<List<String>> rows, long ms) {
            return new QueryResult(cols, rows, rows.size(), 0, null, ms);
        }
        public static QueryResult affected(int n, long ms) {
            return new QueryResult(new ArrayList<>(), new ArrayList<>(), 0, n, null, ms);
        }
        public static QueryResult error(String msg, long ms) {
            return new QueryResult(new ArrayList<>(), new ArrayList<>(), 0, 0, msg, ms);
        }
    }

    public interface QueryCallback { void onResult(QueryResult r); }
    public interface ConnectCallback { void onSuccess(); void onError(Exception e); }

    private Connection jdbc;
    private final DatabaseConnection config;

    public SqlEngine(DatabaseConnection config) { this.config = config; }

    public boolean isConnected() {
        try { return jdbc != null && jdbc.isValid(5); } catch (Exception e) { return false; }
    }

    public void connect(ConnectCallback cb) {
        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                jdbc = DriverManager.getConnection(config.getJdbcUrl(), config.getUser(), config.getPassword());
                cb.onSuccess();
            } catch (Exception e) { cb.onError(e); }
        }).start();
    }

    public void testConnection(ConnectCallback cb) {
        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                Connection c = DriverManager.getConnection(config.getJdbcUrl(), config.getUser(), config.getPassword());
                c.close();
                cb.onSuccess();
            } catch (Exception e) { cb.onError(e); }
        }).start();
    }

    public void execute(String sql, QueryCallback cb) {
        new Thread(() -> {
            long start = System.currentTimeMillis();
            try {
                if (jdbc == null) { cb.onResult(QueryResult.error("未连接", 0)); return; }
                Statement stmt = jdbc.createStatement();
                String t = sql.trim();
                QueryResult r;
                if (t.equalsIgnoreCase("\\dt")) {
                    ResultSet rs = jdbc.getMetaData().getTables(null, "public", null, new String[]{"TABLE"});
                    r = parse(rs, start);
                } else if (t.toLowerCase().startsWith("\\d ")) {
                    r = describe(t.substring(3).trim(), start);
                } else if (stmt.execute(sql)) {
                    r = parse(stmt.getResultSet(), start);
                } else {
                    r = QueryResult.affected(stmt.getUpdateCount(), System.currentTimeMillis() - start);
                }
                cb.onResult(r);
            } catch (Exception e) {
                cb.onResult(QueryResult.error(e.getMessage(), System.currentTimeMillis() - start));
            }
        }).start();
    }

    private QueryResult parse(ResultSet rs, long start) throws Exception {
        ResultSetMetaData m = rs.getMetaData();
        int n = m.getColumnCount();
        List<String> cols = new ArrayList<>();
        List<List<String>> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) cols.add(m.getColumnLabel(i));
        while (rs.next()) {
            List<String> row = new ArrayList<>();
            for (int i = 1; i <= n; i++) { String v = rs.getString(i); row.add(v != null ? v : "NULL"); }
            rows.add(row);
        }
        rs.close();
        return QueryResult.success(cols, rows, System.currentTimeMillis() - start);
    }

    private QueryResult describe(String table, long start) {
        try {
            List<String> cols = new ArrayList<>(); cols.add("列名"); cols.add("类型"); cols.add("可为空"); cols.add("默认值");
            List<List<String>> rows = new ArrayList<>();
            ResultSet rs = jdbc.getMetaData().getColumns(null, "public", table, null);
            while (rs.next()) {
                List<String> r = new ArrayList<>();
                r.add(rs.getString("COLUMN_NAME")); r.add(rs.getString("TYPE_NAME"));
                r.add(rs.getString("IS_NULLABLE")); r.add(rs.getString("COLUMN_DEF"));
                rows.add(r);
            }
            rs.close();
            return new QueryResult(cols, rows, rows.size(), 0, null, System.currentTimeMillis() - start);
        } catch (Exception e) { return QueryResult.error(e.getMessage(), System.currentTimeMillis() - start); }
    }

    public Connection getConnection() { return jdbc; }

    public void disconnect() {
        try { if (jdbc != null) jdbc.close(); } catch (Exception ignored) {}
        jdbc = null;
    }
}
