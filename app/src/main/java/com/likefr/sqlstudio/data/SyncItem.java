package com.likefr.sqlstudio.data;

import java.util.ArrayList;
import java.util.List;

public class SyncItem {
    public String tableName;
    public boolean checked = true;
    public boolean expanded = false;
    public SyncGroup.GroupType diffType;
    public List<SyncField> fields = new ArrayList<>();
    public String sourceDdl = "";
    public String targetDdl = "";
    public String syncSql = "";

    public int getCheckedFieldCount() {
        int count = 0;
        for (SyncField f : fields) {
            if (f.checked) count++;
        }
        return count;
    }

    public void setAllChecked(boolean checked) {
        this.checked = checked;
        for (SyncField f : fields) {
            f.checked = checked;
        }
    }
}
