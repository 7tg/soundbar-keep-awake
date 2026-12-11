package com.barbarosgoren.soundbarkeepawake;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Last hour of tones as ticks on a line: tall accent = played, short grey = skipped. */
public class HistoryView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint played = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint skipped = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<Long> history = new ArrayList<>();
    private long now;

    public HistoryView(Context c, AttributeSet a) {
        super(c, a);
        float d = getResources().getDisplayMetrics().density;
        line.setColor(c.getColor(R.color.line));
        line.setStrokeWidth(d);
        line.setPathEffect(new DashPathEffect(new float[] {4 * d, 4 * d}, 0));
        played.setColor(c.getColor(R.color.accent));
        played.setStrokeWidth(2.5f * d);
        played.setStrokeCap(Paint.Cap.ROUND);
        skipped.setColor(c.getColor(R.color.dim));
        skipped.setStrokeWidth(2 * d);
        skipped.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setData(List<Long> h, long now) {
        history = h;
        this.now = now;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), pad = played.getStrokeWidth();
        float base = h - pad;
        c.drawLine(0, base, w, base, line);
        for (long v : history) {
            long t = Math.abs(v);
            float x = pad + (w - 2 * pad) * (1f - (now - t) / (float) Prefs.HISTORY_MS);
            if (v > 0) c.drawLine(x, base, x, h * 0.15f, played);
            else c.drawLine(x, base, x, h * 0.6f, skipped);
        }
    }
}
