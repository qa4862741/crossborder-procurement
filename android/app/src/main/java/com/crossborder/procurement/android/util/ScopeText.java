package com.crossborder.procurement.android.util;

import android.content.Context;

import com.crossborder.procurement.android.R;

/** Localized labels for group-buy scope (DOMESTIC / OVERSEAS). */
public final class ScopeText {

    private ScopeText() {
    }

    public static boolean isDomestic(String scope) {
        return "DOMESTIC".equalsIgnoreCase(scope);
    }

    public static String groupLabel(Context context, String scope) {
        return context.getString(isDomestic(scope)
                ? R.string.group_scope_domestic_group : R.string.group_scope_overseas_group);
    }
}
