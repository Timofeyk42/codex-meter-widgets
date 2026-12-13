package dev.bennett.codexmeter;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.LayoutInflater;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.SpinnerAdapter;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.appcompat.widget.AppCompatSpinner;
import androidx.appcompat.widget.SeslProgressBar;
import dev.oneuiproject.oneui.layout.ToolbarLayout;
import dev.oneuiproject.oneui.ktx.ActivityKt;
import dev.oneuiproject.oneui.popover.PopOverOptions;
import dev.oneuiproject.oneui.widget.CardItemView;
import dev.oneuiproject.oneui.widget.RoundedLinearLayout;
import dev.oneuiproject.oneui.widget.Separator;

/* JADX INFO: loaded from: classes.dex */
public final class Ui {
    /** The page header: large title, back button. Classic and One UI 9 pages implement it. */
    public interface Header {
        void setTitle(CharSequence title);

        CharSequence getTitle();

        void setBack(boolean back);
    }

    /** Classic header: oneui-design's One UI 8 ToolbarLayout. */
    private static final class ClassicHeader implements Header {
        private final ToolbarLayout toolbar;

        ClassicHeader(ToolbarLayout toolbar) {
            this.toolbar = toolbar;
        }

        @Override
        public void setTitle(CharSequence title) {
            toolbar.setTitle(title);
        }

        @Override
        public CharSequence getTitle() {
            return toolbar.getExpandedTitle();
        }

        @Override
        public void setBack(boolean back) {
            toolbar.setShowNavigationButtonAsBack(back);
        }
    }

    public static final class Page {
        public final Header header;
        public final LinearLayout content;
        /** Set only on One UI 9 pages. */
        public final OneUi9Page oneUi9;

        private Page(Header header, LinearLayout content, OneUi9Page oneUi9) {
            this.header = header;
            this.content = content;
            this.oneUi9 = oneUi9;
        }
    }

    public static final class ConfigPage {
        public final Header header;
        public final LinearLayout content;
        public final FrameLayout preview;
        private Runnable cancel = () -> { };
        private Runnable save = () -> { };

        private ConfigPage(Header header, LinearLayout content, FrameLayout preview) {
            this.header = header;
            this.content = content;
            this.preview = preview;
        }

        public void onCancel(Runnable action) {
            this.cancel = action;
        }

        public void onSave(Runnable action) {
            this.save = action;
        }
    }

    private Ui() {
    }

    public static void applySelectedTheme(Activity activity) {
        String appTheme = AppPreferences.getAppTheme(activity);
        if (activity instanceof AppCompatActivity) {
            int mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            if (WidgetOptions.THEME_DARK.equals(appTheme)) {
                mode = AppCompatDelegate.MODE_NIGHT_YES;
            } else if (WidgetOptions.THEME_LIGHT.equals(appTheme)) {
                mode = AppCompatDelegate.MODE_NIGHT_NO;
            }
            ((AppCompatActivity) activity).getDelegate().setLocalNightMode(mode);
        }
        if (AppPreferences.isMaterial3Design(activity)) {
            activity.setTheme(R.style.AppTheme_Material3Phone);
            if (AppPreferences.isMaterialYouEnabled(activity)) {
                com.google.android.material.color.DynamicColors.applyToActivityIfAvailable(activity);
            }
            return;
        }
        activity.setTheme(AppPreferences.isMaterialYouEnabled(activity)
                ? R.style.AppTheme_MaterialYou
                : R.style.AppTheme);
    }

    public static Page installPage(AppCompatActivity activity, String title, boolean back) {
        return installPage(activity, title, back, R.layout.activity_oneui_dashboard);
    }

