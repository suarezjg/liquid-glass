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

/**
 * Android solo avisa del cargador y del nivel a una app que esta en marcha.
 * Este servicio escucha esos avisos y redibuja el widget apenas algo cambia.
 */
public class BatteryService extends Service {
    private static final String CHANNEL = "battery";
    private int lastPercent = -1;
    private boolean lastCharging;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            sync();
        }
    };

    static void start(Context context) {
        if (GlassWidget.ids(context).length == 0) return;
        try {
            context.startForegroundService(new Intent(context, BatteryService.class));
        } catch (IllegalStateException notAllowedNow) {
            // Android no lo permite desde segundo plano: arranca al tocar el widget o abrir la app.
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
        registerReceiver(receiver, filter);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (GlassWidget.ids(this).length == 0) {
            stopSelf();
            return START_NOT_STICKY;
        }
        sync();
        return START_STICKY;
    }

    private void sync() {
        // Con la pantalla apagada no dibuja nada: se pone al dia al encenderla.
        if (!getSystemService(PowerManager.class).isInteractive()) return;
        GlassWidget.Battery now = GlassWidget.Battery.read(this);
        if (now.percent == lastPercent && now.charging == lastCharging) return;
        lastPercent = now.percent;
        lastCharging = now.charging;
        GlassWidget.refresh(this);
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(receiver);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
