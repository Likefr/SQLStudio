package com.likefr.sqlstudio.data;

import java.util.ArrayList;
import java.util.List;

public class ErTableNode {
    public String tableName;
    public float x;
    public float y;
    public float width;   // 由外部调用 measure(textPaint) 设置
    public float height;
    public List<ErColumn> columns = new ArrayList<>();

    // 预计算的文本宽度（由 ErDiagramView 设置）
    public float measuredHeaderWidth;
    public float[] measuredColumnWidths;   // [colNameWidth, dataTypeWidth]
    public float[] measuredKeyWidths;      // PK/FK badge width

    public ErTableNode(String tableName) {
        this.tableName = tableName;
    }

    /**
     * 纯计算高度；宽度由 ErDiagramView.measureNodes() 根据实际 Paint 测量后设置
     */
    public void measureHeight(float dp) {
        height = 28f * dp + columns.size() * 22f * dp + 4f * dp;
    }
}