    /**
     * Same page shell with a different classic layout, e.g. the dashboard with provider tabs.
     * The One UI 9 design always uses its own shell ({@link OneUi9Page}); the dashboard adds its
     * floating tab bar itself.
     */
    public static Page installPage(AppCompatActivity activity, String title, boolean back,
            int layout) {
        if (AppPreferences.isMaterial3Design(activity)) {
            MaterialPhonePage page = new MaterialPhonePage(activity, title, back);
            LinearLayout content = page.scrolling(layout == R.layout.activity_main_dashboard,
                    R.id.dashboard_scroll, R.id.dashboard_content);
            return new Page(page, content, null);
        }
        if (OneUi9Page.isOn(activity)) {
            OneUi9Page page = OneUi9Page.install(activity, R.layout.oneui9_body_scroll, title,
                    back, true);
            return new Page(page, page.body.findViewById(R.id.dashboard_content), page);
        }
        ViewGroup parent = activity.findViewById(android.R.id.content);
        View root = LayoutInflater.from(activity).inflate(layout, parent, false);
        ToolbarLayout toolbar = root.findViewById(R.id.toolbar_layout);
        LinearLayout content = root.findViewById(R.id.dashboard_content);
        configureReachToolbar(toolbar, title, back);
        activity.setContentView(root);
        return new Page(new ClassicHeader(toolbar), content, null);
    }

    /** Settings pages: a page shell around the preference fragment container. */
    public static Header installSettingsPage(AppCompatActivity activity, String title) {
        if (AppPreferences.isMaterial3Design(activity)) {
            MaterialPhonePage page = new MaterialPhonePage(activity, title, true);
            page.settings();
            return page;
        }
        if (OneUi9Page.isOn(activity)) {
            return OneUi9Page.install(activity, R.layout.oneui9_body_settings, title, true, true);
        }
        activity.setContentView(R.layout.activity_settings);
        ToolbarLayout toolbar = activity.findViewById(R.id.settings_toolbar_layout);
        configureReachToolbar(toolbar, title, true);
        return new ClassicHeader(toolbar);
    }

    public static void configureReachToolbar(ToolbarLayout toolbar, String title, boolean back) {
        toolbar.setTitle(title);
        toolbar.setShowNavigationButtonAsBack(back);
        // Force SESL to recalculate its responsive app-bar height after XML inflation.
        toolbar.setExpandable(false);
        toolbar.setExpandable(true);
        toolbar.setExpanded(true, false);
    }

    public static void startSecondaryActivity(Activity activity, Class<? extends Activity> activityClass) {
        startSecondaryActivity(activity, new Intent(activity, activityClass));
    }

    /** Opens a secondary page, as a pop-over on large One UI devices. */
    public static void startSecondaryActivity(Activity activity, Intent intent) {
        boolean largeOneUiDevice = Build.MANUFACTURER != null
                && "samsung".equalsIgnoreCase(Build.MANUFACTURER)
                && activity.getResources().getConfiguration().smallestScreenWidthDp >= 600;
        if (largeOneUiDevice) {
            ActivityKt.startPopOverActivity(
                    activity,
                    intent,
                    PopOverOptions.Companion.centerRightAnchored(activity));
        } else {
            activity.startActivity(intent);
        }
    }

