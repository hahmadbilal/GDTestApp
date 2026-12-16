package com.gamedistrict.probe;

import android.app.Activity;
import com.gamedistrict.promo.UnityBridge;

/** Same calls Unity's C# makes through AndroidJavaClass. */
public final class Probe {
    public static void run(Activity activity) {
        UnityBridge.start(activity, "probe-key", "https://promo.example.com", null, "[]", "GDPromoRunner", false);
        UnityBridge.setLevel(3);
        String state = UnityBridge.getStateJson();
        UnityBridge.stop();
        android.util.Log.i("probe", UnityBridge.version() + " " + state);
    }
}
