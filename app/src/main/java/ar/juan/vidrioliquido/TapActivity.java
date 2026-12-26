package ar.juan.vidrioliquido;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.Settings;

/** Sin pantalla propia: actualiza el widget y abre alarmas o bateria. */
public class TapActivity extends Activity {
    static final int ALARMS = 1, BATTERY = 2;

    static PendingIntent intent(Context context, int what) {
        Intent intent = new Intent(context, TapActivity.class).putExtra("what", what);
        return PendingIntent.getActivity(context, what, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        GlassWidget.refresh(this);
        BatteryService.start(this);
        String[] actions = getIntent().getIntExtra("what", ALARMS) == BATTERY
                ? new String[]{Intent.ACTION_POWER_USAGE_SUMMARY, Settings.ACTION_BATTERY_SAVER_SETTINGS, Settings.ACTION_SETTINGS}
                : new String[]{AlarmClock.ACTION_SHOW_ALARMS, Settings.ACTION_DATE_SETTINGS};
        for (String action : actions) {
            try {
                startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            } catch (RuntimeException unavailable) {
                // Este telefono no la tiene: prueba con la siguiente.
            }
        }
        finish();
    }
}
