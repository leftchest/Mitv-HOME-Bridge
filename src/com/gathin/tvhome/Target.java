package com.gathin.tvhome;

import android.content.Intent;

final class Target {
    static final String HOME = Intent.CATEGORY_HOME;
    static final String LEANBACK = Intent.CATEGORY_LEANBACK_LAUNCHER;
    static final String LAUNCHER = Intent.CATEGORY_LAUNCHER;

    final String packageName;
    final String activityName;
    final String category;
    final String appLabel;
    final String entryLabel;

    Target(String packageName, String activityName, String category,
            String appLabel, String entryLabel) {
        this.packageName = packageName;
        this.activityName = activityName;
        this.category = category;
        this.appLabel = appLabel;
        this.entryLabel = entryLabel;
    }

    boolean sameComponent(Target other) {
        return other != null
                && packageName.equals(other.packageName)
                && activityName.equals(other.activityName)
                && category.equals(other.category);
    }

    String categoryLabel() {
        if (HOME.equals(category)) {
            return "桌面";
        }
        if (LEANBACK.equals(category)) {
            return "电视应用";
        }
        return "应用";
    }

    String entryName() {
        if (entryLabel != null && !entryLabel.isEmpty()
                && !entryLabel.equals(appLabel)) {
            return entryLabel;
        }
        int separator = activityName.lastIndexOf('.');
        return separator < 0 ? activityName : activityName.substring(separator + 1);
    }
}
