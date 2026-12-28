package ar.juan.vidrioliquido;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Dibuja el panel de vidrio y el liquido. Las medidas salen de un panel de 444 px de alto. */
final class GlassPainter {
    static final int ICE = 0xFFB2CEE8, ICE_LIGHT = 0xFFF0F8FF;
    static final int GREEN = 0xFF2ED68C, GREEN_LIGHT = 0xFFB2FFD9;
    static final int AMBER = 0xFFFF963C, AMBER_LIGHT = 0xFFFFDCB2;

    private static final int BACKDROP = 0xFF1C2125;
    /** El desenfoque se calcula a 1/8 de la medida: 2 elevado a SHRINK. */
    private static final int SHRINK = 3;

    private final int w, h, percent, liquid, light;
    private final boolean charging;
    private final float u, radius, level, strength;
    /** Franja de la superficie, lo unico que se mueve: de bandTop a bandBottom. */
    final int bandTop, bandBottom;

    GlassPainter(int w, int h, int percent, boolean charging) {
        this.w = w;
        this.h = h;
        this.percent = percent;
        this.charging = charging;
        u = Math.min(h / 444f, w / 700f);
        radius = 88 * u;
        level = h - h * percent / 100f;
        liquid = charging ? GREEN : percent < 20 ? AMBER : ICE;
        light = charging ? GREEN_LIGHT : percent < 20 ? AMBER_LIGHT : ICE_LIGHT;
        strength = charging ? 1.45f : 1f;
        float reach = 44 * u;
        bandTop = clamp((int) Math.floor(level - reach), 0, h - 1);
        bandBottom = clamp((int) Math.ceil(level + reach), bandTop + 1, h);
    }

    /** Fondo: el cuerpo ahumado y el liquido que queda por debajo de la franja. */
    Bitmap back() {
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = pen();
        c.drawColor(alpha(0xFF0A0D11, .42f));
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{white(.10f), white(.02f), white(.05f)}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        if (percent > 0) {
            p.setShader(null);
            p.setColor(alpha(liquid, .09f * strength));
            c.drawRect(0, bandBottom, w, h, p);
            p.setColor(Color.BLACK);
            p.setShader(depth());
            c.drawRect(0, bandBottom, w, h, p);
        }
        round(c);
        return bitmap;
    }

