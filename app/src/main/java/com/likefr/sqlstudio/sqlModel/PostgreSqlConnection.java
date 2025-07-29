package com.likefr.sqlstudio.sqlModel;

import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import com.likefr.sqlstudio.bean.DatabaseConnectionItem;
import com.likefr.sqlstudio.inteface.OnConnectResultListener;
import com.likefr.sqlstudio.inteface.OnExportResultListener;
import com.likefr.sqlstudio.inteface.OnQueryResultListener;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PostgreSqlConnection {
    // 连接信息
    private final DatabaseConnectionItem databaseConnection;
    private Connection conn;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);


    public PostgreSqlConnection(DatabaseConnectionItem databaseConnectionItem) {
        databaseConnection = databaseConnectionItem;
    }

    public DatabaseConnectionItem getDatabaseConnection() {
        return databaseConnection;
    }

    /**
     * 异步连接数据库，并通过回调通知结果 todo改成可以多个连接
     */
    public void connect(OnConnectResultListener listener) {
        databaseConnection.setConnectionId(UUID.randomUUID().toString());
        executor.execute(() -> {
            try {
                // 使用适配 Android 的驱动类名
                Class.forName("org.postgresql.Driver");

                Properties props = new Properties();
                props.setProperty("user", databaseConnection.getUser());
                props.setProperty("password", databaseConnection.getPassword());
                props.setProperty("connectTimeout", "5");

                String url = databaseConnection.buildDatabaseUrl();
                conn = DriverManager.getConnection(url, props);
                conn.setAutoCommit(false);

                if (conn != null && !conn.isClosed()) {
                    new Handler(Looper.getMainLooper()).post(() -> listener.onSuccess(databaseConnection));
                    return;
                }

            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> listener.onError(e));
            }
        });
    }

    /**
     * 测试数据库连接是否成功
     */
    public void testConnection(OnConnectResultListener listener) {
        executor.execute(() -> {
            Connection testConn = null;
            try {
                Class.forName("org.postgresql.Driver");

                Properties props = new Properties();
                props.setProperty("user", databaseConnection.getUser());
                props.setProperty("password", databaseConnection.getPassword());
                props.setProperty("connectTimeout", "5");

                String url = databaseConnection.buildDatabaseUrl();
                testConn = DriverManager.getConnection(url, props);

                if (testConn != null && !testConn.isClosed()) {
                    new Handler(Looper.getMainLooper()).post(()->listener.onSuccess(databaseConnection));
                    return;
                }

            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> listener.onError(e));
            } finally {
                if (testConn != null) {
                    try {
                        testConn.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        });
    }


    public void closeDataBase() {
        executor.execute(() -> {
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }finally {
                    conn = null;
                }
            }
        });
    }


    /*获取当前连接唯一id*/
    public String getConnectionId() {
        return databaseConnection.getConnectionId();
    }
    /**
     * 执行任意 SELECT SQL 并返回结果集
     */
    public void testQuery(OnQueryResultListener listener, String execSql) {
        executor.execute(() -> {
            List<Map<String, Object>> dataList = new ArrayList<>();

            try {
                Statement statement = conn.createStatement();
                ResultSet resultSet = statement.executeQuery(execSql);

                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();

                while (resultSet.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        String columnName = metaData.getColumnName(i);
                        Object value = resultSet.getObject(i);
                        row.put(columnName, value);
                    }
                    dataList.add(row);
                }

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onResult(dataList);
                    }
                });

            } catch (SQLException e) {
                // 事务回滚，并处理可能的异常
                if (Objects.nonNull(conn)) {
                    try {
                        if (!conn.isClosed() && !conn.getAutoCommit()) {
                            conn.rollback();
                        }
                    } catch (SQLException rollbackEx) {
                        rollbackEx.printStackTrace();
                    }
                }

                e.printStackTrace();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onError(e);
                    }
                });
            }
        });
    }

    /**
 * 执行任意 SQL 语句，自动判断是查询还是更新操作
 */
