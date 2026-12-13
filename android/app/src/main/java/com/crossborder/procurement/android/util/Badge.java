package com.crossborder.procurement.android.util;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.crossborder.procurement.android.R;

/**
 * Renders a business status as a customs stamp: a bordered rectangle whose
 * border style (dashed / solid / heavy) and text both carry meaning, so the
 * state stays readable without relying on colour alone.
 */
public final class Badge {

    private Badge() {
    }

    public static void apply(Context context, TextView view, String status) {
        view.setTextAppearance(R.style.Text_Stamp);
        view.setText(StatusText.of(context, status));
        int background;
        int foreground;
        if (status == null) {
            background = R.drawable.bg_stamp_neutral;
            foreground = R.color.ink_secondary;
        } else {
            switch (status) {
                case "NEED_INFO":
                case "PENDING_VERIFICATION":
                case "CLOSED_PENDING_VERIFICATION":
                case "OPEN":
                case "BUDGET":
                case "DRAFT":
                case "WITHDRAWN":
                case "SUPERSEDED":
                    background = R.drawable.bg_stamp_pending;
                    foreground = R.color.amber;
                    break;
                case "SUBMITTED":
                case "PROCESSING":
                case "QUOTED":
                case "SENT":
                case "RECRUITING":
                case "GROUP_INTENT":
                case "INTENT_CONFIRMED":
                case "FOLLOW_UP":
                case "PROCUREMENT":
                case "QC":
                case "SHIPPING":
                case "IN_PROGRESS":
                case "FORMAL":
                case "PUBLISHED":
                    background = R.drawable.bg_stamp_active;
                    foreground = R.color.brand_dark;
                    break;
                case "ACCEPTED":
                case "COMPLETED":
                case "DELIVERED":
                case "CLOSED":
                case "RESOLVED":
                case "ACTIVE":
                case "FORMED":
                    background = R.drawable.bg_stamp_good;
                    foreground = R.color.green;
                    break;
                case "CANCELLED":
                case "CLOSED_LOST":
                case "EXPIRED":
                case "FAILED":
                case "WITHDRAWN_AFTER_FREEZE":
                case "ARCHIVED":
                    background = R.drawable.bg_stamp_bad;
                    foreground = R.color.red;
                    break;
                default:
                    background = R.drawable.bg_stamp_neutral;
                    foreground = R.color.ink_secondary;
            }
        }
        view.setBackgroundResource(background);
        view.setTextColor(ContextCompat.getColor(context, foreground));
    }

    /**
     * Home-card variant: same status meaning, soft rounded pill instead of the
     * customs-stamp border used on detail pages.
     */
    public static void applySoft(Context context, TextView view, String status) {
        view.setTextAppearance(R.style.Text_Stamp);
        view.setText(StatusText.of(context, status));
        int background;
        int foreground;
        if (status == null) {
            background = R.color.home_neutral_soft;
            foreground = R.color.home_muted;
        } else {
            switch (status) {
                case "NEED_INFO":
                case "PENDING_VERIFICATION":
                case "CLOSED_PENDING_VERIFICATION":
                case "OPEN":
                case "BUDGET":
                case "DRAFT":
                case "WITHDRAWN":
                case "SUPERSEDED":
                    background = R.color.amber_soft;
                    foreground = R.color.amber;
                    break;
                case "SUBMITTED":
                case "PROCESSING":
                case "QUOTED":
                case "SENT":
                case "RECRUITING":
                case "GROUP_INTENT":
                case "INTENT_CONFIRMED":
                case "FOLLOW_UP":
                case "PROCUREMENT":
                case "QC":
                case "SHIPPING":
                case "IN_PROGRESS":
                case "FORMAL":
                case "PUBLISHED":
                    background = R.color.home_accent_soft;
                    foreground = R.color.home_accent_dark;
                    break;
                case "ACCEPTED":
                case "COMPLETED":
                case "DELIVERED":
                case "CLOSED":
                case "RESOLVED":
                case "ACTIVE":
                case "FORMED":
                    background = R.color.green_soft;
                    foreground = R.color.green;
                    break;
                case "CANCELLED":
                case "CLOSED_LOST":
                case "EXPIRED":
                case "FAILED":
                case "WITHDRAWN_AFTER_FREEZE":
                case "ARCHIVED":
                    background = R.color.red_soft;
                    foreground = R.color.red;
                    break;
                default:
                    background = R.color.home_neutral_soft;
                    foreground = R.color.home_muted;
            }
        }
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(ContextCompat.getColor(context, background));
        pill.setCornerRadius(dp(context, 11));
        view.setBackground(pill);
        view.setTextColor(ContextCompat.getColor(context, foreground));
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
