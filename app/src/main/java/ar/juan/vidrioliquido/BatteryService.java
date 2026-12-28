package ar.juan.vidrioliquido;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.os.PowerManager;
import android.text.format.DateFormat;

import java.util.Locale;
import java.util.TimeZone;

/**
 * Android solo avisa del minuto, el cargador y el nivel a una app que esta en marcha.
 * Este servicio escucha esos avisos y redibuja el widget apenas algo cambia.
 */
public class BatteryService extends Service {
    private static final String CHANNEL = "battery";
    /** Mientras es true, la hora de vidrio esta al dia. */
    static volatile boolean running;
    private String last = "";

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            sync(false);
        }
    };

    static void start(Context context) {
        if (GlassWidget.ids(context).length == 0) return;
        try {
            context.startForegroundService(new Intent(context, BatteryService.class));
        } catch (IllegalStateException notAllowedNow) {
            // Desde segundo plano Android solo lo permite sin optimizacion de bateria (boton en la app).
            // Si no, arranca al tocar el widget o abrir la app.
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                CHANNEL, getString(R.string.live_battery), NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.icon_fg)
                .setContentTitle(getString(R.string.live_battery))
                .setOngoing(true)
                .build());

        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_LOCALE_CHANGED);
        registerReceiver(receiver, filter);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (GlassWidget.ids(this).length == 0) {
            stopSelf();
            return START_NOT_STICKY;
        }
        running = true;
        sync(true);
        return START_STICKY;
    }

    private void sync(boolean force) {
        // Con la pantalla apagada no dibuja nada: se pone al dia al encenderla.
        if (!force && !getSystemService(PowerManager.class).isInteractive()) return;
        GlassWidget.Battery now = GlassWidget.Battery.read(this);
        String state = System.currentTimeMillis() / 60000 + "|" + now.percent + "|" + now.charging
                + "|" + getSystemService(PowerManager.class).isPowerSaveMode()
                + "|" + TimeZone.getDefault().getID() + "|" + Locale.getDefault()
                + "|" + DateFormat.is24HourFormat(this);
        if (!force && state.equals(last)) return;
        last = state;
        GlassWidget.refresh(this);
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(receiver);
        running = false;
        GlassWidget.refresh(this);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
