package com.likefr.sqlstudio.data;

public class SyncField {
    public enum DiffType {
        ADD_FIELD("新增", "#9ECE6A"),
        DROP_FIELD("删除", "#F7768E"),
        MODIFY_TYPE("类型", "#E0AF68"),
        MODIFY_NULLABLE("非空", "#7AA2F7"),
        MODIFY_DEFAULT("默认值", "#BB9AF7");

        public final String label;
        public final String color;
        DiffType(String label, String color) {
            this.label = label;
            this.color = color;
        }
    }

    public String fieldName;
    public DiffType diffType;
    public boolean checked = true;
    public String sourceType = "";
    public String targetType = "";
    public String sourceNullable = "";
    public String targetNullable = "";
    public String sourceDefault = "";
    public String targetDefault = "";

    public String getDetail() {
        switch (diffType) {
            case ADD_FIELD:
                return "+" + sourceType;
            case DROP_FIELD:
                return "-" + sourceType;
            case MODIFY_TYPE:
                return sourceType + " → " + targetType;
            case MODIFY_NULLABLE:
                return (sourceNullable != null ? sourceNullable : "?") + " → " + (targetNullable != null ? targetNullable : "?");
            case MODIFY_DEFAULT:
                return String.valueOf(sourceDefault) + " → " + String.valueOf(targetDefault);
            default:
                return "";
        }
    }
}
