package com.likefr.sqlstudio.data;

import java.util.ArrayList;
import java.util.List;

public class SyncDiff {

    public enum DiffType {
        ADD_TABLE("新增表", "#4CAF50"),
        DROP_TABLE("删除表", "#FF5252"),
        MODIFY_TABLE("修改表", "#FF9800");

        public final String label;
        public final String color;
        DiffType(String label, String color) { this.label = label; this.color = color; }
    }

    public enum FieldDiffType {
        ADD_FIELD("新增字段", "#4CAF50"),
        DROP_FIELD("删除字段", "#FF5252"),
        MODIFY_TYPE("类型变更", "#FF9800"),
        MODIFY_NULLABLE("非空变更", "#2196F3"),
        MODIFY_DEFAULT("默认值变更", "#9C27B0");

        public final String label;
        public final String color;
        FieldDiffType(String label, String color) { this.label = label; this.color = color; }
    }

    public static class FieldDiff {
        public FieldDiffType type;
        public String fieldName;
        public String sourceType;
        public String targetType;
        public String sourceNullable;
        public String targetNullable;
        public String sourceDefault;
        public String targetDefault;

        public String toDisplayString() {
            StringBuilder sb = new StringBuilder();
            sb.append(fieldName).append(": ");
            switch (type) {
                case ADD_FIELD:
                    sb.append("+ ").append(sourceType);
                    break;
                case DROP_FIELD:
                    sb.append("- ").append(sourceType);
                    break;
                case MODIFY_TYPE:
                    sb.append(sourceType).append(" -> ").append(targetType);
                    break;
                case MODIFY_NULLABLE:
                    sb.append(sourceNullable).append(" -> ").append(targetNullable);
                    break;
                case MODIFY_DEFAULT:
                    sb.append(sourceDefault).append(" -> ").append(targetDefault);
                    break;
            }
            return sb.toString();
        }
    }

    public String tableName;
    public DiffType diffType;
    public String sourceCreateSql;
    public String targetCreateSql;
    public List<FieldDiff> fieldDiffs = new ArrayList<>();
    public boolean expanded = false;

    public SyncDiff(String tableName, DiffType diffType) {
        this.tableName = tableName;
        this.diffType = diffType;
    }
}
