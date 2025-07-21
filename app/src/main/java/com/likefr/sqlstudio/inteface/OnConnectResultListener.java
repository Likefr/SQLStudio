package com.likefr.sqlstudio.inteface;

import com.likefr.sqlstudio.bean.DatabaseConnectionItem;

public interface OnConnectResultListener {
    void onSuccess(DatabaseConnectionItem item);
    void onError(Exception e);
}
