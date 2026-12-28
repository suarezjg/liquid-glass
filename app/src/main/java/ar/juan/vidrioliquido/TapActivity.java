package ar.juan.vidrioliquido;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;

/** Sin pantalla propia: actualiza el widget y abre alarmas, bateria o calendario. */
public class TapActivity extends Activity {
    static final int ALARMS = 1, BATTERY = 2, CALENDAR = 3;

    static PendingIntent intent(Context context, int what) {
        Intent intent = new Intent(context, TapActivity.class).putExtra("what", what);
        return PendingIntent.getActivity(context, what, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        GlassWidget.startOrRefresh(this);
        for (Intent target : targets(getIntent().getIntExtra("what", ALARMS))) {
            try {
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            } catch (RuntimeException unavailable) {
                // Este telefono no la tiene: prueba con la siguiente.
            }
        }
        finish();
    }

    /** De la mas indicada a la de respaldo. Ninguna nombra una app: decide el telefono. */
    private static Intent[] targets(int what) {
        switch (what) {
            case BATTERY:
                return new Intent[]{new Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                        new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), new Intent(Settings.ACTION_SETTINGS)};
            case CALENDAR:
                // El calendario predeterminado, en el dia de hoy; si no lo admite, solo lo abre.
                Uri.Builder today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time");
                ContentUris.appendId(today, System.currentTimeMillis());
                return new Intent[]{new Intent(Intent.ACTION_VIEW, today.build()),
                        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)};
            default:
                return new Intent[]{new Intent(AlarmClock.ACTION_SHOW_ALARMS),
                        new Intent(Settings.ACTION_DATE_SETTINGS)};
        }
    }
}
