package com.likefr.sqlstudio.data;

public class ErColumn {
    public String columnName;
    public String dataType;
    public boolean isPrimaryKey;
    public boolean isForeignKey;

    public ErColumn(String columnName, String dataType) {
        this.columnName = columnName;
        this.dataType = dataType;
    }
}
