package com.likefr.sqlstudio.inteface;

public interface OnConnectResultListener {
    void onSuccess();
    void onError(Exception e);
}