    /**
     * Un cuadro de la franja. turn va de 0 a 1 y el ciclo cierra sin salto.
     * squeeze reduce el ancho: la ola es casi horizontal y no pierde nitidez al estirarla.
     */
    Bitmap surface(float turn, int squeeze) {
        int width = Math.max(1, w / squeeze);
        Bitmap bitmap = Bitmap.createBitmap(width, bandBottom - bandTop, Bitmap.Config.ARGB_8888);
        if (percent == 0) return bitmap;
        Canvas c = new Canvas(bitmap);
        c.scale(width / (float) w, 1);
        c.translate(0, -bandTop);

        float angle = (float) (turn * 2 * Math.PI), swell = charging ? 1.5f : 1f;
        Paint p = pen();
        p.setColor(alpha(liquid, .09f * strength));
        c.drawPath(closed(wave(w, level - 3 * u, 11 * u * swell, 2.7f + angle), w, h), p);

        Path front = wave(w, level, 8 * u * swell, .5f - angle);
        p.setColor(Color.BLACK);
        p.setShader(depth());
        c.drawPath(closed(front, w, h), p);

        // Superficie: un hilo de luz que se apaga hacia los bordes
        Paint line = pen();
        line.setStyle(Paint.Style.STROKE);
        line.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{alpha(light, .10f), alpha(light, .95f), alpha(light, .45f), alpha(light, .95f), alpha(light, .10f)},
                new float[]{0, .28f, .55f, .78f, 1}, Shader.TileMode.CLAMP));
        line.setAlpha(115);
        line.setStrokeWidth(9 * u);
        // El desenfoque se mide con la escala media del lienzo, que esta comprimido a lo ancho.
        line.setMaskFilter(new BlurMaskFilter(15 * u * (float) Math.sqrt(squeeze), BlurMaskFilter.Blur.NORMAL));
        c.drawPath(front, line);
        line.setMaskFilter(null);
        line.setAlpha(255);
        line.setStrokeWidth(2 * u);
        c.drawPath(front, line);
        round(c);
        return bitmap;
    }

    /** Lo que va delante del liquido. Con time y date en null no los dibuja: los pone el reloj de Android. */
    Bitmap front(Context context, String time, String date) {
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = pen();
        Paint line = pen();
        line.setStyle(Paint.Style.STROKE);

        // Luz suave desde arriba a la izquierda
        p.setShader(glow());
        c.drawRect(0, 0, w, h, p);

        // Espesor del vidrio
        Shader rim = new LinearGradient(0, 0, w, h,
                new int[]{white(.95f), white(.32f), white(.10f), white(.28f), white(.75f)},
                new float[]{0, .2f, .5f, .8f, 1}, Shader.TileMode.CLAMP);
        line.setShader(rim);
        line.setAlpha(107);
        line.setStrokeWidth(12 * u);
        line.setMaskFilter(new BlurMaskFilter(13 * u, BlurMaskFilter.Blur.NORMAL));
        ring(c, w, h, 2 * u, radius, line);
        line.setMaskFilter(null);

        round(c);

        // Filo exterior y bisel interior
        line.setAlpha(255);
        line.setStrokeWidth(2.2f * u);
        ring(c, w, h, 1.1f * u, radius, line);
        line.setShader(null);
        line.setColor(white(.07f));
        line.setStrokeWidth(1.2f * u);
        ring(c, w, h, 8 * u, radius, line);

        // Textos de vidrio
        Typeface semibold = context.getResources().getFont(R.font.inter_display_semibold);
        String label = percent + "%";
        Bitmap scene = scene();
        Shader frost = frost(scene, 17 * u), fineFrost = frost(scene, 9 * u);
        scene.recycle();
        float base = 110 * u, x = w - 60 * u - GlassText.measure(label, semibold, 62 * u);
        GlassText.draw(c, label, semibold, 62 * u, x, base, u, fineFrost, true);
        if (charging) {
            float q = .98f * u, left = x - 16 * u - 32 * q, top = base - 51 * u;
            p.setShader(null);
            p.setColor(light);
            c.drawPath(polygon(left + 20 * q, top, left, top + 32 * q, left + 15 * q, top + 32 * q,
                    left + 10 * q, top + 56 * q, left + 32 * q, top + 23 * q, left + 17 * q, top + 23 * q), p);
        }
        if (date != null) {
            float size = 58 * u, room = w * .5f, wide = GlassText.measure(date, semibold, size);
            if (wide > room) size *= room / wide;
            GlassText.draw(c, date, semibold, size, 60 * u, base, u, fineFrost, true);
        }
        if (time != null) {
            // El tamano sale de la hora mas ancha posible, para que no salte de un minuto a otro.
            String widest = time.length() > 4 ? "00:00" : "0:00";
            float size = Math.min(318 * u, w * .9f / GlassText.measure(widest, semibold, 100) * 100);
            float left = (w - GlassText.measure(time, semibold, size)) / 2;
            GlassText.draw(c, time, semibold, size, left, h * .63f + size * .36f, u, frost, false);
        }
        return bitmap;
    }

    private Shader glow() {
        return new RadialGradient(w * .2f, -h * .25f, h * 1.15f, white(.20f), white(0), Shader.TileMode.CLAMP);
    }

    /**
     * Lo que se ve por detras de los textos, en chico, para esmerilarlo.
     * Un widget no puede leer el fondo de pantalla: en su lugar va un grafito neutro.
     */
    private Bitmap scene() {
        Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(full);
        c.drawColor(BACKDROP);
        Bitmap back = back(), surface = surface(0, 1);
        c.drawBitmap(back, 0, 0, null);
        c.drawBitmap(surface, 0, bandTop, null);
        back.recycle();
        surface.recycle();
        Paint light = pen();
        light.setShader(glow());
        c.drawRect(0, 0, w, h, light);
        // De a mitades, para que cada punto promedie a todos los que reemplaza
        for (int i = 0; i < SHRINK; i++) {
            Bitmap half = Bitmap.createScaledBitmap(full, Math.max(1, full.getWidth() / 2),
                    Math.max(1, full.getHeight() / 2), true);
            if (half != full) full.recycle();
            full = half;
        }
        return full;
    }

    /** Desenfoque gaussiano de la escena, a la medida del panel. */
    private Shader frost(Bitmap scene, float sigma) {
        int sw = scene.getWidth(), sh = scene.getHeight();
        int[] pixels = new int[sw * sh];
        scene.getPixels(pixels, 0, sw, 0, 0, sw, sh);
        float[] kernel = kernel(sigma / (1 << SHRINK));
        pixels = smooth(pixels, sw, sh, kernel, 1, 0);
        pixels = smooth(pixels, sw, sh, kernel, 0, 1);
        BitmapShader shader = new BitmapShader(Bitmap.createBitmap(pixels, sw, sh, Bitmap.Config.ARGB_8888),
                Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix stretch = new Matrix();
        stretch.setScale(w / (float) sw, h / (float) sh);
        shader.setLocalMatrix(stretch);
        return shader;
    }

    private static float[] kernel(float sigma) {
        int reach = Math.max(1, (int) Math.ceil(sigma * 3));
        float[] kernel = new float[reach * 2 + 1];
        float sum = 0;
        for (int i = 0; i < kernel.length; i++) {
            float d = (i - reach) / sigma;
            sum += kernel[i] = (float) Math.exp(-d * d / 2);
        }
        for (int i = 0; i < kernel.length; i++) kernel[i] /= sum;
        return kernel;
    }

    private static int[] smooth(int[] in, int w, int h, float[] kernel, int dx, int dy) {
        int[] out = new int[in.length];
        int reach = kernel.length / 2;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float r = 0, g = 0, b = 0;
                for (int i = -reach; i <= reach; i++) {
                    int color = in[clamp(y + i * dy, 0, h - 1) * w + clamp(x + i * dx, 0, w - 1)];
                    float share = kernel[i + reach];
                    r += share * Color.red(color);
                    g += share * Color.green(color);
                    b += share * Color.blue(color);
                }
                out[y * w + x] = Color.rgb(Math.round(r), Math.round(g), Math.round(b));
            }
        }
        return out;
    }

    private static Paint pen() {
        return new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    }

    private Shader depth() {
        return new LinearGradient(0, level - 8 * u, 0, Math.max(h, level + 160 * u),
                new int[]{alpha(liquid, .40f * strength), alpha(liquid, .20f * strength), alpha(liquid, .09f * strength)},
                new float[]{0, .4f, 1}, Shader.TileMode.CLAMP);
    }

    /** Recorta lo dibujado con las esquinas del panel. */
    private void round(Canvas c) {
        Path corners = new Path();
        corners.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
        corners.setFillType(Path.FillType.INVERSE_WINDING);
        Paint cut = pen();
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        c.drawPath(corners, cut);
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    private static void ring(Canvas c, int w, int h, float inset, float radius, Paint paint) {
        c.drawRoundRect(inset, inset, w - inset, h - inset, radius - inset, radius - inset, paint);
    }

    private static Path wave(int w, float y, float amplitude, float phase) {
        Path path = new Path();
        for (int i = 0; i <= 80; i++) {
            float x = w * i / 80f;
            double a = i / 80f * 2 * Math.PI * 1.1;
            // Una segunda onda, mas corta, para que el movimiento no sea mecanico
            float dy = amplitude * (float) (Math.sin(a + phase)
                    + .22 * (Math.sin(a * 1.9 + phase * 2) - Math.sin(a * 1.9 + 1)));
            if (i == 0) path.moveTo(x, y + dy); else path.lineTo(x, y + dy);
        }
        return path;
    }

    private static Path closed(Path wave, int w, int h) {
        Path path = new Path(wave);
        path.lineTo(w, h);
        path.lineTo(0, h);
        path.close();
        return path;
    }

    private static Path polygon(float... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        return path;
    }

    private static int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | (Math.round(a * 255) << 24);
    }

    private static int white(float a) {
        return alpha(Color.WHITE, a);
    }
}
