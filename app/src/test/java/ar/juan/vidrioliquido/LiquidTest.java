package ar.juan.vidrioliquido;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RemoteViews;
import android.widget.ViewFlipper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAppWidgetManager;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w393dp-h873dp-440dpi", shadows = LiquidTest.Host.class)
public class LiquidTest {
    /** El simulador ignora los envios parciales; el launcher los aplica sobre lo que ya muestra. */
    @Implements(AppWidgetManager.class)
    public static class Host extends ShadowAppWidgetManager {
        @Implementation
        protected void partiallyUpdateAppWidget(int id, RemoteViews views) {
            updateAppWidget(id, views);
        }
    }

    private static final int W = 913, H = 470;
    private Context context;
    private AppWidgetManager manager;
    private int id;

    @Before
    public void addWidget() {
        context = RuntimeEnvironment.getApplication();
        manager = AppWidgetManager.getInstance(context);
        BatteryService.running = true;
        battery(69, false);
        id = shadowOf(manager).createWidget(GlassWidget.class, R.layout.glass_widget);
        Bundle size = new Bundle();
        size.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 332);
        size.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 171);
        manager.updateAppWidgetOptions(id, size);
        GlassWidget.refresh(context);
    }

    @Test
    public void movesWhileOnBattery() throws Exception {
        ViewFlipper waves = waves();
        assertTrue(waves.isAutoStart());
        assertEquals(72, waves.getChildCount());
        assertEquals(83, waves.getFlipInterval());
        save("normal-00");
        waves.setDisplayedChild(36);
        save("normal-36");
    }

    @Test
    public void livelierWhileCharging() throws Exception {
        battery(69, true);
        GlassWidget.refresh(context);
        assertEquals(62, waves().getFlipInterval());
        waves().setDisplayedChild(20);
        save("charging-20");
    }

    /** Los numeros esmerilan lo de atras: tapan la ola nitida, pero toman el color del liquido. */
    @Test
    public void digitsAreFrosted() throws Exception {
        battery(55, false);
        GlassWidget.refresh(context);
        save("half-00");
        Bitmap top = bitmap(R.id.top);
        int frosted = 0;
        for (int x = 0; x < top.getWidth(); x++) {
            int alpha = Color.alpha(top.getPixel(x, Math.round(H * .63f)));
            if (alpha > 215 && alpha < 250) frosted++;
        }
        assertTrue("frosted: " + frosted, frosted > 40);
        // Y nada fuera de las letras: debajo de la hora solo queda el brillo del panel.
        for (int x = W / 4; x < W * 3 / 4; x++) {
            int alpha = Color.alpha(top.getPixel(x, H - 25));
            assertTrue("fuera de las letras: " + alpha, alpha < 60);
        }
    }

    @Test
    public void dateOpensTheDefaultCalendarToday() {
        view().findViewById(R.id.tap_date).performClick();
        Intent tap = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertEquals(TapActivity.class.getName(), tap.getComponent().getClassName());

        TapActivity activity = Robolectric.buildActivity(TapActivity.class, tap).create().get();
        Intent calendar = shadowOf(activity).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, calendar.getAction());
        assertTrue(calendar.getDataString().startsWith("content://com.android.calendar/time/"));
        assertEquals(null, calendar.getPackage());
        assertEquals(null, calendar.getComponent());
        assertTrue(activity.isFinishing());
    }

    /** Sin optimizacion de bateria el sistema deja reabrir el servicio: la app lo pide una sola vez. */
    @Test
    public void asksToKeepRunning() {
        ActivityController<MainActivity> app = Robolectric.buildActivity(MainActivity.class).setup();
        View keep = app.get().findViewById(R.id.keep_running);
        assertTrue(keep.isEnabled());
        keep.performClick();
        Intent ask = shadowOf(app.get()).getNextStartedActivity();
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, ask.getAction());
        assertEquals("package:" + context.getPackageName(), ask.getDataString());

        shadowOf(context.getSystemService(PowerManager.class))
                .setIgnoringBatteryOptimizations(context.getPackageName(), true);
        app.pause().resume();
        assertFalse(keep.isEnabled());
    }

    @Test
    public void lowBattery() throws Exception {
        battery(14, false);
        GlassWidget.refresh(context);
        waves().setDisplayedChild(50);
        save("low-50");
    }

    @Test
    public void stillWhenSavingPowerFullOrSwitchedOff() throws Exception {
        shadowOf(context.getSystemService(PowerManager.class)).setIsPowerSaveMode(true);
        GlassWidget.refresh(context);
        assertFalse(view().findViewById(R.id.waves) instanceof ViewFlipper);
        shadowOf(context.getSystemService(PowerManager.class)).setIsPowerSaveMode(false);
        GlassWidget.refresh(context);
        assertTrue(view().findViewById(R.id.waves) instanceof ViewFlipper);

        battery(100, false);
        GlassWidget.refresh(context);
        assertFalse(view().findViewById(R.id.waves) instanceof ViewFlipper);
        save("full");

        battery(69, false);
        GlassWidget.setAnimated(context, false);
        assertFalse(view().findViewById(R.id.waves) instanceof ViewFlipper);
    }

    /** El cambio de minuto no debe reiniciar la ola ni volver a mandar sus cuadros. */
    @Test
    public void minuteKeepsTheWaveRunning() {
        ViewFlipper waves = waves();
        waves.setDisplayedChild(10);
        Bitmap frame = bitmap(R.id.wave_10), top = bitmap(R.id.top);
        GlassWidget.refresh(context);
        assertSame(waves, waves());
        assertEquals(10, waves().getDisplayedChild());
        assertSame(frame, bitmap(R.id.wave_10));
        assertFalse(top == bitmap(R.id.top));
    }

    /** AppWidgetService rechaza el widget si sus imagenes pasan de una pantalla y media. */
    @Test
    public void imagesFitTheLimit() {
        long bytes = bytes(view());
        assertTrue("bytes: " + bytes, bytes < 1080L * 2400 * 4 * 3 / 2);
        System.out.println("widget bytes: " + bytes);
    }

    private static long bytes(View view) {
        long sum = 0;
        if (view instanceof ImageView && ((ImageView) view).getDrawable() instanceof BitmapDrawable) {
            sum += ((BitmapDrawable) ((ImageView) view).getDrawable()).getBitmap().getAllocationByteCount();
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) sum += bytes(group.getChildAt(i));
        }
        return sum;
    }

    private Bitmap bitmap(int view) {
        return ((BitmapDrawable) ((ImageView) view().findViewById(view)).getDrawable()).getBitmap();
    }

    private View view() {
        return shadowOf(manager).getViewFor(id);
    }

    private ViewFlipper waves() {
        return view().findViewById(R.id.waves);
    }

    private void battery(int level, boolean plugged) {
        context.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, level)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_PLUGGED, plugged ? BatteryManager.BATTERY_PLUGGED_AC : 0));
    }

    /** Deja una captura en build/widget para mirarla. */
    private void save(String name) throws Exception {
        View view = view();
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, W, H);
        Bitmap shot = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(shot);
        canvas.drawColor(Color.rgb(28, 33, 38));
        view.draw(canvas);
        File folder = new File("build/widget");
        folder.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".jpg"))) {
            shot.compress(Bitmap.CompressFormat.JPEG, 82, out);
        }
    }
}
