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

    public String getJdbcUrl() {
        return "jdbc:postgresql://" + host + ":" + port + "/" + database;
    }

    public String getDisplayHost() {
        return host + ":" + port;
    }
}
