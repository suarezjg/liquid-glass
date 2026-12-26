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
import android.graphics.Shader;
import android.graphics.Typeface;

/** Dibuja el panel de vidrio y el liquido. Las medidas salen de un panel de 444 px de alto. */
final class GlassPainter {
    static final int ICE = 0xFFC4DEF5, ICE_LIGHT = 0xFFF2F9FF;
    static final int GREEN = 0xFF3CE18C, GREEN_LIGHT = 0xFFA6FFD0;
    static final int AMBER = 0xFFFFA032, AMBER_LIGHT = 0xFFFFD59A;

    private GlassPainter() {}

    static Bitmap draw(int w, int h, int percent, boolean charging) {
        final float u = Math.min(h / 444f, w / 700f);
        final int liquid = charging ? GREEN : percent < 20 ? AMBER : ICE;
        final int light = charging ? GREEN_LIGHT : percent < 20 ? AMBER_LIGHT : ICE_LIGHT;
        final float radius = Math.min(84 * u, w / 2f);
        final float level = h - h * percent / 100f;

        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Cuerpo ahumado
        c.drawColor(alpha(0xFF0B0F13, .30f));
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{white(.20f), white(.06f), white(.12f)}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Liquido: una onda tenue atras y la principal adelante
        if (percent > 0) {
            Path back = wave(w, level - 6 * u, 15 * u, 2.6f);
            Path front = wave(w, level, 13 * u, .4f);
            p.setShader(null);
            p.setColor(alpha(liquid, .16f));
            c.drawPath(closed(back, w, h), p);

            p.setColor(Color.BLACK);
            p.setShader(new LinearGradient(0, level - 10 * u, 0, Math.max(h, level + 150 * u),
                    new int[]{alpha(liquid, .62f), alpha(liquid, .34f), alpha(liquid, .16f)},
                    new float[]{0, .35f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(closed(front, w, h), p);

            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(16 * u);
            line.setColor(alpha(light, .55f));
            line.setMaskFilter(new BlurMaskFilter(28 * u, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(front, line);
            line.setMaskFilter(null);
            line.setStrokeWidth(3.5f * u);
            line.setColor(alpha(light, .85f));
            c.drawPath(front, line);

            float[][] bubbles = {{88, 392, 9}, {112, 362, 5}, {-88, 372, 11}, {-114, 338, 5}, {-67, 330, 4}};
            for (float[] b : bubbles) {
                float x = b[0] > 0 ? b[0] * u : w + b[0] * u, y = h - (444 - b[1]) * u;
                if (y < level + 25 * u) continue;
                p.setShader(null);
                p.setColor(white(.10f));
                c.drawCircle(x, y, b[2] * u, p);
                line.setStrokeWidth(1.5f * u);
                line.setColor(white(.45f));
                c.drawCircle(x, y, b[2] * u, line);
            }
        }

        // Reflejos diagonales
        Shader shine = new LinearGradient(0, 0, 0, h, white(.12f), white(0), Shader.TileMode.CLAMP);
        p.setColor(Color.BLACK);
        p.setShader(shine);
        c.drawPath(polygon(0, 0, w * .442f, 0, w * .442f - 240 * u, h, 0, h), p);
        c.drawPath(polygon(w * .494f, 0, w * .556f, 0, w * .556f - 240 * u, h, w * .494f - 240 * u, h), p);

        // Brillo interior del borde
        Shader rim = new LinearGradient(0, 0, w, h,
                new int[]{white(1), white(.35f), white(.10f), white(.35f), white(.95f)},
                new float[]{0, .22f, .5f, .78f, 1}, Shader.TileMode.CLAMP);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setShader(rim);
        edge.setAlpha(140);
        edge.setStrokeWidth(26 * u);
        edge.setMaskFilter(new BlurMaskFilter(32 * u, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(3 * u, 3 * u, w - 3 * u, h - 3 * u, radius, radius, edge);

        // Recorte con esquinas suaves
        Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(mask).drawRoundRect(0, 0, w, h, radius, radius, new Paint(Paint.ANTI_ALIAS_FLAG));
        Paint cut = new Paint();
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawBitmap(mask, 0, 0, cut);
        mask.recycle();

        // Borde luminoso
        edge.setMaskFilter(null);
        edge.setAlpha(255);
        edge.setStrokeWidth(3.5f * u);
        float in = 1.75f * u;
        c.drawRoundRect(in, in, w - in, h - in, radius - in, radius - in, edge);

        // Porcentaje y rayo
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.WHITE);
        text.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        text.setTextSize(46 * u);
        text.setTextAlign(Paint.Align.RIGHT);
        String label = percent + "%";
        float right = w - 62 * u;
        c.drawText(label, right, 98 * u, text);
        if (charging) {
            float x = right - text.measureText(label) - 50 * u, y = 52 * u;
            p.setShader(null);
            p.setColor(light);
            c.drawPath(polygon(x + 20 * u, y, x, y + 32 * u, x + 15 * u, y + 32 * u, x + 10 * u, y + 56 * u,
                    x + 32 * u, y + 23 * u, x + 17 * u, y + 23 * u), p);
        }
        return bitmap;
    }

    private static Path wave(int w, float y, float amplitude, float phase) {
        Path path = new Path();
        for (int i = 0; i <= 80; i++) {
            float x = w * i / 80f;
            float dy = amplitude * (float) Math.sin(i / 80f * 2 * Math.PI * 1.25 + phase);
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
