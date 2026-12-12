package com.crossborder.procurement.android.util;

import android.content.Context;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.crossborder.procurement.android.R;

public final class Badge {

    private Badge() {
    }

    public static void apply(Context context, TextView view, String status) {
        view.setText(StatusText.of(context, status));
        int background;
        int foreground;
        if (status == null) {
            background = R.color.line;
            foreground = R.color.ink_secondary;
        } else {
            switch (status) {
                case "NEED_INFO":
                case "WITHDRAWN":
                case "SUPERSEDED":
                case "PENDING_VERIFICATION":
                case "CLOSED_PENDING_VERIFICATION":
                case "OPEN":
                case "BUDGET":
                    background = R.color.amber_soft;
                    foreground = R.color.amber;
                    break;
                case "QUOTED":
                case "SENT":
                case "RECRUITING":
                case "PROCUREMENT":
                case "IN_PROGRESS":
                    background = R.color.brand_soft;
                    foreground = R.color.brand_dark;
                    break;
                case "INTENT_CONFIRMED":
                case "FOLLOW_UP":
                case "QC":
                case "SHIPPING":
                case "FORMED":
                case "ACCEPTED":
                    background = R.color.purple_soft;
                    foreground = R.color.purple;
                    break;
                case "COMPLETED":
                case "DELIVERED":
                case "CLOSED":
                case "RESOLVED":
                case "ACTIVE":
                    background = R.color.green_soft;
                    foreground = R.color.green;
                    break;
                case "CANCELLED":
                case "CLOSED_LOST":
                case "EXPIRED":
                case "FAILED":
                case "WITHDRAWN_AFTER_FREEZE":
                    background = R.color.red_soft;
                    foreground = R.color.red;
                    break;
                default:
                    background = R.color.line;
                    foreground = R.color.ink_secondary;
            }
        }
        view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, background)));
        view.setTextColor(ContextCompat.getColor(context, foreground));
    }
}
