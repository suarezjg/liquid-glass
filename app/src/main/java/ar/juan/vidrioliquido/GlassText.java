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

/** Texto de vidrio neutro: el mismo aspecto sobre cualquier color de liquido. */
final class GlassText {
    private final String text;
    private final Typeface face;
    private final float size, x, base, unit, spacing;
    private final boolean small;
    private final int left, top, width, height;

    /** x es el borde izquierdo del texto; base, la linea sobre la que se apoya. */
    private GlassText(String text, Typeface face, float size, float spacing, float x, float base, float u, boolean small) {
        this.text = text;
        this.face = face;
        this.size = size;
        this.spacing = spacing;
        this.x = x;
        this.base = base;
        this.small = small;
        this.unit = small ? .27f * u : u;
        float pad = 40 * unit + 4;
        left = (int) (x - pad);
        top = (int) (base - size - pad);
        width = Math.max(1, (int) (measure(text, face, size, spacing) + 2 * pad) + 2);
        height = Math.max(1, (int) (size * 1.3f + 2 * pad));
    }

    static void draw(Canvas c, String text, Typeface face, float size, float spacing,
                     float x, float base, float u, boolean small) {
        new GlassText(text, face, size, spacing, x, base, u, small).paint(c, u);
    }

    static float measure(String text, Typeface face, float size, float spacing) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(size);
        paint.setLetterSpacing(spacing);
        return paint.measureText(text);
    }

    private void paint(Canvas target, float u) {
        // Sombra, solo por fuera de las letras
        Bitmap layer = bitmap();
        Canvas c = canvas(layer);
        Paint shadow = pen();
        shadow.setColor(argb(small ? .45f : .5f, 0, 0, 0));
        shadow.setMaskFilter(blur(11 * unit));
        c.drawText(text, x, base + 7 * unit, shadow);
        c.drawText(text, x, base, mode(pen(), PorterDuff.Mode.DST_OUT));
        target.drawBitmap(layer, left, top, null);
        layer.recycle();

        // Todo el efecto se pinta en el recuadro y al final se recorta con las letras:
        // asi el centro queda translucido y se ve pasar el liquido por detras.
        layer = bitmap();
        c = canvas(layer);
        Paint fill = new Paint(Paint.DITHER_FLAG);
        fill.setShader(new LinearGradient(0, base - size * .73f, 0, base, new int[]{
                argb(small ? .82f : .40f, 246, 249, 253),
                argb(small ? .68f : .20f, 246, 249, 253),
                argb(small ? .78f : .30f, 246, 249, 253)}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(left, top, left + width, top + height, fill);

        // Relieve: sombra abajo a la derecha y luz arriba a la izquierda
        bevel(c, -5 * unit, -6 * unit, 6 * unit, argb(small ? .20f : .30f, 8, 14, 20));
        bevel(c, 4 * unit, 5 * unit, 3 * unit, argb(.80f, 255, 255, 255));

        // Filo de luz
        Paint edge = pen();
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeJoin(Paint.Join.ROUND);
        edge.setStrokeWidth((small ? 1.6f : 4.5f) * u);
        edge.setShader(new LinearGradient(0, base - size * .75f, 0, base, new int[]{
                argb(1, 255, 255, 255), argb(small ? .80f : .70f, 255, 255, 255), argb(.95f, 255, 255, 255)},
                new float[]{0, .45f, 1}, Shader.TileMode.CLAMP));
        c.drawText(text, x, base, edge);

        // Con drawText directo solo se recortaria dentro de cada letra; un bitmap cubre todo el recuadro.
        Bitmap letters = bitmap();
        canvas(letters).drawText(text, x, base, pen());
        c.drawBitmap(letters, left, top, mode(new Paint(), PorterDuff.Mode.DST_IN));
        letters.recycle();
        target.drawBitmap(layer, left, top, null);
        layer.recycle();
    }

    private void bevel(Canvas c, float dx, float dy, float sigma, int color) {
        Bitmap outside = bitmap();
        Canvas o = canvas(outside);
        o.drawColor(Color.BLACK);
        o.drawText(text, x + dx, base + dy, mode(pen(), PorterDuff.Mode.DST_OUT));
        Paint soft = new Paint();
        soft.setMaskFilter(blur(sigma));
        int[] offset = new int[2];
        Bitmap alpha = outside.extractAlpha(soft, offset);
        Paint tint = new Paint();
        tint.setColor(color);
        c.drawBitmap(alpha, left + offset[0], top + offset[1], tint);
        alpha.recycle();
        outside.recycle();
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
        paint.setLetterSpacing(spacing);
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
