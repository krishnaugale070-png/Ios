package com.me.launcher;

import android.content.Context;
import android.graphics.*;
import android.widget.LinearLayout;

/** A frosted panel: blurred backdrop, slight lens magnification, tint and bright rim. */
class Glass extends LinearLayout {
    private final Backdrop back;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private final RectF box = new RectF();
    private final int[] me = new int[2];
    private final float d;

    Glass(Context c, Backdrop b) {
        super(c);
        back = b;
        d = c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
    }

    @Override protected void onDraw(Canvas c) {
        float r = 34 * d;
        box.set(0, 0, getWidth(), getHeight());
        clip.reset();
        clip.addRoundRect(box, r, r, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        if (back.soft != null) {
            getLocationInWindow(me);
            c.save();
            c.scale(1.08f, 1.08f, getWidth() / 2f, getHeight() / 2f);
            c.translate(-me[0], -me[1]);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            c.drawBitmap(back.soft, null, new Rect(0, 0, back.getWidth(), back.getHeight()), paint);
            c.restore();
        }
        c.drawColor(0x2EFFFFFF);
        c.restore();
        box.inset(d, d);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * d);
        paint.setColor(Color.WHITE);
        paint.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
                new int[]{0xDDFFFFFF, 0x22FFFFFF, 0x88FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, r, r, paint);
    }
}
