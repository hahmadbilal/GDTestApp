package com.gamedistrict.host;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.gamedistrict.promo.GDPromoAndroid;
import com.gamedistrict.promo.GDPromoCore;
import com.gamedistrict.promo.GDPromoListener;
import com.gamedistrict.promo.GDPromoOptions;
import org.json.JSONObject;

/**
 * Native host without Unity. It only draws the icon and listens for messages: the SDK opens its own
 * full-screen container, store and lifecycle handling. Extras: "server" (default: the fake server on
 * the emulator's host machine), "auto" taps the icon once it shows, "crash" throws from the listener.
 */
public final class HostActivity extends Activity implements GDPromoListener {
    private static final String TAG = "GDPromoHost";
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
        String server = getIntent().getStringExtra("server");
        if (server == null) server = "http://10.0.2.2:9000";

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
        core.setVerboseLogging(true);
        core.setLevel(10);
        GDPromoOptions options = new GDPromoOptions();
        options.setPromotedGamesJson(GAMES);
        boolean ok = core.start("host-key", server, options);
        Log.i(TAG, "load: version " + GDPromoCore.VERSION + " start " + ok + " server " + server);
    }

    @Override public void onMessage(String json) {
        if (crash) throw new IllegalStateException("forced host crash from the core's message callback");
        Log.i(TAG, "message " + json);
        String type = field(json, "type");
        if (type.equals("state")) {
            boolean visible = json.contains("\"icon_visible\":true");
            icon.setEnabled(visible);
            status.setText(visible ? "icon visible: item " + field(json, "item_id") + "\n" + field(json, "icon_path") : "icon hidden");
            if (auto && visible && !tapped) { tapped = true; main.postDelayed(this::tapIcon, 1000); }
        } else if (type.equals("opened")) {
            status.setText("promo open: item " + field(json, "item_id"));
        } else if (type.equals("closed")) {
            status.setText("promo closed: " + field(json, "reason"));
        }
    }

    private void tapIcon() {
        boolean shown = core.iconTapped();
        Log.i(TAG, "show: iconTapped -> " + shown);
    }

    @Override protected void onDestroy() { if (isFinishing()) core.stop(); super.onDestroy(); }

    private static String field(String json, String key) {
        try { return new JSONObject(json).optString(key, ""); } catch (Exception e) { return ""; }
    }
}
