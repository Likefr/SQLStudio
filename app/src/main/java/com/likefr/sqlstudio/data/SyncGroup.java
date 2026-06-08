package com.likefr.sqlstudio.data;

import java.util.ArrayList;
import java.util.List;

public class SyncGroup {
    public enum GroupType {
        ADD("新增表", "#9ECE6A"),
        DROP("删除表", "#F7768E"),
        MODIFY("修改表", "#E0AF68"),
        EXTENSION("扩展", "#BB9AF7"),
        SEQUENCE("序列", "#FF9E64"),
        INDEX("索引", "#7DCFFF"),
        VIEW("视图", "#9ECE6A"),
        FUNCTION("函数", "#BB9AF7"),
        TRIGGER("触发器", "#FF9E64"),
        FK("外键", "#F7768E"),
        COMMENT("注释", "#565F89");

        public final String label;
        public final String color;
        GroupType(String label, String color) {
            this.label = label;
            this.color = color;
        }
    }

    public GroupType groupType;
    public List<SyncItem> items = new ArrayList<>();
    public boolean expanded = true;

    public SyncGroup(GroupType groupType) {
        this.groupType = groupType;
    }

    public int getCheckedCount() {
        int count = 0;
        for (SyncItem item : items) {
            if (item.checked) count++;
        }
        return count;
    }
}
