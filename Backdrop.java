package com.me.launcher;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Original gradient wallpaper, plus a blurred copy that the glass panels sample. */
class Backdrop extends View {
    Bitmap sharp, soft;

    Backdrop(Context c) { super(c); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w == 0 || h == 0) return;
        sharp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(sharp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, 0xFF101B4D, 0xFF3A1458, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        blob(c, p, w * .15f, h * .18f, w * .75f, 0xFF18C8E8);
        blob(c, p, w * .95f, h * .45f, w * .80f, 0xFFFF4F9A);
        blob(c, p, w * .20f, h * .85f, w * .85f, 0xFFFF9F45);
        Bitmap mid = Bitmap.createScaledBitmap(sharp, Math.max(1, w / 6), Math.max(1, h / 6), true);
        soft = Bitmap.createScaledBitmap(mid, Math.max(1, w / 24), Math.max(1, h / 24), true);
        post(() -> getRootView().invalidate());
    }

    private void blob(Canvas c, Paint p, float x, float y, float r, int color) {
        p.setShader(new RadialGradient(x, y, r, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
    }

    @Override protected void onDraw(Canvas c) {
        if (sharp != null) c.drawBitmap(sharp, 0, 0, null);
    }
}
