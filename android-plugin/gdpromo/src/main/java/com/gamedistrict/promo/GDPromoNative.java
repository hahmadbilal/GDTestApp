package com.gamedistrict.promo;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Called from Unity C# through AndroidJavaClass. Every method catches everything:
 * an exception crossing JNI would surface in the game as an AndroidJavaException.
 */
public final class GDPromoNative {

    private static final String TAG = "GDPromo";
    private static final String PLAY_STORE_PACKAGE = "com.android.vending";

    private GDPromoNative() {
    }

    /**
     * Returns the subset of {@code packageNames} installed on this device. Only packages
     * declared in a {@code <queries>} element are visible on Android 11+.
     */
    public static String[] getInstalledPackages(Context context, String[] packageNames) {
        List<String> installed = new ArrayList<>();
        if (context == null || packageNames == null) {
            return new String[0];
        }
        try {
            PackageManager pm = context.getPackageManager();
            for (String name : packageNames) {
                if (isValidPackageName(name) && isInstalled(pm, name)) {
                    installed.add(name);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "getInstalledPackages failed", t);
        }
        return installed.toArray(new String[0]);
    }

    /**
     * Opens the Play Store page for {@code packageName}, falling back to the web page when
     * the Play Store app is missing. Returns false if nothing could be opened.
     */
    public static boolean openStore(final Activity activity, final String packageName, final String webUrl) {
        if (activity == null || !isValidPackageName(packageName)) {
            return false;
        }
        try {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    launchStore(activity, packageName, webUrl);
                }
            });
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "openStore failed", t);
            return false;
        }
    }

    private static void launchStore(Activity activity, String packageName, String webUrl) {
        try {
            Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + packageName));
            market.setPackage(PLAY_STORE_PACKAGE);
            activity.startActivity(market);
            return;
        } catch (ActivityNotFoundException ignored) {
        } catch (Throwable t) {
            Log.w(TAG, "Play Store intent failed", t);
        }
        try {
            Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse(webStoreUrl(packageName, webUrl)));
            activity.startActivity(web);
        } catch (Throwable t) {
            Log.w(TAG, "Web store intent failed", t);
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean isInstalled(PackageManager pm, String packageName) {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0));
            } else {
                pm.getPackageInfo(packageName, 0);
            }
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static String webStoreUrl(String packageName, String webUrl) {
        if (webUrl != null && webUrl.startsWith("https://play.google.com/")) {
            return webUrl;
        }
        return "https://play.google.com/store/apps/details?id=" + packageName;
    }

    static boolean isValidPackageName(String name) {
        if (name == null || name.isEmpty() || name.length() > 255) {
            return false;
        }
        String[] parts = name.split("\\.", -1);
        if (parts.length < 2) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || !Character.isLetter(part.charAt(0))) {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                char c = part.charAt(i);
                boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
                if (!ok) {
                    return false;
                }
            }
        }
        return true;
    }
}
