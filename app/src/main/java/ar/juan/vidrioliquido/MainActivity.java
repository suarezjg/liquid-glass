package ar.juan.vidrioliquido;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0E1215, 0xFF39424A, 0xFF0B0D10}));

        ImageView preview = new ImageView(this);
        preview.setImageResource(R.drawable.preview);
        preview.setAdjustViewBounds(true);
        root.addView(preview);

        Button add = new Button(this);
        add.setText(R.string.add_widget);
        add.setAllCaps(false);
        add.setOnClickListener(v -> {
            AppWidgetManager manager = getSystemService(AppWidgetManager.class);
            if (manager.isRequestPinAppWidgetSupported()) {
                manager.requestPinAppWidget(new ComponentName(this, GlassWidget.class), null, null);
            }
        });
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wide.topMargin = pad;
        root.addView(add, wide);

        Switch animate = new Switch(this);
        animate.setText(R.string.animate_liquid);
        animate.setTextColor(Color.WHITE);
        animate.setTextSize(17);
        animate.setChecked(GlassWidget.animated(this));
        animate.setOnCheckedChangeListener((view, on) -> GlassWidget.setAnimated(this, on));
        root.addView(animate, wide);

        TextView hint = new TextView(this);
        hint.setText(R.string.hint);
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(15);
        root.addView(hint, wide);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        GlassWidget.startOrRefresh(this);
    }
}
