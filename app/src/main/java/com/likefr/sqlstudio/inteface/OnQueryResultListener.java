package com.likefr.sqlstudio.inteface;


import java.util.List;
import java.util.Map;

// 回调接口
public interface OnQueryResultListener<T> {
    void onResult(List<T> data);
    void onError(Exception exception);
}
