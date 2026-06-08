package com.likefr.sqlstudio.data;

public class TableField {
    public String name = "";
    public String type = "VARCHAR";
    public String length = "";
    public String key = "";        // "", "PK", "UQ"
    public boolean notNull = false;
    public String defaultValue = "";
    public String comment = "";

    public TableField() {}

    public String toSql() {
        StringBuilder sb = new StringBuilder();
        sb.append(name.isEmpty() ? "column" : name);
        sb.append(" ").append(type);
        if (!length.isEmpty()) sb.append("(").append(length).append(")");
        if (notNull) sb.append(" NOT NULL");
        if (!defaultValue.isEmpty()) sb.append(" DEFAULT ").append(defaultValue);
        return sb.toString();
    }
}
