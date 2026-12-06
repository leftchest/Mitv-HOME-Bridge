package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Build;

final class TargetStore {
    private static final String NAME = "home_bridge_target";
    private static final String PACKAGE = "package";
    private static final String ACTIVITY = "activity";
    private static final String CATEGORY = "category";

    private TargetStore() {
    }

    private static SharedPreferences preferences(Context context) {
        Context storage = context;
        if (Build.VERSION.SDK_INT >= 24) {
            storage = context.createDeviceProtectedStorageContext();
        }
        return storage.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static Target load(Context context) {
        SharedPreferences preferences = preferences(context);
        String packageName = preferences.getString(PACKAGE, "");
        String activityName = preferences.getString(ACTIVITY, "");
        if (packageName.isEmpty() || activityName.isEmpty()) {
            return null;
        }
        String category = preferences.getString(CATEGORY, Target.HOME);
        if (!Target.HOME.equals(category)
                && !Target.LEANBACK.equals(category)
                && !Target.LAUNCHER.equals(category)) {
            category = Target.HOME;
        }

        String appLabel = packageName;
        String entryLabel = activityName;
        PackageManager manager = context.getPackageManager();
        try {
            ActivityInfo info = manager.getActivityInfo(
                    new ComponentName(packageName, activityName), 0);
            if (info.applicationInfo != null) {
                appLabel = info.applicationInfo.loadLabel(manager).toString();
            }
            entryLabel = info.loadLabel(manager).toString();
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            // Keep the stored identity; target validation reports unavailability.
        }
        return new Target(packageName, activityName, category, appLabel, entryLabel);
    }

    static void saveIfChanged(Context context, Target target) {
        Target current = load(context);
        if (current != null && current.sameComponent(target)) {
            return;
        }
        preferences(context)
                .edit()
                .putString(PACKAGE, target.packageName)
                .putString(ACTIVITY, target.activityName)
                .putString(CATEGORY, target.category)
                .commit();
    }
}
