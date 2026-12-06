package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private boolean forwarding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        forward();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        forward();
    }

    private void forward() {
        if (forwarding) {
            return;
        }
        forwarding = true;

        Target target = TargetResolver.resolveForHome(this);
        if (target != null && TargetResolver.launch(this, target)) {
            TargetStore.saveIfChanged(this, target);
            forwarding = false;
            finish();
            return;
        }

        Intent settings = new Intent(this, SettingsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(SettingsActivity.EXTRA_RECOVERY, true);
        try {
            startActivity(settings);
        } catch (RuntimeException unavailable) {
            Toast.makeText(this, "目标桌面不可用", Toast.LENGTH_LONG).show();
        }
        forwarding = false;
        finish();
    }
}