    public static String versionName(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return "";
        }
    }

    public static ConfigPage installConfigPage(AppCompatActivity activity, String title) {
        if (AppPreferences.isMaterial3Design(activity)) {
            MaterialPhonePage shell = new MaterialPhonePage(activity, title, true);
            LinearLayout content = shell.scrolling(false, R.id.widget_settings_scroll,
                    R.id.widget_settings_content);
            FrameLayout preview = new FrameLayout(activity);
            preview.setId(R.id.widget_preview_container);
            content.addView(preview, new LinearLayout.LayoutParams(-1, dp(activity, 236)));
            ConfigPage page = new ConfigPage(shell, content, preview);
            Button cancel = MaterialPhonePage.button(activity, activity.getString(R.string.widget_config_cancel), false);
            Button save = MaterialPhonePage.button(activity, activity.getString(R.string.widget_config_save), true);
            cancel.setOnClickListener(v -> page.cancel.run());
            save.setOnClickListener(v -> page.save.run());
            shell.actions(cancel, save);
            return page;
        }
        if (OneUi9Page.isOn(activity)) {
            return installOneUi9ConfigPage(activity, title);
        }
        ViewGroup parent = activity.findViewById(android.R.id.content);
        View root = LayoutInflater.from(activity).inflate(R.layout.activity_widget_settings, parent, false);
        ToolbarLayout toolbar = root.findViewById(R.id.widget_settings_root);
        LinearLayout content = root.findViewById(R.id.widget_settings_content);
        FrameLayout preview = root.findViewById(R.id.widget_preview_container);
        toolbar.setTitle(title);
        toolbar.setShowNavigationButtonAsBack(true);
        activity.setContentView(root);
        configureSystemBars(activity, root, isDark(activity));
        ConfigPage page = new ConfigPage(new ClassicHeader(toolbar), content, preview);
        root.findViewById(R.id.config_cancel).setOnClickListener(view -> page.cancel.run());
        root.findViewById(R.id.config_save).setOnClickListener(view -> page.save.run());
        return page;
    }

    /**
     * One UI 9 widget settings: a fixed header and SESL9's floating Cancel / Save bar
     * ({@code FloatingBottomLayout} + {@code DividerButtonLayout}) over the scrolling settings.
     */
    private static ConfigPage installOneUi9ConfigPage(AppCompatActivity activity, String title) {
        OneUi9Page shell = OneUi9Page.install(activity, R.layout.oneui9_body_widget_config,
                title, true, false);
        ConfigPage page = new ConfigPage(shell,
                shell.body.findViewById(R.id.widget_settings_content),
                shell.body.findViewById(R.id.widget_preview_container));
        com.google.android.material.oneui.floatingactioncontainer.FloatingBottomLayout actions =
                (com.google.android.material.oneui.floatingactioncontainer.FloatingBottomLayout)
                        LayoutInflater.from(activity).inflate(R.layout.oneui9_config_actions,
                                shell.root, false);
        shell.root.addView(actions);
        com.google.android.material.oneui.dividerbuttonlayout.DividerButtonLayout buttons =
                actions.findViewById(R.id.oneui9_config_buttons);
        buttons.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.oneui9_config_cancel) {
                page.cancel.run();
                return true;
            }
            if (item.getItemId() == R.id.oneui9_config_save) {
                page.save.run();
                return true;
            }
            return false;
        });
        androidx.core.widget.NestedScrollView scroll =
                shell.body.findViewById(R.id.widget_settings_scroll);
        actions.enableScrollTransition(false, true);
        actions.setNestedScrollView(scroll);
        // The bar floats above the navigation bar, and the last settings row stays clear of it.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(actions, (view, insets) -> {
            int bottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                    .bottom;
            ViewGroup.MarginLayoutParams params =
                    (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            if (params.bottomMargin != bottom) {
                params.bottomMargin = bottom;
                view.setLayoutParams(params);
            }
            return insets;
        });
        actions.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                shell.setBottomReserve(Math.max(0, b - t) + dp(activity, 8.0f)));
        return page;
    }

    public static boolean isDark(Context context) {
        String appTheme = AppPreferences.getAppTheme(context);
        if (WidgetOptions.THEME_DARK.equals(appTheme)) {
            return true;
        }
        return !WidgetOptions.THEME_LIGHT.equals(appTheme) && (context.getResources().getConfiguration().uiMode & 48) == 32;
    }

    public static boolean isOneUi(Context context) {
        return !AppPreferences.isMaterial3Design(context);
    }

    public static int pageHorizontalPadding(Context context) {
        return dp(context, isOneUi(context) ? 24.0f : 20.0f);
    }

    public static int pageTopPadding(Context context) {
        return dp(context, 8.0f);
    }

    // Semantic surface roles; dynamic color is used only when the user opted into it.
    public static int background(Context context, boolean dark) {
        int fallback = background(dark);
        if (!isOneUi(context)) return MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorSurface"), fallback);
        return AppPreferences.isMaterialYouEnabled(context)
                ? systemColor(context, dark ? "system_neutral1_900" : "system_neutral1_10", fallback)
                : fallback;
    }

    public static int background(boolean dark) {
        return dark ? Color.rgb(18, 19, 25) : Color.rgb(250, 249, 255);
    }

    public static int cardColor(Context context, boolean dark) {
        int fallback = card(dark);
        if (!isOneUi(context)) return MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorSurfaceContainer"), fallback);
        return AppPreferences.isMaterialYouEnabled(context)
                ? systemColor(context, dark ? "system_neutral1_800" : "system_neutral1_50", fallback)
                : fallback;
    }

    public static int card(boolean dark) {
        return dark ? Color.rgb(31, 31, 39) : Color.rgb(240, 240, 250);
    }

    public static int controlSurface(Context context, boolean dark) {
        int fallback = dark ? Color.rgb(50, 50, 60) : Color.rgb(226, 226, 238);
        if (!isOneUi(context)) return MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorSurfaceContainerHigh"), fallback);
        return AppPreferences.isMaterialYouEnabled(context)
                ? systemColor(context, dark ? "system_neutral1_700" : "system_neutral1_100", fallback)
                : fallback;
    }

    public static int mainText(boolean dark) {
        return dark ? Color.rgb(228, 225, 233) : Color.rgb(27, 27, 34);
    }

    public static int secondaryText(boolean dark) {
        return dark ? Color.rgb(197, 197, 208) : Color.rgb(70, 70, 80);
    }

    public static int divider(boolean dark) {
        return dark ? Color.rgb(72, 70, 79) : Color.rgb(197, 197, 208);
    }

    public static int oneUiAccent(boolean dark) {
        return dark ? Color.rgb(183, 196, 255) : Color.rgb(72, 87, 144);
    }

    public static int accent(Context context, boolean dark) {
        int fallback = oneUiAccent(dark);
        if (!isOneUi(context)) return MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorPrimary"), fallback);
        return AppPreferences.isMaterialYouEnabled(context)
                ? systemColor(context, dark ? "system_accent1_200" : "system_accent1_600", fallback)
                : fallback;
    }

    public static int desaturatedAccent(Context context, boolean dark) {
        float[] hsv = new float[3];
        Color.colorToHSV(accent(context, dark), hsv);
        hsv[1] *= 0.72f;
        return Color.HSVToColor(hsv);
    }

    public static int warning(boolean dark) {
        return dark ? Color.rgb(255, 183, 132) : Color.rgb(145, 72, 0);
    }

    public static int warningTrack(Context context, boolean dark) {
        int warning = warning(dark);
        int card = cardColor(context, dark);
        float amount = dark ? 0.24f : 0.18f;
        return Color.rgb(
                Math.round(Color.red(card) + (Color.red(warning) - Color.red(card)) * amount),
                Math.round(Color.green(card) + (Color.green(warning) - Color.green(card)) * amount),
                Math.round(Color.blue(card) + (Color.blue(warning) - Color.blue(card)) * amount));
    }

    public static int accent(boolean dark) {
        return oneUiAccent(dark);
    }

    public static int onAccent(Context context, boolean dark) {
        if (!isOneUi(context)) return MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorOnPrimary"), dark ? Color.BLACK : Color.WHITE);
        // Pick the higher-contrast foreground for both system and fallback accents.
        return Color.luminance(accent(context, dark)) > 0.179 ? Color.BLACK : Color.WHITE;
    }

    public static int danger(boolean z) {
        return z ? Color.rgb(255, 177, 173) : Color.rgb(190, 35, 43);
    }

    public static int dp(Context context, float f) {
        return Math.round(context.getResources().getDisplayMetrics().density * f);
    }

    public static Typeface regularTypeface(Context context) {
        return Typeface.create("sans-serif", Typeface.NORMAL);
    }

    public static Typeface mediumTypeface(Context context) {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    public static TextView text(Context context, String str, float f, int i) {
        TextView textView = new TextView(context);
        textView.setText(str);
        textView.setTextSize(f);
        if (!isOneUi(context)) {
            boolean dark = isDark(context);
            if (i == mainText(dark)) i = MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorOnSurface"), i);
            else if (i == secondaryText(dark)) i = MaterialPhonePage.role(context, MaterialPhonePage.resource(context, "attr", "colorOnSurfaceVariant"), i);
        }
        textView.setTextColor(i);
        textView.setTypeface(regularTypeface(context));
        textView.setLineSpacing(0.0f, 1.16f);
        textView.setIncludeFontPadding(false);
        return textView;
    }

    public static TextView title(Context context, String str, boolean z) {
        TextView textViewText = text(context, str, 36.0f, mainText(z));
        textViewText.setTypeface(mediumTypeface(context));
        textViewText.setLetterSpacing(-0.02f);
        return textViewText;
    }

    public static TextView sectionTitle(Context context, String str, boolean z) {
        boolean zIsOneUi = isOneUi(context);
        TextView textViewText = text(context, str, 15.0f, mainText(z));
        textViewText.setTypeface(mediumTypeface(context));
        if (zIsOneUi) {
            textViewText.setLetterSpacing(0.01f);
        }
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(zIsOneUi ? dp(context, 4.0f) : 0, dp(context, zIsOneUi ? 30.0f : 28.0f), 0, dp(context, zIsOneUi ? 10.0f : 11.0f));
        textViewText.setLayoutParams(layoutParams);
        return textViewText;
    }

    public static LinearLayout card(Context context, boolean z) {
        RoundedLinearLayout linearLayout = new RoundedLinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        boolean zIsOneUi = isOneUi(context);
        int i = zIsOneUi ? 22 : 20;
        int i2 = zIsOneUi ? 20 : 19;
        linearLayout.setPadding(dp(context, i), dp(context, i2), dp(context, i), dp(context, i2));
        linearLayout.setBackground(shape(cardColor(context, z), dp(context, zIsOneUi ? 20.0f : 24.0f)));
        linearLayout.setElevation(0.0f);
        linearLayout.setClipToOutline(true);
        linearLayout.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return linearLayout;
    }

    public static RoundedLinearLayout seslCard(Context context, boolean dark) {
        RoundedLinearLayout card = new RoundedLinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(context, 18.0f), dp(context, 14.0f), dp(context, 18.0f), dp(context, 14.0f));
        card.setBackground(shape(cardColor(context, dark), dp(context, 20.0f)));
        card.setClipToOutline(true);
        card.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    public static RoundedLinearLayout cardGroup(Context context, boolean dark) {
        RoundedLinearLayout group = new RoundedLinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(shape(cardColor(context, dark), dp(context, 20.0f)));
        group.setClipToOutline(true);
        group.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return group;
    }

    public static RoundedLinearLayout seslRowCard(Context context, boolean dark) {
        RoundedLinearLayout card = new RoundedLinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(shape(cardColor(context, dark), dp(context, 20.0f)));
        card.setClipToOutline(true);
        card.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    public static Separator separator(Context context, String title) {
        Separator separator = new Separator(context);
        separator.setText(title);
        return separator;
    }

    public static Button button(Context context, String str, boolean z, boolean z2) {
        if (!isOneUi(context)) return MaterialPhonePage.button(context, str, z);
        int iArgb;
        boolean zIsOneUi = isOneUi(context);
        Button button = new AppCompatButton(context);
        button.setText(str);
        button.setAllCaps(false);
        button.setTextSize(16.0f);
        button.setTypeface(mediumTypeface(context));
        button.setGravity(17);
        button.setIncludeFontPadding(false);
        button.setMinHeight(dp(context, 52.0f));
        button.setMinWidth(0);
        button.setPadding(dp(context, zIsOneUi ? 18.0f : 20.0f), dp(context, 7.0f), dp(context, zIsOneUi ? 18.0f : 20.0f), dp(context, 7.0f));
        int iDp = dp(context, 999.0f);
        int iAccent = z ? accent(context, z2) : controlSurface(context, z2);
        int iOnAccent = z ? onAccent(context, z2) : mainText(z2);
        GradientDrawable gradientDrawableShape = shape(iAccent, iDp);
        if (z) {
            iArgb = Color.argb(42, 255, 255, 255);
        } else {
            iArgb = Color.argb(z2 ? 44 : 28, Color.red(mainText(z2)), Color.green(mainText(z2)), Color.blue(mainText(z2)));
        }
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(iArgb), gradientDrawableShape, null));
        button.setTextColor(iOnAccent);
        int icon = buttonIcon(str);
        if (icon != 0) {
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
            button.setCompoundDrawablePadding(dp(context, 8.0f));
            button.setCompoundDrawableTintList(ColorStateList.valueOf(iOnAccent));
        }
        button.setElevation(0.0f);
        button.setStateListAnimator(null);
        return button;
    }

    public static Button nativePrimaryButton(Context context, String text) {
        if (!isOneUi(context)) return MaterialPhonePage.button(context, text, true);
        Button button = (Button) LayoutInflater.from(context).inflate(R.layout.view_oneui_primary_button, null, false);
        button.setText(text);
        boolean dark = isDark(context);
        int accent = accent(context, dark);
        int onAccent = onAccent(context, dark);
        int disabledAccent = Color.argb(105, Color.red(accent), Color.green(accent), Color.blue(accent));
        int disabledText = Color.argb(150, Color.red(onAccent), Color.green(onAccent), Color.blue(onAccent));
        button.setBackgroundTintList(new ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[0]},
                new int[]{disabledAccent, accent}));
        button.setTextColor(new ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[0]},
                new int[]{disabledText, onAccent}));
        return button;
    }

    public static Button topAction(Context context, String str, boolean z) {
        boolean zIsOneUi = isOneUi(context);
        Button button = new AppCompatButton(context);
        button.setText(str);
        button.setAllCaps(false);
        button.setTextSize(16.0f);
        button.setTextColor(mainText(z));
        button.setTypeface(mediumTypeface(context));
        button.setGravity(17);
        button.setIncludeFontPadding(false);
        button.setMinHeight(dp(context, 48.0f));
        button.setMinimumHeight(dp(context, 48.0f));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(context, zIsOneUi ? 18.0f : 16.0f), 0, dp(context, zIsOneUi ? 18.0f : 16.0f), 0);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(Color.argb(z ? 42 : 28, Color.red(mainText(z)), Color.green(mainText(z)), Color.blue(mainText(z)))), shape(zIsOneUi ? controlSurface(context, z) : cardColor(context, z), dp(context, 999.0f)), null));
        button.setElevation(0.0f);
        button.setStateListAnimator(null);
        return button;
    }

    public static GradientDrawable pillBackground(Context context, boolean dark) {
        return shape(Color.argb(dark ? 36 : 16, 0, 0, 0), dp(context, 8.0f));
    }

    public static void makeAvatar(ImageView imageView) {
        GradientDrawable outline = new GradientDrawable();
        outline.setShape(GradientDrawable.OVAL);
        outline.setColor(Color.TRANSPARENT);
        imageView.setBackground(outline);
        imageView.setClipToOutline(true);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
    }

    public static Button backAction(Context context, boolean z) {
        Button button = topAction(context, "", z);
        button.setContentDescription("Back");
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_oui_back, 0, 0, 0);
        button.setCompoundDrawableTintList(ColorStateList.valueOf(mainText(z)));
        button.setPadding(dp(context, 12.0f), 0, dp(context, 12.0f), 0);
        return button;
    }

    private static int buttonIcon(String label) {
        String value = label == null ? "" : label.toLowerCase();
        if (value.contains("refresh")) return R.drawable.ic_oui_refresh;
        if (value.contains("sign in")) return R.drawable.ic_oui_samsung_account;
        if (value.contains("sign out")) return R.drawable.ic_oui_app_closed;
        if (value.contains("add widget")) return R.drawable.ic_oui_add_home;
        if (value.contains("customize") || value.contains("settings")) return R.drawable.ic_oui_settings;
        if (value.contains("save")) return R.drawable.ic_oui_save;
        if (value.contains("cancel") || value.contains("discard")) return R.drawable.ic_oui_close;
        if (value.contains("reset")) return R.drawable.ic_oui_battery;
        if (value.contains("alarm")) return R.drawable.ic_oui_alarm;
        return 0;
    }

    public static ProgressBar progress(Context context, boolean z) {
        if (!isOneUi(context)) {
            com.google.android.material.progressindicator.LinearProgressIndicator meter =
                    new com.google.android.material.progressindicator.LinearProgressIndicator(context);
            meter.setMax(100);
            meter.setTrackThickness(dp(context, 8));
            meter.setTrackCornerRadius(dp(context, 4));
            meter.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
            return meter;
        }
        ProgressBar progressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgressTintList(ColorStateList.valueOf(accent(context, z)));
        progressBar.setProgressBackgroundTintList(ColorStateList.valueOf(controlSurface(context, z)));
        progressBar.setIndeterminate(false);
        progressBar.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(context, isOneUi(context) ? 7.0f : 8.0f)));
        return progressBar;
    }

    /** One UI circular indeterminate spinner, centered below the rounded content corners. */
    public static SeslProgressBar indeterminateLoading(Context context) {
        return indeterminateLoading(context, "Loading");
    }

    /**
     * One UI circular indeterminate spinner with an accessibility label.
     * Keeps the page free of clipped loading text while still announcing status to TalkBack.
     */
    public static SeslProgressBar indeterminateLoading(Context context, String description) {
        SeslProgressBar loading = new SeslProgressBar(context);
        loading.setIndeterminate(true);
        if (description != null && !description.isEmpty()) {
            loading.setContentDescription(description);
            loading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        // Keep clear of ToolbarLayout's rounded top corners so the spinner is not clipped.
        params.topMargin = dp(context, 48.0f);
        loading.setLayoutParams(params);
        return loading;
    }

    public static Spinner spinner(final Context context, String[] strArr, final boolean z) {
        final boolean zIsOneUi = isOneUi(context);
        Spinner spinner = new AppCompatSpinner(context, 1);
        spinner.setAdapter((SpinnerAdapter) new ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, strArr) { // from class: dev.bennett.codexmeter.Ui.1
            @Override // android.widget.ArrayAdapter, android.widget.Adapter
            public View getView(int i, View view, ViewGroup viewGroup) {
                return style((TextView) super.getView(i, view, viewGroup), false);
            }

            @Override // android.widget.ArrayAdapter, android.widget.BaseAdapter, android.widget.SpinnerAdapter
            public View getDropDownView(int i, View view, ViewGroup viewGroup) {
                return style((TextView) super.getDropDownView(i, view, viewGroup), true);
            }

            private TextView style(TextView textView, boolean z2) {
                textView.setTextColor((z2 || !zIsOneUi) ? Ui.mainText(z) : Ui.accent(context, z));
                textView.setTextSize(zIsOneUi ? 14.0f : 15.0f);
                textView.setTypeface(zIsOneUi ? Ui.mediumTypeface(context) : Ui.regularTypeface(context));
                textView.setIncludeFontPadding(false);
                textView.setGravity(((!zIsOneUi || z2) ? 8388611 : 8388613) | 16);
                textView.setPadding(Ui.dp(context, z2 ? 16.0f : 10.0f), Ui.dp(context, 12.0f), Ui.dp(context, z2 ? 16.0f : 10.0f), Ui.dp(context, 12.0f));
                if (z2) {
                    textView.setBackgroundColor(Ui.cardColor(context, z));
                } else {
                    textView.setBackgroundColor(0);
                }
                return textView;
            }
        });
        if (zIsOneUi) {
            spinner.setBackground(new ColorDrawable(0));
            spinner.setPopupBackgroundDrawable(shape(cardColor(context, z), dp(context, 18.0f)));
            spinner.setPadding(0, 0, 0, 0);
        } else {
            spinner.setBackground(shape(controlSurface(context, z), dp(context, 20.0f)));
            spinner.setPopupBackgroundDrawable(shape(cardColor(context, z), dp(context, 18.0f)));
            spinner.setPadding(dp(context, 2.0f), 0, dp(context, 2.0f), 0);
        }
        spinner.setElevation(0.0f);
        return spinner;
    }

    public static void addLabeledSpinner(LinearLayout linearLayout, String str, Spinner spinner, boolean z) {
        Context context = linearLayout.getContext();
        if (isOneUi(context)) {
            LinearLayout linearLayoutHorizontal = horizontal(context, 16);
            linearLayoutHorizontal.setMinimumHeight(dp(context, 58.0f));
            TextView textViewText = text(context, str, 15.0f, mainText(z));
            textViewText.setTypeface(regularTypeface(context));
            linearLayoutHorizontal.addView(textViewText, new LinearLayout.LayoutParams(0, -2, 1.0f));
            linearLayoutHorizontal.addView(spinner, new LinearLayout.LayoutParams(dp(context, 168.0f), dp(context, 54.0f)));
            linearLayout.addView(linearLayoutHorizontal, new LinearLayout.LayoutParams(-1, -2));
            View view = new View(context);
            view.setBackgroundColor(divider(z));
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, 1);
            layoutParams.setMargins(0, 0, 0, 0);
            linearLayout.addView(view, layoutParams);
            return;
        }
        TextView textViewText2 = text(context, str, 13.0f, secondaryText(z));
        textViewText2.setTypeface(mediumTypeface(context));
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.setMargins(0, dp(context, 17.0f), 0, dp(context, 8.0f));
        linearLayout.addView(textViewText2, layoutParams2);
        linearLayout.addView(spinner, new LinearLayout.LayoutParams(-1, dp(context, 54.0f)));
    }

    public static CheckBox checkbox(Context context, String str, boolean z, boolean z2) {
        CheckBox checkBox = new AppCompatCheckBox(context);
        checkBox.setText(str);
        checkBox.setChecked(z);
        checkBox.setTextSize(isOneUi(context) ? 15.0f : 14.0f);
        checkBox.setTextColor(mainText(z2));
        checkBox.setTypeface(regularTypeface(context));
        checkBox.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[0]}, new int[]{accent(context, z2), secondaryText(z2)}));
        checkBox.setMinHeight(dp(context, isOneUi(context) ? 52.0f : 48.0f));
        checkBox.setPadding(0, dp(context, 4.0f), 0, dp(context, 4.0f));
        return checkBox;
    }

    public static void configureSystemBars(Activity activity, View view, boolean z) {
        Window window = activity.getWindow();
        int iBackground = background(activity, z);
        // Keep the bars tied to the selected app theme. Transparent bars can briefly expose the
        // previous activity window colour during a light/dark recreation on recent One UI builds.
        window.setStatusBarColor(iBackground);
        window.setNavigationBarColor(iBackground);
        window.setBackgroundDrawable(new ColorDrawable(iBackground));
        window.getDecorView().setBackgroundColor(iBackground);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setNavigationBarContrastEnforced(false);
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController insetsController = window.getInsetsController();
            if (insetsController != null) {
                int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                insetsController.setSystemBarsAppearance(z ? 0 : lightBars, lightBars);
            }
            final int paddingLeft = view.getPaddingLeft();
            final int paddingTop = view.getPaddingTop();
            final int paddingRight = view.getPaddingRight();
            final int paddingBottom = view.getPaddingBottom();
            view.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { // from class: dev.bennett.codexmeter.Ui.2
                @Override // android.view.View.OnApplyWindowInsetsListener
                public WindowInsets onApplyWindowInsets(View view2, WindowInsets windowInsets) {
                    Insets insets = windowInsets.getInsets(WindowInsets.Type.systemBars());
                    view2.setPadding(paddingLeft + insets.left, paddingTop + insets.top, paddingRight + insets.right, insets.bottom + paddingBottom);
                    return windowInsets;
                }
            });
            return;
        }
        int i = 256;
        if (!z) {
            i = 8464;
        }
        window.getDecorView().setSystemUiVisibility(i);
    }

    public static LinearLayout horizontal(Context context, int i) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.HORIZONTAL);
        linearLayout.setGravity(i);
        return linearLayout;
    }

    public static void addSpacer(LinearLayout linearLayout, int i) {
        linearLayout.addView(new View(linearLayout.getContext()), new LinearLayout.LayoutParams(1, dp(linearLayout.getContext(), i)));
    }

    public static CardItemView actionRow(Context context, String title, String summary, int icon, View.OnClickListener listener) {
        CardItemView row = new CardItemView(context);
        row.setTitle(title);
        row.setSummary(summary);
        if (icon != 0) {
            row.setIcon(context.getDrawable(icon));
        }
        row.setShowTopDivider(false);
        row.setShowBottomDivider(false);
        if (listener != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(listener);
        }
        return row;
    }

    private static GradientDrawable shape(int i, int i2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(i2);
        return gradientDrawable;
    }

    private static int systemColor(Context context, String str, int i) {
        int identifier;
        if (Build.VERSION.SDK_INT >= 31 && (identifier = context.getResources().getIdentifier(str, "color", "android")) != 0) {
            try {
                return context.getColor(identifier);
            } catch (RuntimeException e) {
                return i;
            }
        }
        return i;
    }
}
