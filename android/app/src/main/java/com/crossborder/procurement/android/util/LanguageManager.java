package com.crossborder.procurement.android.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.crossborder.procurement.android.R;

import java.util.Locale;

/**
 * Application-level language selection (Follow system / Chinese / English / Turkish).
 *
 * <p>The selected mode is persisted in our own SharedPreferences and applied through
 * {@link AppCompatDelegate#setApplicationLocales(LocaleListCompat)}, so every
 * AppCompatActivity is recreated with the new configuration resources. The manifest
 * also enables AppCompat's autoStoreLocales as a second persistence layer on API < 33.
 */
public final class LanguageManager {

    public static final String MODE_SYSTEM = "system";
    public static final String MODE_ZH = "zh-CN";
    public static final String MODE_EN = "en";
    public static final String MODE_TR = "tr";

    private static final String PREFS = "app_language";
    private static final String KEY_MODE = "mode";
    private static final String[] MODES = {MODE_SYSTEM, MODE_ZH, MODE_EN, MODE_TR};

    private static SharedPreferences preferences;

    private LanguageManager() {
    }

    /** Reads the persisted mode and applies it before any Activity is created. */
    public static synchronized void init(Context context) {
        if (preferences == null) {
            preferences = context.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        }
        applyMode(getMode());
    }

    /** The four selectable modes, in the order shown in the picker. */
    public static String[] modes() {
        return MODES.clone();
    }

    public static boolean isMode(String mode) {
        for (String item : MODES) {
            if (item.equals(mode)) {
                return true;
            }
        }
        return false;
    }

    public static String getMode() {
        if (preferences == null) {
            return MODE_SYSTEM;
        }
        String mode = preferences.getString(KEY_MODE, MODE_SYSTEM);
        return isMode(mode) ? mode : MODE_SYSTEM;
    }

    /** Persists the choice synchronously and applies it immediately. */
    public static void setMode(Context context, String mode) {
        if (!isMode(mode)) {
            mode = MODE_SYSTEM;
        }
        if (preferences == null) {
            preferences = context.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        }
        // commit() so killing the process straight after the tap keeps the choice.
        preferences.edit().putString(KEY_MODE, mode).commit();
        applyMode(mode);
    }

    private static void applyMode(String mode) {
        LocaleListCompat target = MODE_SYSTEM.equals(mode)
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(mode);
        if (!target.equals(AppCompatDelegate.getApplicationLocales())) {
            AppCompatDelegate.setApplicationLocales(target);
        }
    }

    /**
     * Locale used for date and number formatting. Explicit app choices win; when
     * following the system, unsupported system languages fall back to English,
     * matching the base string resources.
     */
    public static Locale effectiveLocale() {
        String mode = getMode();
        if (MODE_ZH.equals(mode)) {
            return Locale.forLanguageTag(MODE_ZH);
        }
        if (MODE_EN.equals(mode)) {
            return Locale.forLanguageTag(MODE_EN);
        }
        if (MODE_TR.equals(mode)) {
            return Locale.forLanguageTag(MODE_TR);
        }
        Locale system = Resources.getSystem().getConfiguration().getLocales().get(0);
        if (system != null && "zh".equals(system.getLanguage())) {
            return Locale.forLanguageTag(MODE_ZH);
        }
        if (system != null && "tr".equals(system.getLanguage())) {
            return Locale.forLanguageTag(MODE_TR);
        }
        return Locale.forLanguageTag(MODE_EN);
    }

    /** Short code shown in the top-bar language button: zh / EN / TR. */
    public static String shortCode(Context context) {
        String language = effectiveLocale().getLanguage();
        if ("zh".equals(language)) {
            return context.getString(R.string.language_short_zh);
        }
        if ("tr".equals(language)) {
            return context.getString(R.string.language_short_tr);
        }
        return context.getString(R.string.language_short_en);
    }

    /** Localized label for one of the four modes. */
    public static String modeLabel(Context context, String mode) {
        if (MODE_ZH.equals(mode)) {
            return context.getString(R.string.language_zh);
        }
        if (MODE_EN.equals(mode)) {
            return context.getString(R.string.language_en);
        }
        if (MODE_TR.equals(mode)) {
            return context.getString(R.string.language_tr);
        }
        return context.getString(R.string.language_follow_system);
    }

    /** Value shown in the Profile row: current language name, or "Follow system (X)". */
    public static String currentLabel(Context context) {
        String mode = getMode();
        if (MODE_SYSTEM.equals(mode)) {
            return context.getString(R.string.language_follow_system_with, autonym(context));
        }
        return modeLabel(context, mode);
    }

    private static String autonym(Context context) {
        String language = effectiveLocale().getLanguage();
        int res = R.string.language_en;
        if ("zh".equals(language)) {
            res = R.string.language_zh;
        } else if ("tr".equals(language)) {
            res = R.string.language_tr;
        }
        return context.getString(res);
    }
}
