package com.kongye.calculator;

import android.app.Activity;
import android.app.ActivityManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import java.util.WeakHashMap;

/** Current palette for Recents/return-to-desktop, independent of the deferred desktop icon. */
final class CalculatorTaskAppearance {
    private static final WeakHashMap<Activity, Boolean> applied = new WeakHashMap<>();
    private static Bitmap lightIcon, darkIcon;
    private CalculatorTaskAppearance() { }

    @SuppressWarnings("deprecation")
    static void apply(Activity activity, boolean dark) {
        Boolean previous = applied.get(activity);
        if (previous != null && previous == dark) return;
        int color = Color.parseColor(dark ? "#1C1F27" : "#FFFFFF");
        if (Build.VERSION.SDK_INT >= 28) {
            // Same resource-backed task icon used by KongyeLocation on modern Android. Unlike
            // the generic application icon, this explicit resource cannot follow the old palette.
            activity.setTaskDescription(new ActivityManager.TaskDescription("空叶计算器",
                dark ? R.mipmap.ic_launcher_dark : R.mipmap.ic_launcher_light, color));
            applied.put(activity, dark);
            return;
        }
        Bitmap icon = dark ? darkIcon : lightIcon;
        if (icon == null) {
            // As in KongyeLocation's TaskAppearance, compose explicit layers. Some OEM loaders
            // substitute the application's default light mipmap for a requested dark icon.
            Drawable foreground = activity.getDrawable(dark ? R.drawable.ic_launcher_dark_foreground : R.drawable.ic_launcher_light_foreground);
            Drawable drawable = new AdaptiveIconDrawable(new ColorDrawable(color), foreground);
            icon = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            drawable.setBounds(0, 0, 128, 128);
            drawable.draw(new Canvas(icon));
            if (dark) darkIcon = icon; else lightIcon = icon;
        }
        activity.setTaskDescription(new ActivityManager.TaskDescription("空叶计算器", icon, color));
        applied.put(activity, dark);
    }
}
