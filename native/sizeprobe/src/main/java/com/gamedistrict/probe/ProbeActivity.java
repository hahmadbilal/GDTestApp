package com.gamedistrict.probe;

import android.app.Activity;
import android.os.Bundle;

public class ProbeActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Probe.run(this);
    }
}
