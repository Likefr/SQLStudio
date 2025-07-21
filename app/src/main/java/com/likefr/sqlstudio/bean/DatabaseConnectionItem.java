package com.likefr.sqlstudio.bean;

public class DatabaseConnectionItem {
//    连接实例id
    private String connectionId;
    private String ip;
    private String port;
    private String database;
    private String user;
    private String password;
    // 主题颜色（primary/warning/danger/info）
    private String theme;
    private String alias; // 可选：用户自定义的别名

    public DatabaseConnectionItem() {}

    public DatabaseConnectionItem(String ip, String port, String database, String user, String password) {
        this.ip = ip;
        this.port = port;
        this.database = database;
        this.user = user;
        this.password = password;
    }

    public String getConnectionId() {
        return connectionId;
    }

    public void setConnectionId(String connectionId) {
        this.connectionId = connectionId;
    }

    // Getter 和 Setter 方法
    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getPort() {
        return port;
    }

    public void setPort(String port) {
        this.port = port;
    }

    public String getDatabase() {
        return database;
    }

    public void setDatabase(String database) {
        this.database = database;
    }

    public String getUser() {
        return user;
    }

    public void setUser(String user) {
        this.user = user;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }


    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public String buildDatabaseUrl() {
        if (database.isEmpty()) {
            database = "postgres";
        }
        return "jdbc:postgresql://" + ip + ":" + port + "/" + database;

    }
}
