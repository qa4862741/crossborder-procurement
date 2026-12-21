package com.crossborder.procurement.android.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.util.LanguageManager;

/**
 * Compact top-bar language switch: globe icon + current language code (zh/EN/TR).
 *
 * <p>Looks and behaves the same everywhere it is placed (XML only, no Activity wiring):
 * tapping opens the shared language dialog, and the code/description refresh whenever
 * the Activity is recreated after a locale change.
 */
public class LanguageButton extends LinearLayout {

    private TextView codeView;

    public LanguageButton(Context context) {
        this(context, null);
    }

    public LanguageButton(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LanguageButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setFocusable(true);
        setBackgroundResource(R.drawable.bg_home_pill);

        TypedValue ripple = new TypedValue();
        if (getContext().getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground, ripple, true)) {
            setForeground(ContextCompat.getDrawable(getContext(), ripple.resourceId));
        }

        int minTouch = getResources().getDimensionPixelSize(R.dimen.touch_min);
        setMinimumWidth(minTouch);
        setMinimumHeight(minTouch);
        int padH = dp(10);
        setPadding(padH, 0, padH, 0);

        ImageView icon = new ImageView(getContext());
        int iconSize = dp(16);
        LayoutParams iconParams = new LayoutParams(iconSize, iconSize);
        iconParams.gravity = Gravity.CENTER_VERTICAL;
        icon.setLayoutParams(iconParams);
        icon.setImageResource(R.drawable.ic_language);
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(icon);

        codeView = new TextView(getContext());
        LayoutParams codeParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        codeParams.gravity = Gravity.CENTER_VERTICAL;
        codeParams.setMarginStart(dp(4));
        codeView.setLayoutParams(codeParams);
        codeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        codeView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        codeView.setTextColor(ContextCompat.getColor(getContext(), R.color.home_accent_dark));
        codeView.setMaxLines(1);
        codeView.setIncludeFontPadding(false);
        addView(codeView);

        setOnClickListener(v -> LanguageDialog.show(getContext()));
        refresh();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refresh();
    }

    private void refresh() {
        if (codeView == null) {
            return;
        }
        Context context = getContext();
        codeView.setText(LanguageManager.shortCode(context));
        setContentDescription(context.getString(
                R.string.language_button_desc, LanguageManager.currentLabel(context)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
