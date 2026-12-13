package dev.bennett.codexmeter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Material 3 Views for the phone; activities continue to own their original data and actions. */
final class MaterialPhonePage implements Ui.Header {
    static int resource(Context context, String type, String name) {
        return context.getResources().getIdentifier(name, type, context.getPackageName());
    }

    final LinearLayout root;
    final MaterialToolbar toolbar;
    final AppCompatActivity activity;
    private LinearLayout content;

    MaterialPhonePage(AppCompatActivity activity, String title, boolean back) {
        this.activity = activity;
        root = column(activity);
        root.setBackgroundColor(Ui.background(activity, Ui.isDark(activity)));
        toolbar = new MaterialToolbar(activity);
        toolbar.setMinimumHeight(Ui.dp(activity, 64));
        toolbar.setTitleTextColor(role(activity, MaterialPhonePage.resource(activity, "attr", "colorOnSurface"),
                Ui.mainText(Ui.isDark(activity))));
        int titleStyle = resource(activity, "style", "TextAppearance.Material3.TitleLarge"); if (titleStyle != 0) toolbar.setTitleTextAppearance(activity, titleStyle);
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        activity.setContentView(root);
        activity.setSupportActionBar(toolbar);
        toolbar.setBackgroundColor(Ui.background(activity, Ui.isDark(activity)));
        setTitle(title);
        setBack(back);
        Ui.configureSystemBars(activity, root, Ui.isDark(activity));
        root.requestApplyInsets();
    }

