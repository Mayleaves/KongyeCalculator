package com.kongye.calculator;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Desktop icon aliases hand task ownership to the stable calculator component. */
public final class LauncherActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Do not keep an alias as the task identity: disabling that icon closes its activities,
        // even with PackageManager.DONT_KILL_APP. The manifest relinquishes this task identity.
        startActivity(new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }
}
