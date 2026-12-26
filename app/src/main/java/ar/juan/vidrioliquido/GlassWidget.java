package ar.juan.vidrioliquido;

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
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.widget.RemoteViews;

public class GlassWidget extends AppWidgetProvider {
    private static final String ACTION_TICK = "ar.juan.vidrioliquido.TICK";
    private static final long EVERY = 3 * 60 * 1000L;
    private static final int CHARGE_JOB = 1;

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_TICK.equals(action) || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            refresh(context);
            BatteryService.start(context);
        } else {
            super.onReceive(context, intent);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        // Sin despertar el telefono: si esta dormido, el aviso llega al encender la pantalla.
        context.getSystemService(AlarmManager.class).setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + EVERY, EVERY, tick(context));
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

    private static PendingIntent tick(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, GlassWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static int[] ids(Context context) {
        return AppWidgetManager.getInstance(context)
                .getAppWidgetIds(new ComponentName(context, GlassWidget.class));
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = ids(context);
        if (ids.length == 0) return;

        Battery battery = Battery.read(context);
        for (int id : ids) manager.updateAppWidget(id, build(context, manager.getAppWidgetOptions(id), battery));

        // Respaldo por si el sistema detuvo BatteryService: avisa al empezar a cargar.
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (!battery.charging && jobs.getPendingJob(CHARGE_JOB) == null) {
            jobs.schedule(new JobInfo.Builder(CHARGE_JOB, new ComponentName(context, ChargeJob.class))
                    .setRequiresCharging(true).build());
        }
    }

    private static RemoteViews build(Context context, Bundle options, Battery battery) {
        float density = context.getResources().getDisplayMetrics().density;
        int dpW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int dpH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (dpW <= 0) dpW = 350;
        if (dpH <= 0) dpH = 160;
        int w = clamp(Math.round(dpW * density), 200, 1400);
        int h = clamp(Math.round(dpH * density), 120, 1000);
        float u = Math.min(h / 444f, w / 700f);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.glass_widget);
        views.setImageViewBitmap(R.id.glass, GlassPainter.draw(w, h, battery.percent,
                battery.charging ? context.getString(R.string.charging) : null));

        // Hora: lo mas grande que entre, con la base siempre a la misma altura
        Paint paint = new Paint();
        paint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        paint.setTextSize(100);
        float size = Math.min(330 * u, w * .86f / (paint.measureText("00:00") / 100));
        paint.setTextSize(size);
        float digits = size * .71f, middle = h * .6f;
        int top = Math.max(0, Math.round(middle + digits / 2 + paint.getFontMetrics().ascent));
        views.setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_PX, size);
        views.setViewPadding(R.id.clock, 0, top, 0, 0);

        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(38 * u);
        int dateTop = Math.max(0, Math.round(96 * u + paint.getFontMetrics().ascent));
        views.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_PX, 38 * u);
        views.setViewPadding(R.id.date, Math.round(62 * u), dateTop, 0, 0);

        views.setContentDescription(R.id.tap_battery, context.getString(
                battery.charging ? R.string.battery_charging : R.string.battery_level, battery.percent));
        views.setContentDescription(R.id.tap_clock, context.getString(R.string.open_alarms));
        views.setOnClickPendingIntent(R.id.tap_battery, TapActivity.intent(context, TapActivity.BATTERY));
        views.setOnClickPendingIntent(R.id.tap_clock, TapActivity.intent(context, TapActivity.ALARMS));
        return views;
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