public void executeSQL(OnQueryResultListener listener, String execSql) {
    executor.execute(() -> {
        try {
            Statement statement = conn.createStatement();

            String trimmedSql = execSql.trim().toUpperCase();

            if (trimmedSql.startsWith("SELECT")) {
                // 处理查询语句
                ResultSet resultSet = statement.executeQuery(execSql);
                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();

                List<Map<String, Object>> dataList = new ArrayList<>();
                while (resultSet.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        String columnName = metaData.getColumnName(i);
                        Object value = resultSet.getObject(i);
                        row.put(columnName, value);
                    }
                    dataList.add(row);
                }

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onResult(dataList);
                    }
                });
            } else {
                // 处理更新语句 (INSERT, UPDATE, DELETE等)
                int updateCount = statement.executeUpdate(execSql);

                // 提交事务
                conn.commit();

                // 返回影响的行数
                List<Map<String, Object>> result = new ArrayList<>();
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("updateCount", updateCount);
                result.add(row);

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onResult(result);
                    }
                });
            }

        } catch (SQLException e) {
            // 事务回滚
            if (Objects.nonNull(conn)) {
                try {
                    if (!conn.isClosed() && !conn.getAutoCommit()) {
                        conn.rollback();
                    }
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }

            e.printStackTrace();
            new Handler(Looper.getMainLooper()).post(() -> {
                if (listener != null) {
                    listener.onError(e);
                }
            });
        }
    });
}

    /**
     * 导出查询结果为 CSV 文件
     *
     * @param sql
     */
    public void exportToCSV(String sql, String fileName, OnExportResultListener listener) {
        executor.execute(() -> {
            List<Map<String, Object>> dataList = new ArrayList<>();
            try {
                Statement statement = conn.createStatement();
                ResultSet resultSet = statement.executeQuery(sql);

                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();

                // 获取列名
                List<String> columnNames = new ArrayList<>();
                for (int i = 1; i <= columnCount; i++) {
                    columnNames.add(metaData.getColumnName(i));
                }

                // 读取数据
                while (resultSet.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        row.put(columnNames.get(i - 1), resultSet.getObject(i));
                    }
                    dataList.add(row);
                }

                // 构建 CSV 内容
                StringBuilder csv = new StringBuilder();
                // 添加表头
                csv.append(String.join(",", columnNames)).append("\n");

                // 添加每一行数据
                for (Map<String, Object> row : dataList) {
                    List<String> values = new ArrayList<>();
                    for (String col : columnNames) {
                        Object value = row.get(col);
                        values.add(value != null ? "\"" + value.toString().replace("\"", "\"\"") + "\"" : "");
                    }
                    csv.append(String.join(",", values)).append("\n");
                }

                // 写入文件
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS), "db_export");
                if (!dir.exists()) {
                    dir.mkdirs();
                }
                File file = new File(dir, fileName + ".csv");

                BufferedWriter writer = new BufferedWriter(new FileWriter(file));
                writer.write(csv.toString());
                writer.close();

                // 回调主线程
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onSuccess(file.getAbsolutePath());
                    }
                });

            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onError(e);
                    }
                });
            }
        });
    }


    /**
     * 将指定表导出为标准 SQL 文件（CREATE TABLE + INSERT INTO）
     */
    public void exportTableToSQL(String tableName, String fileName, OnExportResultListener listener) {
        executor.execute(() -> {
            try {
                StringBuilder sqlBuilder = new StringBuilder();

                // 1. 构造 CREATE TABLE 语句
                String createTableSQL = generateCreateTableSQL(tableName);
                if (createTableSQL == null || createTableSQL.isEmpty()) {
                    throw new Exception("无法获取表结构: " + tableName);
                }
                sqlBuilder.append(createTableSQL).append("\n\n");

                // 2. 构造 INSERT INTO 语句
                String insertDataSQL = generateInsertDataSQL(tableName);
                if (insertDataSQL != null && !insertDataSQL.isEmpty()) {
                    sqlBuilder.append(insertDataSQL).append("\n");
                }

                // 3. 写入文件
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS), "db_export");
                if (!dir.exists()) {
                    dir.mkdirs();
                }
                File file = new File(dir, fileName + ".sql");

                BufferedWriter writer = new BufferedWriter(new FileWriter(file));
                writer.write(sqlBuilder.toString());
                writer.close();

                // 回调主线程
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onSuccess(file.getAbsolutePath());
                    }
                });

            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (listener != null) {
                        listener.onError(e);
                    }
                });
            }
        });
    }


    /**
     * 生成带字段注释、主键、默认值、表级注释的 CREATE TABLE 语句
     */
    private String generateCreateTableSQL(String tableName) throws SQLException {
        StringBuilder createTable = new StringBuilder();
        createTable.append("CREATE TABLE IF NOT EXISTS ").append(tableName).append(" (\n");

        Statement stmt = conn.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY);
        String sql = "SELECT a.attname AS column_name, "
                + "pg_catalog.format_type(a.atttypid, a.atttypmod) AS data_type, "
                + "a.attnotnull AS is_nullable, "
                + "col_description(a.attrelid, a.attnum) AS column_comment, "
                + "a.atthasdef AS has_default, "
                + "pg_get_expr(d.adbin, d.adrelid) AS default_value "
                + "FROM pg_catalog.pg_attribute a "
                + "LEFT JOIN pg_catalog.pg_attrdef d ON a.attrelid = d.adrelid AND a.attnum = d.adnum "
                + "JOIN pg_catalog.pg_class c ON a.attrelid = c.oid "
                + "WHERE c.relname = '" + tableName + "' AND a.attnum > 0 AND NOT a.attisdropped "
                + "ORDER BY a.attnum;";

        ResultSet rs = stmt.executeQuery(sql);

        List<String> columnDefs = new ArrayList<>();
        Map<String, String> columnComments = new HashMap<>();  // 用于保存字段注释

        while (rs.next()) {
            String colName = rs.getString("column_name");
            String dataType = rs.getString("data_type");
            boolean notNull = rs.getBoolean("is_nullable");
            String comment = rs.getString("column_comment");
            boolean hasDefault = rs.getBoolean("has_default");
            String defaultValue = rs.getString("default_value");

            StringBuilder columnDef = new StringBuilder();
            columnDef.append("    ").append(colName).append(" ").append(dataType);

            if (notNull) {
                columnDef.append(" NOT NULL");
            }

            if (hasDefault && defaultValue != null && !defaultValue.isEmpty()) {
                columnDef.append(" DEFAULT ").append(defaultValue);
            }

            // 行内注释
            if (comment != null && !comment.isEmpty()) {
                columnDef.append(" -- ").append(comment);
                columnComments.put(colName, comment);  // 保存字段注释
            }

            columnDefs.add(columnDef.toString());
        }

        // 拼接字段定义（逗号在下一行处理）
        for (int i = 0; i < columnDefs.size(); i++) {
            createTable.append(columnDefs.get(i));
            if (i < columnDefs.size() - 1) {
                createTable.append(",");
            }
            createTable.append("\n");
        }

        createTable.append(");\n\n");


        // 获取表级注释
        String getTableCommentSQL = "SELECT pg_catalog.obj_description(c.oid, 'pg_class') AS table_comment "
                + "FROM pg_catalog.pg_class c "
                + "JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace "
                + "WHERE c.relname = '" + tableName + "' AND n.nspname = 'public';";

        ResultSet rsTableComment = stmt.executeQuery(getTableCommentSQL);
        if (rsTableComment.next()) {
            String tableComment = rsTableComment.getString("table_comment");
            if (tableComment != null && !tableComment.isEmpty()) {
                createTable.append("COMMENT ON TABLE ").append(tableName)
                        .append(" IS '").append(tableComment.replace("'", "''")).append("';\n");
            }
        }


        // 获取主键字段
        String getPKSQL = "SELECT a.attname AS column_name "
                + "FROM pg_index i "
                + "JOIN pg_attribute a ON a.attnum = ANY(i.indkey) AND a.attrelid = i.indrelid "
                + "WHERE i.indrelid = '" + tableName + "'::regclass AND i.indisprimary;";

        ResultSet rsPK = stmt.executeQuery(getPKSQL);
        if (rsPK.next()) {
            String pkColumn = rsPK.getString("column_name");
            createTable.append("ALTER TABLE ONLY ").append(tableName)
                    .append(" ADD CONSTRAINT ").append(tableName).append("_pkey PRIMARY KEY (")
                    .append(pkColumn).append(");\n");
        }

        // 添加 COMMENT ON COLUMN（从 columnComments 中读取）
        for (Map.Entry<String, String> entry : columnComments.entrySet()) {
            String colName = entry.getKey();
            String comment = entry.getValue();
            if (comment != null && !comment.isEmpty()) {
                createTable.append("COMMENT ON COLUMN ").append(tableName)
                        .append(".").append(colName)
                        .append(" IS '").append(comment.replace("'", "''")).append("';\n");
            }
        }

        stmt.close();

        return createTable.toString();
    }


    private String generateInsertDataSQL(String tableName) throws SQLException {
        StringBuilder insertSQL = new StringBuilder();

        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery("SELECT * FROM " + tableName);

        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        List<String> columnNames = new ArrayList<>();
        List<Integer> columnTypes = new ArrayList<>(); // 存储每个字段的 SQL 类型
        for (int i = 1; i <= columnCount; i++) {
            columnNames.add(metaData.getColumnName(i));
            columnTypes.add(metaData.getColumnType(i)); // 获取字段类型
        }

        while (rs.next()) {
            insertSQL.append("INSERT INTO ").append(tableName).append(" (")
                    .append(String.join(", ", columnNames)).append(") VALUES (");

            List<String> values = new ArrayList<>();
            for (int i = 1; i <= columnCount; i++) {
                Object value = rs.getObject(i);
                int sqlType = columnTypes.get(i - 1);

                if (value == null) {
                    values.add("NULL");
                } else if (value instanceof String) {
                    values.add("'" + value.toString().replace("'", "''") + "'");
                } else if (sqlType == Types.TIMESTAMP || sqlType == Types.DATE || sqlType == Types.TIME) {
                    // ✅ 对时间类型加单引号
                    values.add("'" + value.toString() + "'");
                } else {
                    values.add(value.toString());
                }
            }

            insertSQL.append(String.join(", ", values)).append(");\n");
        }

        return insertSQL.toString();
    }


}
