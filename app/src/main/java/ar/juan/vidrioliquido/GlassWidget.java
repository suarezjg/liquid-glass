package ar.juan.vidrioliquido;

import android.animation.ValueAnimator;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class GlassWidget extends AppWidgetProvider {
    private static final String ACTION_TICK = "ar.juan.vidrioliquido.TICK";
    private static final long EVERY = 3 * 60 * 1000L;
    private static final int CHARGE_JOB = 1;
    /** Un ciclo de la ola: lento en reposo, algo mas vivo al cargar. */
    private static final int CYCLE = 6000, CYCLE_CHARGING = 4500;
    /** Que fondo y que ola tiene ya cada widget: si no cambian, solo se manda la hora. */
    private static final Map<Integer, String> sent = new HashMap<>();

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_TICK.equals(action) || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            // Si el servicio se detuvo, vuelve al reloj de Android e intenta arrancarlo de nuevo.
            startOrRefresh(context);
        } else {
            super.onReceive(context, intent);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        // Lo pide el sistema, tambien cada media hora: se manda todo de nuevo.
        sent.clear();
        watch(context);
        refresh(context);
        BatteryService.start(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        refresh(context);
    }

    @Override
    public void onDisabled(Context context) {
        context.getSystemService(AlarmManager.class).cancel(tick(context));
        context.getSystemService(JobScheduler.class).cancel(CHARGE_JOB);
        context.stopService(new Intent(context, BatteryService.class));
    }

    /** Cada pocos minutos revisa que el servicio siga en marcha. HyperOS borra este aviso si cierra la app a la fuerza. */
    private static void watch(Context context) {
        // Sin despertar el telefono: si esta dormido, el aviso llega al encender la pantalla.
        context.getSystemService(AlarmManager.class).setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + EVERY, EVERY, tick(context));
    }

    private static PendingIntent tick(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, GlassWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static int[] ids(Context context) {
        return AppWidgetManager.getInstance(context)
                .getAppWidgetIds(new ComponentName(context, GlassWidget.class));
    }

    /** El servicio dibuja al arrancar; si no puede arrancar, se dibuja aca con el reloj de Android. */
    static void startOrRefresh(Context context) {
        if (ids(context).length > 0) watch(context);
        if (!BatteryService.running) refresh(context);
        BatteryService.start(context);
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = ids(context);
        if (ids.length == 0) return;

        Battery battery = Battery.read(context);
        for (int id : ids) update(context, manager, id, battery);

        // Respaldo por si el sistema detuvo BatteryService: avisa al empezar a cargar.
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (!battery.charging && jobs.getPendingJob(CHARGE_JOB) == null) {
            jobs.schedule(new JobInfo.Builder(CHARGE_JOB, new ComponentName(context, ChargeJob.class))
                    .setRequiresCharging(true).build());
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("widget", Context.MODE_PRIVATE);
    }

    static boolean animated(Context context) {
        return prefs(context).getBoolean("animated", true);
    }

    static void setAnimated(Context context, boolean on) {
        prefs(context).edit().putBoolean("animated", on).apply();
        refresh(context);
    }

    /** Quieto con el ahorro de bateria, al 100% o si el telefono tiene las animaciones apagadas. */
    private static boolean moving(Context context, Battery battery) {
        return animated(context) && battery.percent > 0 && battery.percent < 100
                && !context.getSystemService(PowerManager.class).isPowerSaveMode()
                && ValueAnimator.areAnimatorsEnabled();
    }

    private static void update(Context context, AppWidgetManager manager, int id, Battery battery) {
        Bundle options = manager.getAppWidgetOptions(id);
        float density = context.getResources().getDisplayMetrics().density;
        int dpW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int dpH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (dpW <= 0) dpW = 350;
        if (dpH <= 0) dpH = 160;
        int w = clamp(Math.round(dpW * density), 200, 1400);
        int h = clamp(Math.round(dpH * density), 120, 1000);
        float u = Math.min(h / 444f, w / 700f);

        // Con el servicio activo la hora es de vidrio y se redibuja cada minuto.
        // Sin el, la lleva el reloj de Android, que nunca se atrasa.
        boolean glass = BatteryService.running;
        String time = null, date = null;
        if (glass) {
            Date today = new Date();
            Locale locale = Locale.getDefault();
            time = new SimpleDateFormat(DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm", locale).format(today);
            date = new SimpleDateFormat("EEE, d MMM", locale).format(today).replace(".", "");
            date = date.substring(0, 1).toUpperCase(locale) + date.substring(1);
        }

        GlassPainter painter = new GlassPainter(w, h, battery.percent, battery.charging);
        int[] frames = frameIds(context);
        int squeeze = moving(context, battery) ? squeeze(context, painter, w, h, frames.length) : 0;
        boolean moving = squeeze > 0;

        RemoteViews views = new RemoteViews(context.getPackageName(),
                moving ? R.layout.glass_widget : R.layout.glass_widget_still);
        views.setImageViewBitmap(R.id.top, painter.front(context, time, date));
        views.setContentDescription(R.id.tap_clock, (time == null ? "" : time + ", ")
                + context.getString(R.string.open_alarms));

        // Cada minuto cambia solo la hora: el liquido sigue su curso sin volver a dibujarse.
        String state = w + "|" + h + "|" + battery.percent + "|" + battery.charging + "|" + moving + "|" + glass;
        if (state.equals(sent.get(id))) {
            manager.partiallyUpdateAppWidget(id, views);
            return;
        }

        views.setImageViewBitmap(R.id.glass, painter.back());
        views.setViewPadding(R.id.waves, 0, painter.bandTop, 0, h - painter.bandBottom);
        if (moving) {
            for (int i = 0; i < frames.length; i++) {
                views.setImageViewBitmap(frames[i], painter.surface(i / (float) frames.length, squeeze));
            }
            views.setInt(R.id.waves, "setFlipInterval",
                    (battery.charging ? CYCLE_CHARGING : CYCLE) / frames.length);
        } else {
            views.setImageViewBitmap(R.id.waves, painter.surface(0, 1));
        }
        // Medida exacta: asi la franja que se mueve calza al pixel con el resto del panel.
        views.setViewLayoutWidth(R.id.panel, w, TypedValue.COMPLEX_UNIT_PX);
        views.setViewLayoutHeight(R.id.panel, h, TypedValue.COMPLEX_UNIT_PX);
        views.setViewVisibility(R.id.clock, glass ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.date, glass ? View.GONE : View.VISIBLE);

        // Reloj de Android, de respaldo: lo mas grande que entre, con la base siempre a la misma altura
        Paint paint = new Paint();
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(100);
        float size = Math.min(300 * u, w * .86f / (paint.measureText("00:00") / 100));
        paint.setTextSize(size);
        float digits = size * .71f, middle = h * .63f;
        int top = Math.max(0, Math.round(middle + digits / 2 + paint.getFontMetrics().ascent));
        views.setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_PX, size);
        views.setViewPadding(R.id.clock, 0, top, 0, 0);

        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(54 * u);
        int dateTop = Math.max(0, Math.round(110 * u + paint.getFontMetrics().ascent));
        views.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_PX, 54 * u);
        views.setViewPadding(R.id.date, Math.round(60 * u), dateTop, 0, 0);

        views.setContentDescription(R.id.tap_battery, context.getString(
                battery.charging ? R.string.battery_charging : R.string.battery_level, battery.percent));
        views.setOnClickPendingIntent(R.id.tap_battery, TapActivity.intent(context, TapActivity.BATTERY));
        views.setOnClickPendingIntent(R.id.tap_date, TapActivity.intent(context, TapActivity.CALENDAR));
        views.setContentDescription(R.id.tap_date, context.getString(R.string.open_calendar));
        views.setOnClickPendingIntent(R.id.tap_clock, TapActivity.intent(context, TapActivity.ALARMS));
        manager.updateAppWidget(id, views);
        sent.put(id, state);
    }

    private static int[] frameIds(Context context) {
        TypedArray array = context.getResources().obtainTypedArray(R.array.wave_frames);
        int[] ids = new int[array.length()];
        for (int i = 0; i < ids.length; i++) ids[i] = array.getResourceId(i, 0);
        array.recycle();
        return ids;
    }

    /** Android limita las imagenes de un widget a una pantalla y media. Devuelve 0 si la ola no entra. */
    private static int squeeze(Context context, GlassPainter painter, int w, int h, int frames) {
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        long room = (long) (screen.widthPixels * (long) screen.heightPixels * 1.5 * .85) - 2L * w * h;
        for (int squeeze = 3; squeeze <= 8; squeeze++) {
            if ((long) frames * (w / squeeze) * (painter.bandBottom - painter.bandTop) <= room) return squeeze;
        }
        return 0;
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    static final class Battery {
        final int percent;
        final boolean charging;

        Battery(int percent, boolean charging) {
            this.percent = percent;
            this.charging = charging;
        }

        static Battery read(Context context) {
            Intent now = context.getApplicationContext()
                    .registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (now == null) {
                BatteryManager manager = context.getSystemService(BatteryManager.class);
                return new Battery(clamp(manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), 0, 100),
                        manager.isCharging());
            }
            int level = now.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            int scale = Math.max(1, now.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
            boolean plugged = now.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            return new Battery(clamp(Math.round(level * 100f / scale), 0, 100), plugged);
        }
    }
}
