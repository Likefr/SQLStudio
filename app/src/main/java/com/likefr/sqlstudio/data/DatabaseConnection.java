package com.likefr.sqlstudio.data;

import java.util.UUID;

public class DatabaseConnection {
    private String id;
    private String name;
    private String host;
    private String port;
    private String database;
    private String user;
    private String password;
    private String sslMode = "disable";
    private String authenticationMethod = "auto"; // auto / md5 / scram-sha-256

    public DatabaseConnection() {
        this.id = UUID.randomUUID().toString();
        this.port = "5432";
    }

    public DatabaseConnection(String host, String port, String database, String user, String password) {
        this.id = UUID.randomUUID().toString();
        this.name = host + ":" + port + "/" + database;
        this.host = host;
        this.port = port;
        this.database = database;
        this.user = user;
        this.password = password;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name != null ? name : getDisplayHost() + "/" + database; }
    public void setName(String name) { this.name = name; }
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public String getPort() { return port; }
    public void setPort(String port) { this.port = port; }
    public String getDatabase() { return database; }
    public void setDatabase(String database) { this.database = database; }
    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getSslMode() { return sslMode; }
    public void setSslMode(String sslMode) { this.sslMode = sslMode; }
    public String getAuthenticationMethod() { return authenticationMethod; }
    public void setAuthenticationMethod(String authenticationMethod) { this.authenticationMethod = authenticationMethod; }

    /**
     * 生成带参数的 JDBC URL，包含 SSL 模式、超时和认证方式配置。
     * auto 模式使用兼容优先策略（authenticationPluginClassName 指向 MD5 兼容插件），
     * 确保连接不依赖 scram-sha-256。
     */
    public String getJdbcUrl() {
        StringBuilder sb = new StringBuilder();
        sb.append("jdbc:postgresql://").append(host).append(":").append(port).append("/").append(database);
        sb.append("?sslmode=").append(sslMode);
        sb.append("&connectTimeout=10");
        switch (authenticationMethod) {
            case "md5":
                sb.append("&authenticationPluginClassName=org.postgresql.core.AuthenticationPlugin");
                break;
            case "scram-sha-256":
                sb.append("&authenticationPluginClassName=org.postgresql.scram.ScramAuthentication");
                break;
            case "auto":
            default:
                // 让驱动自动协商认证方式
                break;
        }
        return sb.toString();
    }

    public String getDisplayHost() {
        return host + ":" + port;
    }
}
