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

/** Texto de vidrio satinado: cuerpo claro y translucido con filos nitidos, sin brillos difuminados. */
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
        // Sombra corta, solo por fuera de las letras
        Bitmap layer = bitmap();
        Canvas c = canvas(layer);
        Paint shadow = pen();
        shadow.setColor(argb(small ? .30f : .34f, 0, 0, 0));
        shadow.setMaskFilter(blur((small ? 2 : 5) * u));
        c.drawText(text, x, base + (small ? 1.5f : 4) * u, shadow);
        c.drawText(text, x, base, mode(pen(), PorterDuff.Mode.DST_OUT));
        put(target, layer);

        // Cuerpo claro y parejo: el liquido se ve por detras
        layer = bitmap();
        Paint body = pen();
        body.setShader(new LinearGradient(0, base - size * .73f, 0, base, new int[]{
                argb(small ? .90f : .70f, 244, 248, 253),
                argb(small ? .84f : .54f, 244, 248, 253),
                argb(small ? .88f : .62f, 244, 248, 253)}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        canvas(layer).drawText(text, x, base, body);
        put(target, layer);

        // Reflejo tenue abajo a la derecha y filo de luz arriba a la izquierda
        if (!small) facet(target, -1.8f * u, -2.2f * u, .315f, .45f);
        if (small) facet(target, .7f * u, .9f * u, .50f, .375f);
        else facet(target, 1.9f * u, 2.4f * u, .95f, .7125f);
        if (small) return;

        // Contorno apenas visible, por dentro de las letras
        layer = bitmap();
        c = canvas(layer);
        Paint line = pen();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(2.4f * u);
        line.setColor(argb(.14f, 255, 255, 255));
        c.drawText(text, x, base, line);
        // Un bitmap recorta todo el recuadro; drawText solo recortaria dentro de cada letra.
        Bitmap letters = bitmap();
        canvas(letters).drawText(text, x, base, pen());
        c.drawBitmap(letters, left, top, mode(new Paint(), PorterDuff.Mode.DST_IN));
        letters.recycle();
        put(target, layer);
    }

    /** La parte de la letra que asoma al correrla: un filo que engorda o se afina segun mira a la luz. */
    private void facet(Canvas target, float dx, float dy, float above, float below) {
        Bitmap layer = bitmap();
        Canvas c = canvas(layer);
        Paint light = pen();
        light.setShader(new LinearGradient(0, base - size * .73f, 0, base,
                argb(above, 255, 255, 255), argb(below, 255, 255, 255), Shader.TileMode.CLAMP));
        c.drawText(text, x, base, light);
        c.drawText(text, x + dx, base + dy, mode(pen(), PorterDuff.Mode.DST_OUT));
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
