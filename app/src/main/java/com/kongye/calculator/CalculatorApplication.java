package com.kongye.calculator;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.Arrays;

/** Coalesces theme requests and synchronizes the launcher after the app enters the background. */
public final class CalculatorApplication extends Application {
    static final String ICON_PENDING = "launcher_icon_sync_pending";
    static final long ICON_SYNC_DELAY_MS = 1500;
    private int startedActivities;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable iconSync = () -> { if (startedActivities == 0) flushPendingIcon(); };

    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity activity, Bundle state) { }
            @Override public void onActivityStarted(Activity activity) {
                handler.removeCallbacks(iconSync);
                startedActivities++;
            }
            @Override public void onActivityResumed(Activity activity) {
                CalculatorTaskAppearance.apply(activity, appearance(activity).getBoolean("dark", false));
            }
            @Override public void onActivityPaused(Activity activity) { }
            @Override public void onActivityStopped(Activity activity) {
                startedActivities = Math.max(0, startedActivities - 1);
                if (startedActivities == 0 && !activity.isChangingConfigurations()) {
                    handler.removeCallbacks(iconSync);
                    handler.postDelayed(iconSync, ICON_SYNC_DELAY_MS);
                }
            }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
            @Override public void onActivityDestroyed(Activity activity) { }
        });
    }

    private static SharedPreferences appearance(Context context) {
        return context.getSharedPreferences("calculator_shell", Context.MODE_PRIVATE);
    }

    static void requestIconSync(Context context, boolean dark) {
        // Never replace launcher components while a calculator window is visible. In particular,
        // changing themes repeatedly in the foreground must not add/remove desktop icons.
        appearance(context).edit().putBoolean("dark", dark).putBoolean(ICON_PENDING, true).apply();
    }

    private void flushPendingIcon() {
        SharedPreferences prefs = appearance(this);
        if (!prefs.getBoolean(ICON_PENDING, false)) return;
        boolean dark = prefs.getBoolean("dark", false);
        PackageManager pm = getPackageManager();
        ComponentName target = new ComponentName(this, getPackageName() + (dark ? ".LauncherDark" : ".LauncherLight"));
        ComponentName other = new ComponentName(this, getPackageName() + (dark ? ".LauncherLight" : ".LauncherDark"));
        try {
            boolean enable = pm.getComponentEnabledSetting(target) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
            boolean disable = pm.getComponentEnabledSetting(other) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
            if (Build.VERSION.SDK_INT >= 33 && (enable || disable)) {
                // One package update, with no intermediate state containing two launcher entries.
                pm.setComponentEnabledSettings(Arrays.asList(
                    new PackageManager.ComponentEnabledSetting(target, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP),
                    new PackageManager.ComponentEnabledSetting(other, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)));
            } else if (Build.VERSION.SDK_INT < 33) {
                if (enable) {
                    pm.setComponentEnabledSetting(target, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
                }
                if (disable) {
                    pm.setComponentEnabledSetting(other, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
                }
            }
            prefs.edit().putBoolean(ICON_PENDING, false).apply();
        } catch (RuntimeException error) {
            // Leave the request pending so a later background transition can retry it.
            Log.w("CalculatorAppearance", "Unable to synchronize background launcher icon", error);
        }
    }
}
