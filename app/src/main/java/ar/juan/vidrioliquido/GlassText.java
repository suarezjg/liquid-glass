package ar.juan.vidrioliquido;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Texto de vidrio esmerilado: detras se ve el liquido desenfocado, con filos nitidos arriba y abajo. */
final class GlassText {
    private final String text;
    private final Typeface face;
    private final float size, x, base;
    private final Shader frost;
    private final boolean small;
    private final int left, top, width, height;

    /** x es el borde izquierdo del texto; base, la linea sobre la que se apoya. */
    private GlassText(String text, Typeface face, float size, float x, float base, float u, Shader frost, boolean small) {
        this.text = text;
        this.face = face;
        this.size = size;
        this.x = x;
        this.base = base;
        this.frost = frost;
        this.small = small;
        float pad = (small ? 11 : 40) * u + 4;
        left = (int) (x - pad);
        top = (int) (base - size - pad);
        width = Math.max(1, (int) (measure(text, face, size) + 2 * pad) + 2);
        height = Math.max(1, (int) (size * 1.3f + 2 * pad));
    }

    static void draw(Canvas c, String text, Typeface face, float size,
                     float x, float base, float u, Shader frost, boolean small) {
        new GlassText(text, face, size, x, base, u, frost, small).paint(c, u);
    }

    static float measure(String text, Typeface face, float size) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(size);
        return paint.measureText(text);
    }

    private void paint(Canvas target, float u) {
        // Sombra corta, solo por fuera de las letras
        Bitmap layer = bitmap();
        Canvas c = canvas(layer);
        Paint shadow = pen();
        shadow.setColor(argb(small ? .34f : .36f, 0, 0, 0));
        shadow.setMaskFilter(blur((small ? 2.5f : 5) * u));
        c.drawText(text, x, base + (small ? 1.6f : 4) * u, shadow);
        c.drawText(text, x, base, mode(pen(), PorterDuff.Mode.DST_OUT));
        put(target, layer);

        // Esmerilado: tapa casi por completo la ola nitida que se mueve detras
        layer = bitmap();
        c = canvas(layer);
        Paint blurred = pen();
        blurred.setFilterBitmap(true);
        blurred.setShader(frost);
        blurred.setAlpha(210);
        c.drawText(text, x, base, blurred);
        put(target, layer);

        // Velo claro
        layer = bitmap();
        Paint veil = pen();
        veil.setShader(new LinearGradient(0, base - size * .73f, 0, base, new int[]{
                argb(small ? .80f : .56f, 236, 240, 246),
                argb(small ? .74f : .47f, 236, 240, 246),
                argb(small ? .70f : .42f, 236, 240, 246)}, null, Shader.TileMode.CLAMP));
        canvas(layer).drawText(text, x, base, veil);
        put(target, layer);

        // Filos de luz arriba y abajo, nada a los lados
        facet(target, (small ? 1.2f : 3) * u, small ? .90f : .92f);
        facet(target, (small ? -1 : -3) * u, small ? .55f : .78f);
    }

    /** La parte de la letra que asoma al correrla en vertical. */
    private void facet(Canvas target, float dy, float alpha) {
        Bitmap layer = bitmap();
        Canvas c = canvas(layer);
        Paint light = pen();
        light.setColor(argb(alpha, 255, 255, 255));
        c.drawText(text, x, base, light);
        c.drawText(text, x, base + dy, mode(pen(), PorterDuff.Mode.DST_OUT));
        put(target, layer);
    }

    private void put(Canvas target, Bitmap layer) {
        target.drawBitmap(layer, left, top, null);
        layer.recycle();
    }

    private Bitmap bitmap() {
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    }

    private Canvas canvas(Bitmap bitmap) {
        Canvas c = new Canvas(bitmap);
        c.translate(-left, -top);
        return c;
    }

    private Paint pen() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(size);
        return paint;
    }

    private static Paint mode(Paint paint, PorterDuff.Mode mode) {
        paint.setXfermode(new PorterDuffXfermode(mode));
        return paint;
    }

    private static BlurMaskFilter blur(float sigma) {
        return new BlurMaskFilter(Math.max(.5f, (sigma - .5f) / .577f), BlurMaskFilter.Blur.NORMAL);
    }

    private static int argb(float a, int r, int g, int b) {
        return Color.argb(Math.round(a * 255), r, g, b);
    }
}
