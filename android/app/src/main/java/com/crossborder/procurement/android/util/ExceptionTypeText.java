package com.crossborder.procurement.android.util;

import android.content.Context;

import com.crossborder.procurement.android.R;

public final class ExceptionTypeText {

    private ExceptionTypeText() {
    }

    public static String of(Context context, String type) {
        if (type == null) {
            return "-";
        }
        switch (type) {
            case "OUT_OF_STOCK": return context.getString(R.string.type_out_of_stock);
            case "SPEC_CHANGE": return context.getString(R.string.type_spec_change);
            case "PRICE_DISPUTE": return context.getString(R.string.type_price_dispute);
            case "LOGISTICS_DELAY": return context.getString(R.string.type_logistics_delay);
            case "QUALITY_ISSUE": return context.getString(R.string.type_quality_issue);
            case "CANCELLATION": return context.getString(R.string.type_cancellation);
            default: return context.getString(R.string.type_other);
        }
    }
}
