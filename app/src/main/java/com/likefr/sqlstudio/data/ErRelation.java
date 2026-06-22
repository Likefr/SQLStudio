package com.likefr.sqlstudio.data;

public class ErRelation {
    public String fromTable;
    public String fromColumn;
    public String toTable;
    public String toColumn;

    public ErRelation(String fromTable, String fromColumn, String toTable, String toColumn) {
        this.fromTable = fromTable;
        this.fromColumn = fromColumn;
        this.toTable = toTable;
        this.toColumn = toColumn;
    }
}
