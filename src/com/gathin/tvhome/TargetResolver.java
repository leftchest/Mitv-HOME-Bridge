package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TargetResolver {
    private static final String BOOTSTRAP_PACKAGE = "home.quiet.tv";
    private static final String BOOTSTRAP_ACTIVITY = "home.quiet.tv.HomeActivity";

    private TargetResolver() {
    }

    static Target resolveForHome(Context context) {
        Target saved = TargetStore.load(context);
        if (saved != null) {
            Target exact = validate(context, saved.packageName, saved.activityName,
                    saved.category);
            if (exact != null) {
                return exact;
            }
            Target updated = firstForPackage(context, saved.packageName);
            if (updated != null) {
                return updated;
            }
            return null;
        }

        return validate(context, BOOTSTRAP_PACKAGE, BOOTSTRAP_ACTIVITY, Target.HOME);
    }

    static List<Target> available(Context context) {
        PackageManager manager = context.getPackageManager();
        Map<String, Target> targets = new LinkedHashMap<>();
        addCategory(context, manager, targets, Target.HOME);
        addCategory(context, manager, targets, Target.LEANBACK);
        addCategory(context, manager, targets, Target.LAUNCHER);

        List<Target> result = new ArrayList<>(targets.values());
        Collections.sort(result, new Comparator<Target>() {
            @Override
            public int compare(Target left, Target right) {
                int priority = Integer.compare(priority(left.category), priority(right.category));
                if (priority != 0) {
                    return priority;
                }
                int label = left.appLabel.compareToIgnoreCase(right.appLabel);
                if (label != 0) {
                    return label;
                }
                int entry = left.entryLabel.compareToIgnoreCase(right.entryLabel);
                if (entry != 0) {
                    return entry;
                }
                return left.activityName.compareTo(right.activityName);
            }
        });
        return result;
    }

    static boolean launch(Context context, Target target) {
        if (target == null) {
            return false;
        }
        Intent exact = new Intent(Intent.ACTION_MAIN)
                .addCategory(target.category)
                .setComponent(new ComponentName(target.packageName, target.activityName));
        if (start(context, exact)) {
            return true;
        }

        PackageManager manager = context.getPackageManager();
        Intent leanback = manager.getLeanbackLaunchIntentForPackage(target.packageName);
        if (start(context, leanback)) {
            return true;
        }
        return start(context, manager.getLaunchIntentForPackage(target.packageName));
    }

    private static Target firstForPackage(Context context, String packageName) {
        for (Target target : available(context)) {
            if (packageName.equals(target.packageName)) {
                return target;
            }
        }
        return null;
    }

    private static Target validate(Context context, String packageName,
            String activityName, String category) {
        if (context.getPackageName().equals(packageName)) {
            return null;
        }
        PackageManager manager = context.getPackageManager();
        try {
            ActivityInfo info = manager.getActivityInfo(
                    new ComponentName(packageName, activityName), queryFlags());
            if (!usable(info)) {
                return null;
            }
            return build(manager, info, category);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return null;
        }
    }

    private static void addCategory(Context context, PackageManager manager,
            Map<String, Target> targets, String category) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(category);
        List<ResolveInfo> resolved = manager.queryIntentActivities(intent, queryFlags());
        if (resolved == null) {
            return;
        }
        for (ResolveInfo item : resolved) {
            ActivityInfo info = item.activityInfo;
            if (!usable(info) || excluded(context, info)) {
                continue;
            }
            String key = info.packageName + "/" + info.name;
            if (!targets.containsKey(key)) {
                targets.put(key, build(manager, info, category));
            }
        }
    }

    private static boolean excluded(Context context, ActivityInfo info) {
        if (context.getPackageName().equals(info.packageName)) {
            return true;
        }
        if ("android".equals(info.packageName)) {
            return true;
        }
        return "com.xiaomi.mitv.settings".equals(info.packageName)
                && info.name.endsWith("FallbackHome");
    }

    private static boolean usable(ActivityInfo info) {
        return info != null
                && info.exported
                && info.enabled
                && info.applicationInfo != null
                && info.applicationInfo.enabled;
    }

    private static Target build(PackageManager manager, ActivityInfo info, String category) {
        String appLabel = info.applicationInfo.loadLabel(manager).toString();
        String entryLabel = info.loadLabel(manager).toString();
        return new Target(info.packageName, info.name, category, appLabel, entryLabel);
    }

    private static boolean start(Context context, Intent intent) {
        if (intent == null) {
            return false;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            context.startActivity(intent);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static int priority(String category) {
        if (Target.HOME.equals(category)) {
            return 0;
        }
        if (Target.LEANBACK.equals(category)) {
            return 1;
        }
        return 2;
    }

    private static int queryFlags() {
        if (Build.VERSION.SDK_INT >= 24) {
            return PackageManager.MATCH_DIRECT_BOOT_AWARE
                    | PackageManager.MATCH_DIRECT_BOOT_UNAWARE;
        }
        return 0;
    }
}