    private static LinearLayout column(Context context) {
        LinearLayout result = new LinearLayout(context);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    static int role(Context context, int attr, int fallback) {
        return MaterialColors.getColor(context, attr, fallback);
    }

    @Override public void setTitle(CharSequence title) { toolbar.setTitle(title); }
    @Override public CharSequence getTitle() { return toolbar.getTitle(); }
    @Override public void setBack(boolean back) {
        if (activity.getSupportActionBar() != null) {
            activity.getSupportActionBar().setDisplayHomeAsUpEnabled(back);
        }
        if (back) {
            toolbar.setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description);
            toolbar.setNavigationOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());
        }
    }

    LinearLayout scrolling(boolean refresh, int scrollId, int contentId) {
        NestedScrollView scroll = new NestedScrollView(activity);
        scroll.setId(scrollId);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        content = column(activity);
        content.setId(contentId);
        int gutter = Ui.pageHorizontalPadding(activity);
        content.setPaddingRelative(gutter, Ui.dp(activity, 8), gutter, Ui.dp(activity, 24));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        if (scrollId == R.id.dashboard_scroll) {
            SwipeRefreshLayout pull = new SwipeRefreshLayout(activity);
            pull.setId(R.id.dashboard_refresh);
            pull.setEnabled(refresh);
            pull.addView(scroll, new ViewGroup.LayoutParams(-1, -1));
            root.addView(pull, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        return content;
    }

    void settings() {
        FrameLayout host = new FrameLayout(activity);
        host.setId(R.id.settings_fragment);
        root.addView(host, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    void actions(Button left, Button right) {
        LinearLayout bar = Ui.horizontal(activity, Gravity.CENTER_VERTICAL | Gravity.END);
        bar.setPaddingRelative(Ui.dp(activity, 16), Ui.dp(activity, 8),
                Ui.dp(activity, 16), Ui.dp(activity, 8));
        bar.setBackgroundColor(Ui.cardColor(activity, Ui.isDark(activity)));
        bar.addView(left, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(-2, -2);
        rightParams.setMarginStart(Ui.dp(activity, 8));
        bar.addView(right, rightParams);
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    static Button button(Context context, String label, boolean primary) {
        MaterialButton button = new MaterialButton(context, null, primary
                ? MaterialPhonePage.resource(context, "attr", "materialButtonStyle")
                : MaterialPhonePage.resource(context, "attr", "materialButtonOutlinedStyle"));
        button.setText(label);
        button.setAllCaps(false);
        button.setMinimumHeight(Ui.dp(context, 48));
        button.setMinWidth(Ui.dp(context, 48));
        return button;
    }

    static LinearLayout meter(Context context, String label, String reset, String estimate,
            int remaining, boolean caution, boolean alternate) {
        boolean dark = Ui.isDark(context);
        LinearLayout card = Ui.card(context, dark);
        int base = role(context, alternate ? resource(context, "attr", "colorSurfaceContainerHigh")
                : MaterialPhonePage.resource(context, "attr", "colorSecondaryContainer"), Ui.cardColor(context, dark));
        int ink = role(context, alternate ? resource(context, "attr", "colorOnSurface")
                : MaterialPhonePage.resource(context, "attr", "colorOnSecondaryContainer"), Ui.mainText(dark));
        card.setBackgroundTintList(ColorStateList.valueOf(base));

        TextView heading = Ui.text(context, label, 14, ink);
        heading.setTypeface(Ui.mediumTypeface(context));
        card.addView(heading);
        TextView value = Ui.text(context, remaining + "%", 40, ink);
        value.setTypeface(Ui.mediumTypeface(context));
        value.setLetterSpacing(-0.035f);
        card.addView(value);
        LinearProgressIndicator progress = new LinearProgressIndicator(context);
        int indicator = alternate ? role(context, resource(context, "attr", "colorTertiary"), ink) : ink;
        if (androidx.core.graphics.ColorUtils.calculateContrast(indicator, base) < 3) indicator = ink;
        progress.setIndicatorColor(indicator);
        progress.setTrackColor(androidx.core.graphics.ColorUtils.blendARGB(base, indicator, 0.21f));
        progress.setTrackThickness(Ui.dp(context, 8));
        progress.setTrackCornerRadius(Ui.dp(context, 4));
        progress.setMax(100);
        progress.setProgressCompat(remaining, false);
        progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(-1, -2);
        bar.topMargin = Ui.dp(context, 12);
        bar.bottomMargin = Ui.dp(context, 12);
        card.addView(progress, bar);
        card.addView(Ui.text(context, reset, 13, ink));
        if (estimate != null && !estimate.isEmpty()) {
            Ui.addSpacer(card, 4);
            TextView detail = Ui.text(context, estimate, 13, ink);
            if (caution) detail.setTypeface(Ui.mediumTypeface(context));
            card.addView(detail);
        }
        return card;
    }

    static final class Providers {
        private final HorizontalScrollView scroll;
        private final ChipGroup chips;
        private final Consumer<UsageProvider> select;
        private List<UsageProvider> options = new ArrayList<>();

        Providers(MaterialPhonePage page, Consumer<UsageProvider> select) {
            this.select = select;
            scroll = new HorizontalScrollView(page.activity);
            scroll.setHorizontalScrollBarEnabled(false);
            chips = new ChipGroup(page.activity);
            chips.setSingleLine(true);
            chips.setSingleSelection(true);
            chips.setSelectionRequired(true);
            chips.setChipSpacingHorizontal(Ui.dp(page.activity, 8));
            chips.setPaddingRelative(Ui.dp(page.activity, 16), 0, Ui.dp(page.activity, 16), 0);
            scroll.addView(chips, new FrameLayout.LayoutParams(-2, -2));
            page.root.addView(scroll, 1, new LinearLayout.LayoutParams(-1, -2));
        }

        void update(List<UsageProvider> enabled, UsageProvider selected) {
            if (!options.equals(enabled)) {
                options = new ArrayList<>(enabled);
                chips.removeAllViews();
                for (UsageProvider p : options) {
                    Chip chip = new Chip(chips.getContext());
                    chip.setId(View.generateViewId());
                    chip.setText(p.displayName);
                    chip.setCheckable(true);
                    chip.setEnsureMinTouchTargetSize(true);
                    chip.setOnClickListener(v -> select.accept(p));
                    chips.addView(chip);
                }
            }
            int index = options.indexOf(selected);
            if (index >= 0) {
                View chip = chips.getChildAt(index);
                chips.check(chip.getId());
                chip.post(() -> {
                    if (chip.getLeft() < scroll.getScrollX() || chip.getRight() > scroll.getScrollX() + scroll.getWidth()) {
                        scroll.smoothScrollTo(Math.max(0, chip.getLeft() - Ui.dp(chip.getContext(), 16)), 0);
                    }
                });
            }
            scroll.setVisibility(options.size() > 1 ? View.VISIBLE : View.GONE);
        }
    }
}

