package com.likefr.sqlstudio.inteface;

public interface OnExportResultListener {
    void onSuccess(String filePath);
    void onError(Exception e);
}
