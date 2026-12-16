package com.gamedistrict.host;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.gamedistrict.promo.GDPromoAndroid;
import com.gamedistrict.promo.GDPromoCore;
import com.gamedistrict.promo.GDPromoListener;
import com.gamedistrict.promo.GDPromoRenderer;
import org.json.JSONObject;

/**
 * Native host without Unity: load (start + state), show (icon tap -> core -> renderer), close (host
 * dismisses -> core). With the extra "auto" it taps the icon itself and closes after 4 s, for a
 * scripted run; with "crash" it throws from the listener so the stack passes through the core.
 */
public final class HostActivity extends Activity implements GDPromoListener, GDPromoRenderer {
    private static final String TAG = "GDPromoHost";
    private static final String SERVER = "https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site";
    private static final String GAMES = "[{\"package\":\"com.example.game1\",\"ios_scheme\":\"gdgame1\"},"
            + "{\"package\":\"com.example.game2\",\"ios_scheme\":\"gdgame2\"},"
            + "{\"package\":\"com.example.game3\",\"ios_scheme\":\"gdgame3\"},"
            + "{\"package\":\"com.example.game4\",\"ios_scheme\":\"gdgame4\"}]";

    private final Handler main = new Handler(Looper.getMainLooper());
    private GDPromoCore core;
    private TextView status;
    private Button icon;
    private boolean auto, crash, tapped;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        auto = getIntent().getBooleanExtra("auto", false);
        crash = getIntent().getBooleanExtra("crash", false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 160, 48, 48);
        status = new TextView(this);
        status.setText("loading…");
        icon = new Button(this);
        icon.setText("Promo icon");
        icon.setEnabled(false);
        icon.setOnClickListener(v -> tapIcon());
        root.addView(status);
        root.addView(icon);
        setContentView(root);

        core = GDPromoAndroid.create(this);
        core.setListener(this);
        core.setRenderer(this);
        core.setLevel(10);
        boolean ok = core.start("host-key", SERVER, null, "native", GAMES);
        Log.i(TAG, "load: version " + GDPromoCore.VERSION + " start " + ok);
    }

    @Override public void onStateChanged(String stateJson) {
        if (crash) throw new IllegalStateException("forced host crash from the core's state callback");
        Log.i(TAG, "state " + stateJson);
        boolean visible = stateJson.contains("\"icon_visible\":true");
        icon.setEnabled(visible);
        status.setText(visible ? "icon visible: " + field(stateJson, "name") : "icon hidden");
        if (auto && visible && !tapped) { tapped = true; main.postDelayed(this::tapIcon, 1000); }
    }

    private void tapIcon() {
        boolean shown = core.iconTapped();
        Log.i(TAG, "show: iconTapped -> " + shown + ", promoShowing " + core.getPromoShowing());
    }

    @Override public void showPromo(String stateJson) {
        Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.rgb(20, 40, 90));
        TextView title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);
        title.setText(field(stateJson, "name") + "\n" + field(stateJson, "store_id") + "\n(native full-screen container)");
        Button close = new Button(this);
        close.setText("Close");
        close.setOnClickListener(v -> d.dismiss());
        box.addView(title);
        box.addView(close);
        d.setContentView(box);
        d.setOnDismissListener(x -> {
            core.promoClosed();
            Log.i(TAG, "close: promoClosed, promoShowing " + core.getPromoShowing());
        });
        d.show();
        Log.i(TAG, "show: renderer shows item " + field(stateJson, "item_id") + " " + field(stateJson, "store_id"));
        if (auto) main.postDelayed(d::dismiss, 4000);
    }

    @Override protected void onDestroy() { core.stop(); super.onDestroy(); }

    private static String field(String json, String key) {
        try { return new JSONObject(json).optString(key, ""); } catch (Exception e) { return ""; }
    }
}
