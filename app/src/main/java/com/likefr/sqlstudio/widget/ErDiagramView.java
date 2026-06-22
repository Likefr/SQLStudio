package com.likefr.sqlstudio.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import com.likefr.sqlstudio.data.ErColumn;
import com.likefr.sqlstudio.data.ErRelation;
import com.likefr.sqlstudio.data.ErTableNode;

import java.util.ArrayList;
import java.util.List;

public class ErDiagramView extends View {

    private static final int BG_COLOR       = 0xFF1A1B26;
    private static final int GRID_COLOR     = 0xFF22242F;
    private static final int CARD_BG         = 0xFF24283B;
    private static final int CARD_BORDER     = 0xFF3B4261;
    private static final int HEADER_BG       = 0xFF1F2335;
    private static final int TEXT_PRIMARY    = 0xFFC0CAF5;
    private static final int TEXT_DIM        = 0xFF565F89;
    private static final int PK_COLOR        = 0xFFE0AF68;
    private static final int FK_COLOR        = 0xFF7AA2F7;
    private static final int LINE_COLOR      = 0xFF7AA2F7;

    private float translateX = 0f;
    private float translateY = 0f;
    private float scale = 1f;
    private static final float MIN_SCALE = 0.08f;
    private static final float MAX_SCALE = 5f;

    private List<ErTableNode> tables = new ArrayList<>();
    private List<ErRelation> relations = new ArrayList<>();

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;
    private boolean isScaling = false;
    private ErTableNode draggingNode = null;
    private float dragOffsetX, dragOffsetY;
    private float lastSingleX, lastSingleY;

    // 动画
    private OvershootInterpolator overshoot = new OvershootInterpolator(1.2f);
    private boolean animating = false;
    private long animStartTime = 0;
    private long animDuration = 800; // ms
    private long animStagger = 60;    // 每个节点错开 ms
    private float animCenterX = 0, animCenterY = 0;

    private final Paint cardPaint = new Paint();
    private final Paint borderPaint = new Paint();
    private final Paint headerPaint = new Paint();
    private final Paint headerTextPaint = new Paint();
    private final Paint columnTextPaint = new Paint();
    private final Paint columnTypePaint = new Paint();
    private final Paint keyIconPaint = new Paint();
    private final Paint linePaint = new Paint();
    private final Paint gridPaint = new Paint();
    private final Paint bgPaint = new Paint();
    private final Path bezierPath = new Path();
    private final RectF cardRect = new RectF();
    private final RectF headerRect = new RectF();

    private float dp;
    private OnTableClickListener tableClickListener;

    public interface OnTableClickListener {
        void onTableClick(ErTableNode node);
    }

    public ErDiagramView(Context context) { super(context); init(context); }
    public ErDiagramView(Context context, AttributeSet attrs) { super(context, attrs); init(context); }
    public ErDiagramView(Context context, AttributeSet attrs, int defStyle) { super(context, attrs); init(context); }

