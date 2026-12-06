package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SettingsActivity extends Activity {
    static final String EXTRA_RECOVERY = "recovery";

    private Target current;
    private List<Target> desktopTargets;
    private List<Target> otherTargets;
    private boolean showingOtherTargets;
    private boolean recovery;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        recovery = getIntent().getBooleanExtra(EXTRA_RECOVERY, false);
        current = TargetStore.load(this);
        desktopTargets = new ArrayList<>();
        otherTargets = new ArrayList<>();
        for (Target target : TargetResolver.available(this)) {
            if (Target.HOME.equals(target.category)) {
                desktopTargets.add(target);
            } else {
                otherTargets.add(target);
            }
        }
        render();
    }

    @Override
    public void onBackPressed() {
        if (showingOtherTargets) {
            showingOtherTargets = false;
            render();
            return;
        }
        super.onBackPressed();
    }

    private void render() {
        setContentView(buildContent());
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(16, 18, 20));
        root.setPadding(dp(48), dp(32), dp(48), dp(24));

        String titleText = showingOtherTargets
                ? "选择其他应用"
                : recovery ? "目标桌面不可用" : "选择桌面";
        TextView title = text(titleText, 30, Color.WHITE);
        root.addView(title, matchWrap());

        TextView selected = text(current == null
                ? "尚未选择目标"
                : "当前  " + current.appLabel + "  " + current.categoryLabel(),
                16, Color.rgb(180, 186, 194));
        LinearLayout.LayoutParams selectedParams = matchWrap();
        selectedParams.topMargin = dp(10);
        root.addView(selected, selectedParams);

        List<Target> pageTargets = showingOtherTargets ? otherTargets : desktopTargets;
        boolean hasMore = !showingOtherTargets && !otherTargets.isEmpty();
        if (pageTargets.isEmpty() && !hasMore) {
            TextView empty = text("未找到可启动应用", 20, Color.rgb(220, 224, 230));
            empty.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams emptyParams =
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            root.addView(empty, emptyParams);
        } else {
            ListView list = new ListView(this);
            list.setDivider(null);
            list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
            list.setSelector(new ColorDrawable(Color.rgb(31, 111, 70)));
            list.setCacheColorHint(Color.TRANSPARENT);
            TargetAdapter adapter = new TargetAdapter(pageTargets, hasMore);
            list.setAdapter(adapter);
            list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view,
                        int position, long id) {
                    if (adapter.isMore(position)) {
                        showingOtherTargets = true;
                        render();
                        return;
                    }
                    choose((Target) parent.getItemAtPosition(position));
                }
            });
            LinearLayout.LayoutParams listParams =
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            listParams.topMargin = dp(18);
            root.addView(list, listParams);
            if (adapter.selectedPosition >= 0) {
                list.setSelection(adapter.selectedPosition);
                list.setItemChecked(adapter.selectedPosition, true);
            }
            list.requestFocus();
        }

        String hintText = showingOtherTargets
                ? "按返回键回到桌面列表。"
                : hasMore
                        ? "选择后立即进入；更多应用可查看电视应用和普通应用。"
                        : "选择后立即进入；以后按 HOME 仍进入该桌面。";
        TextView hint = text(hintText, 14,
                Color.rgb(150, 157, 166));
        LinearLayout.LayoutParams hintParams = matchWrap();
        hintParams.topMargin = dp(16);
        root.addView(hint, hintParams);
        return root;
    }

    private void choose(Target target) {
        if (target == null || !TargetResolver.launch(this, target)) {
            Toast.makeText(this, "目标入口不可用", Toast.LENGTH_SHORT).show();
            return;
        }
        TargetStore.saveIfChanged(this, target);
        finish();
    }

    private final class TargetAdapter extends BaseAdapter {
        private final Map<String, Integer> packageCounts = new HashMap<>();
        private final List<Target> targets;
        private final boolean hasMore;
        private final int selectedPosition;

        TargetAdapter(List<Target> targets, boolean hasMore) {
            this.targets = targets;
            this.hasMore = hasMore;
            for (Target target : targets) {
                Integer count = packageCounts.get(target.packageName);
                packageCounts.put(target.packageName, count == null ? 1 : count + 1);
            }
            int position = -1;
            if (current != null) {
                for (int index = 0; index < targets.size(); index++) {
                    if (targets.get(index).sameComponent(current)) {
                        position = index;
                        break;
                    }
                }
            }
            selectedPosition = position;
        }

        @Override
        public int getCount() {
            return targets.size() + (hasMore ? 1 : 0);
        }

        @Override
        public Target getItem(int position) {
            return position < targets.size() ? targets.get(position) : null;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView row;
            if (convertView instanceof TextView) {
                row = (TextView) convertView;
            } else {
                row = new TextView(SettingsActivity.this);
                row.setMinHeight(dp(58));
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(dp(18), dp(8), dp(18), dp(8));
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
                row.setTextColor(Color.WHITE);
                row.setFocusable(false);
            }
            if (isMore(position)) {
                row.setTextColor(Color.rgb(150, 210, 174));
                row.setText("更多应用");
                return row;
            }
            row.setTextColor(Color.WHITE);
            Target target = getItem(position);
            Integer count = packageCounts.get(target.packageName);
            StringBuilder label = new StringBuilder();
            if (position == selectedPosition) {
                label.append("当前  ");
            }
            label.append(target.appLabel).append("  ").append(target.categoryLabel());
            if (count != null && count > 1) {
                label.append("  ").append(target.entryName());
            }
            row.setText(label.toString());
            return row;
        }

        private boolean isMore(int position) {
            return hasMore && position == targets.size();
        }
    }

    private TextView text(String value, int sizeSp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setFocusable(false);
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
