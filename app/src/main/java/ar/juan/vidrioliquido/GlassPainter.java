package ar.juan.vidrioliquido;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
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

    private GlassPainter() {}

    /** chargingLabel es null cuando no esta cargando. */
    static Bitmap draw(int w, int h, int percent, String chargingLabel) {
        final boolean charging = chargingLabel != null;
        final float u = Math.min(h / 444f, w / 700f);
        final int liquid = charging ? GREEN : percent < 20 ? AMBER : ICE;
        final int light = charging ? GREEN_LIGHT : percent < 20 ? AMBER_LIGHT : ICE_LIGHT;
        final float strength = charging ? 1.45f : 1f;
        final float radius = 88 * u;
        final float level = h - h * percent / 100f;

        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        line.setStyle(Paint.Style.STROKE);

        // Cuerpo ahumado
        c.drawColor(alpha(0xFF0A0D11, .42f));
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{white(.10f), white(.02f), white(.05f)}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Liquido: una onda tenue atras y la principal adelante
        if (percent > 0) {
            p.setShader(null);
            p.setColor(alpha(liquid, .09f * strength));
            c.drawPath(closed(wave(w, level - 3 * u, 11 * u, 2.7f), w, h), p);

            Path front = wave(w, level, 8 * u, .5f);
            p.setColor(Color.BLACK);
            p.setShader(new LinearGradient(0, level - 8 * u, 0, Math.max(h, level + 160 * u),
                    new int[]{alpha(liquid, .40f * strength), alpha(liquid, .20f * strength), alpha(liquid, .09f * strength)},
                    new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(closed(front, w, h), p);

            // Superficie: un hilo de luz que se apaga hacia los bordes
            line.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{alpha(light, .10f), alpha(light, .95f), alpha(light, .45f), alpha(light, .95f), alpha(light, .10f)},
                    new float[]{0, .28f, .55f, .78f, 1}, Shader.TileMode.CLAMP));
            line.setAlpha(115);
            line.setStrokeWidth(9 * u);
            line.setMaskFilter(new BlurMaskFilter(15 * u, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(front, line);
            line.setMaskFilter(null);
            line.setAlpha(255);
            line.setStrokeWidth(2 * u);
            c.drawPath(front, line);
        }

        // Luz suave desde arriba a la izquierda
        p.setColor(Color.BLACK);
        p.setShader(new RadialGradient(w * .2f, -h * .25f, h * 1.15f, white(.20f), white(0), Shader.TileMode.CLAMP));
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

        // Recorte con esquinas suaves
        Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(mask).drawRoundRect(0, 0, w, h, radius, radius, new Paint(Paint.ANTI_ALIAS_FLAG));
        Paint cut = new Paint();
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawBitmap(mask, 0, 0, cut);
        mask.recycle();

        // Filo exterior y bisel interior
        line.setAlpha(255);
        line.setStrokeWidth(2.2f * u);
        ring(c, w, h, 1.1f * u, radius, line);
        line.setShader(null);
        line.setColor(white(.07f));
        line.setStrokeWidth(1.2f * u);
        ring(c, w, h, 8 * u, radius, line);

        // Porcentaje y aviso de carga
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(Color.WHITE);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextSize(40 * u);
        String label = percent + "%";
        float right = w - 62 * u, base = 96 * u;
        c.drawText(label, right, base, text);
        if (charging) {
            float x = right - text.measureText(label) - 20 * u;
            text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            text.setTextSize(34 * u);
            text.setColor(light);
            float room = x - w * .42f;
            if (text.measureText(chargingLabel) + 34 * u <= room) {
                c.drawText(chargingLabel, x, base, text);
                x -= text.measureText(chargingLabel) + 12 * u;
            }
            float q = .68f * u, left = x - 32 * q, top = base - 33 * u;
            p.setShader(null);
            p.setColor(light);
            c.drawPath(polygon(left + 20 * q, top, left, top + 32 * q, left + 15 * q, top + 32 * q,
                    left + 10 * q, top + 56 * q, left + 32 * q, top + 23 * q, left + 17 * q, top + 23 * q), p);
        }
        return bitmap;
    }

    private static void ring(Canvas c, int w, int h, float inset, float radius, Paint paint) {
        c.drawRoundRect(inset, inset, w - inset, h - inset, radius - inset, radius - inset, paint);
    }

    private static Path wave(int w, float y, float amplitude, float phase) {
        Path path = new Path();
        for (int i = 0; i <= 80; i++) {
            float x = w * i / 80f;
            float dy = amplitude * (float) Math.sin(i / 80f * 2 * Math.PI * 1.1 + phase);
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