    private void init(Context context) {
        dp = context.getResources().getDisplayMetrics().density;
        bgPaint.setColor(BG_COLOR); bgPaint.setStyle(Paint.Style.FILL);
        gridPaint.setColor(GRID_COLOR); gridPaint.setStyle(Paint.Style.STROKE); gridPaint.setStrokeWidth(1);
        cardPaint.setColor(CARD_BG); cardPaint.setStyle(Paint.Style.FILL); cardPaint.setAntiAlias(true);
        borderPaint.setColor(CARD_BORDER); borderPaint.setStyle(Paint.Style.STROKE); borderPaint.setStrokeWidth(dp); borderPaint.setAntiAlias(true);
        headerPaint.setColor(HEADER_BG); headerPaint.setStyle(Paint.Style.FILL); headerPaint.setAntiAlias(true);
        headerTextPaint.setColor(TEXT_PRIMARY); headerTextPaint.setStyle(Paint.Style.FILL); headerTextPaint.setTextSize(12*dp); headerTextPaint.setAntiAlias(true); headerTextPaint.setFakeBoldText(true);
        columnTextPaint.setColor(TEXT_PRIMARY); columnTextPaint.setStyle(Paint.Style.FILL); columnTextPaint.setTextSize(11*dp); columnTextPaint.setAntiAlias(true);
        columnTypePaint.setColor(TEXT_DIM); columnTypePaint.setStyle(Paint.Style.FILL); columnTypePaint.setTextSize(10*dp); columnTypePaint.setAntiAlias(true);
        keyIconPaint.setStyle(Paint.Style.FILL); keyIconPaint.setTextSize(8*dp); keyIconPaint.setAntiAlias(true);
        linePaint.setColor(LINE_COLOR); linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(2*dp); linePaint.setAntiAlias(true);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.OnScaleGestureListener() {
            private float mLastFocusX, mLastFocusY;
            @Override public boolean onScaleBegin(ScaleGestureDetector d) {
                mLastFocusX = d.getFocusX(); mLastFocusY = d.getFocusY(); return true;
            }
            @Override public boolean onScale(ScaleGestureDetector d) {
                float focusX = d.getFocusX(), focusY = d.getFocusY();
                float scaleFactor = d.getScaleFactor();
                float newScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * scaleFactor));
                float ratio = newScale / scale;
                translateX = focusX - (focusX - translateX) * ratio;
                translateY = focusY - (focusY - translateY) * ratio;
                translateX += focusX - mLastFocusX;
                translateY += focusY - mLastFocusY;
                scale = newScale;
                mLastFocusX = focusX; mLastFocusY = focusY;
                invalidate(); return true;
            }
            @Override public void onScaleEnd(ScaleGestureDetector d) {}
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.OnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public void onShowPress(MotionEvent e) {}
            @Override public boolean onSingleTapUp(MotionEvent e) {
                float wx = (e.getX() - translateX) / scale;
                float wy = (e.getY() - translateY) / scale;
                ErTableNode hit = hitTest(wx, wy);
                if (hit != null && tableClickListener != null) tableClickListener.onTableClick(hit);
                return true;
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) { return false; }
            @Override public void onLongPress(MotionEvent e) {}
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) { return false; }
        });
        gestureDetector.setIsLongpressEnabled(false);
    }

    public void setData(List<ErTableNode> nodes, List<ErRelation> rels) {
        this.tables = nodes; this.relations = rels;
        if (tables.isEmpty()) { invalidate(); return; }
        measureNodes();
        autoLayout();
        // 动画：从画布中心飞入
        float cx = 0, cy = 0;
        for (ErTableNode n : tables) { cx += n.x + n.width/2; cy += n.y + n.height/2; }
        animCenterX = cx / tables.size();
        animCenterY = cy / tables.size();
        animStartTime = System.currentTimeMillis();
        animating = true;
        invalidate();
    }

    private float getNodeAnimProgress(int index) {
        if (!animating) return 1f;
        long elapsed = System.currentTimeMillis() - animStartTime - index * animStagger;
        if (elapsed < 0) return 0f;
        float t = Math.min(1f, elapsed / (float) animDuration);
        if (t >= 1f) return 1f;
        return overshoot.getInterpolation(t);
    }

    private boolean isAnimDone() {
        if (!animating) return true;
        long totalAnim = animStartTime + animDuration + tables.size() * animStagger + 300;
        if (System.currentTimeMillis() >= totalAnim) {
            animating = false;
            return true;
        }
        return false;
    }

    private void measureNodes() {
        for (ErTableNode node : tables) {
            float maxLineW = headerTextPaint.measureText(node.tableName);
            node.measuredColumnWidths = new float[node.columns.size()];
            node.measuredKeyWidths = new float[node.columns.size()];
            for (int i = 0; i < node.columns.size(); i++) {
                ErColumn col = node.columns.get(i);
                float colNameW = columnTextPaint.measureText(col.columnName);
                float typeW = columnTypePaint.measureText(col.dataType);
                node.measuredColumnWidths[i] = colNameW;
                float badgeW = 0;
                if (col.isPrimaryKey || col.isForeignKey) badgeW = keyIconPaint.measureText(col.isPrimaryKey ? "PK" : "FK");
                node.measuredKeyWidths[i] = badgeW;
                float lineW = badgeW + 4*dp + colNameW + 8*dp + typeW;
                if (lineW > maxLineW) maxLineW = lineW;
            }
            node.width = maxLineW + 20*dp;
            node.measuredHeaderWidth = headerTextPaint.measureText(node.tableName);
            node.measureHeight(dp);
        }
    }

    private void autoLayout() {
        int cols = (int) Math.ceil(Math.sqrt(tables.size()));
        float gap = 80*dp;
        for (int i = 0; i < tables.size(); i++) {
            ErTableNode node = tables.get(i);
            node.x = 100*dp + (i % cols) * gap;
            node.y = 100*dp + (i / cols) * gap;
        }
        for (int iter = 0; iter < 80; iter++) {
            boolean moved = false;
            for (int i = 0; i < tables.size(); i++) {
                for (int j = i + 1; j < tables.size(); j++) {
                    ErTableNode a = tables.get(i), b = tables.get(j);
                    float ox = Math.min(a.x+a.width+30*dp, b.x+b.width+30*dp) - Math.max(a.x-30*dp, b.x-30*dp);
                    float oy = Math.min(a.y+a.height+30*dp, b.y+b.height+30*dp) - Math.max(a.y-30*dp, b.y-30*dp);
                    if (ox > 0 && oy > 0) {
                        float px = (ox/2+10*dp) * (a.x < b.x ? -1 : 1);
                        float py = (oy/2+10*dp) * (a.y < b.y ? -1 : 1);
                        a.x += px; a.y += py; b.x -= px; b.y -= py; moved = true;
                    }
                }
            }
            if (!moved) break;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        int action = event.getActionMasked();
        int pointers = event.getPointerCount();
        if (pointers >= 2) {
            isScaling = true; draggingNode = null;
            if (action == MotionEvent.ACTION_POINTER_UP && pointers == 2) {
                int remainIdx = event.getActionIndex() == 0 ? 1 : 0;
                lastSingleX = event.getX(remainIdx); lastSingleY = event.getY(remainIdx);
            }
            if (action == MotionEvent.ACTION_UP) isScaling = false;
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                isScaling = false;
                lastSingleX = event.getX(); lastSingleY = event.getY();
                float wx = (event.getX() - translateX) / scale;
                float wy = (event.getY() - translateY) / scale;
                draggingNode = hitTest(wx, wy);
                if (draggingNode != null) { dragOffsetX = wx - draggingNode.x; dragOffsetY = wy - draggingNode.y; }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (draggingNode != null) {
                    draggingNode.x = (event.getX() - translateX) / scale - dragOffsetX;
                    draggingNode.y = (event.getY() - translateY) / scale - dragOffsetY;
                    invalidate();
                } else if (!isScaling) {
                    translateX += event.getX() - lastSingleX;
                    translateY += event.getY() - lastSingleY;
                    invalidate();
                }
                lastSingleX = event.getX(); lastSingleY = event.getY();
                return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                draggingNode = null; return true;
        }
        return super.onTouchEvent(event);
    }

    private ErTableNode hitTest(float wx, float wy) {
        for (int i = tables.size()-1; i >= 0; i--) {
            ErTableNode n = tables.get(i);
            if (wx >= n.x && wx <= n.x+n.width && wy >= n.y && wy <= n.y+n.height) return n;
        }
        return null;
    }

    // 获取节点动画当前渲染位置
    private float[] getAnimPos(ErTableNode node, int index) {
        float p = getNodeAnimProgress(index);
        float cx = animCenterX - node.width / 2f;
        float cy = animCenterY - node.height / 2f;
        float rx = cx + (node.x - cx) * p;
        float ry = cy + (node.y - cy) * p;
        return new float[]{rx, ry, p};
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.drawPaint(bgPaint);
        drawGrid(canvas);
        canvas.translate(translateX, translateY);
        canvas.scale(scale, scale);
        drawRelations(canvas);
        for (int i = 0; i < tables.size(); i++) drawTableNode(canvas, tables.get(i), i);
        canvas.restore();
        if (!isAnimDone()) postInvalidateDelayed(16);
    }

    private void drawGrid(Canvas canvas) {
        float gridSize = 40*dp;
        float offsetX = translateX % gridSize, offsetY = translateY % gridSize;
        float w = getWidth(), h = getHeight();
        for (float gx = offsetX; gx < w; gx += gridSize) canvas.drawLine(gx, 0, gx, h, gridPaint);
        for (float gy = offsetY; gy < h; gy += gridSize) canvas.drawLine(0, gy, w, gy, gridPaint);
    }

    private void drawRelations(Canvas canvas) {
        for (ErRelation rel : relations) {
            ErTableNode from = findNode(rel.fromTable), to = findNode(rel.toTable);
            if (from == null || to == null) continue;
            int fi = tables.indexOf(from), ti = tables.indexOf(to);
            float[] fp = getAnimPos(from, fi), tp = getAnimPos(to, ti);
            float lineAlpha = Math.min(fp[2], tp[2]);
            if (lineAlpha <= 0) continue;
            int prevAlpha = linePaint.getAlpha();
            linePaint.setAlpha((int) (prevAlpha * Math.min(lineAlpha, 1f)));
            float x1 = fp[0] + from.width;
            float y1 = fp[1] + 28*dp + getColumnY(from, rel.fromColumn);
            float x2 = tp[0];
            float y2 = tp[1] + 28*dp + getColumnY(to, rel.toColumn);
            float dx = Math.abs(x2 - x1) * 0.5f;
            bezierPath.reset();
            bezierPath.moveTo(x1, y1);
            bezierPath.cubicTo(x1+dx, y1, x2-dx, y2, x2, y2);
            canvas.drawPath(bezierPath, linePaint);
            canvas.drawCircle(x2, y2, 3*dp, linePaint);
            canvas.drawCircle(x1, y1, 3*dp, linePaint);
            linePaint.setAlpha(prevAlpha);
        }
    }

    private float getColumnY(ErTableNode node, String col) {
        float offset = 0;
        for (ErColumn c : node.columns) {
            if (c.columnName.equals(col)) return offset + 12*dp;
            offset += 22*dp;
        }
        return node.height / 2f;
    }

    private ErTableNode findNode(String name) {
        for (ErTableNode n : tables) if (n.tableName.equals(name)) return n;
        return null;
    }

    private void drawTableNode(Canvas canvas, ErTableNode node, int index) {
        float[] pos = getAnimPos(node, index);
        float progress = pos[2];
        if (progress <= 0.01f) return;

        float x = pos[0], y = pos[1], w = node.width, h = node.height, r = 8*dp;

        // 透明度
        int alpha = (int) Math.min(255, progress * 255);
        cardPaint.setAlpha(alpha);
        borderPaint.setAlpha(alpha);
        headerPaint.setAlpha(alpha);
        headerTextPaint.setAlpha(alpha);
        columnTextPaint.setAlpha(alpha);
        columnTypePaint.setAlpha(alpha);
        keyIconPaint.setAlpha(alpha);

        // 缩放（0.6 → 1，用 progress 驱动）
        float s = 0.6f + 0.4f * Math.min(progress, 1f);
        canvas.save();
        canvas.scale(s, s, x + w/2, y + h/2);

        cardRect.set(x, y, x+w, y+h);
        canvas.drawRoundRect(cardRect, r, r, cardPaint);
        canvas.drawRoundRect(cardRect, r, r, borderPaint);
        headerRect.set(x, y, x+w, y+28*dp);
        canvas.drawRoundRect(headerRect, r, r, headerPaint);
        canvas.drawRect(x, y+20*dp, x+w, y+28*dp, headerPaint);
        canvas.drawText(node.tableName, x+10*dp, y+20*dp, headerTextPaint);

        float colY = y + 28*dp;
        float colH = 22*dp;
        for (int i = 0; i < node.columns.size(); i++) {
            ErColumn col = node.columns.get(i);
            float textStartX = x + 10*dp;
            if (col.isPrimaryKey) {
                keyIconPaint.setColor(PK_COLOR);
                canvas.drawText("PK", x+6*dp, colY+15*dp, keyIconPaint);
                textStartX = x + 26*dp;
            } else if (col.isForeignKey) {
                keyIconPaint.setColor(FK_COLOR);
                canvas.drawText("FK", x+6*dp, colY+15*dp, keyIconPaint);
                textStartX = x + 26*dp;
            }
            canvas.drawText(col.columnName, textStartX, colY+15*dp, columnTextPaint);
            float typeW = columnTypePaint.measureText(col.dataType);
            canvas.drawText(col.dataType, x+w-8*dp-typeW, colY+15*dp, columnTypePaint);
            if (i < node.columns.size()-1)
                canvas.drawLine(x+6*dp, colY+colH, x+w-6*dp, colY+colH, borderPaint);
            colY += colH;
        }

        canvas.restore();
        // 恢复 paint alpha
        cardPaint.setAlpha(255); borderPaint.setAlpha(255); headerPaint.setAlpha(255);
        headerTextPaint.setAlpha(255); columnTextPaint.setAlpha(255);
        columnTypePaint.setAlpha(255); keyIconPaint.setAlpha(255);
    }

    public void setOnTableClickListener(OnTableClickListener l) { this.tableClickListener = l; }

    public void resetView() {
        if (tables.isEmpty()) { translateX = 0; translateY = 0; scale = 1f; invalidate(); return; }
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = Float.MIN_VALUE, maxY = Float.MIN_VALUE;
        for (ErTableNode n : tables) { minX = Math.min(minX, n.x); minY = Math.min(minY, n.y); maxX = Math.max(maxX, n.x+n.width); maxY = Math.max(maxY, n.y+n.height); }
        float fitScale = Math.min(getWidth()/(maxX-minX+100*dp), getHeight()/(maxY-minY+100*dp));
        scale = Math.max(MIN_SCALE, Math.min(fitScale, 2f));
        translateX = getWidth()/2 - ((minX+maxX)/2)*scale;
        translateY = getHeight()/2 - ((minY+maxY)/2)*scale;
        invalidate();
    }
}
