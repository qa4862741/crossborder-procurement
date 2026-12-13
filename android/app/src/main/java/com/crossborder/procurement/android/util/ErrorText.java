package com.crossborder.procurement.android.util;

import android.content.Context;

import com.crossborder.procurement.android.R;

/** Maps stable backend error codes to localized client messages. */
public final class ErrorText {

    private ErrorText() {
    }

    public static String of(Context context, String code) {
        if (code == null) {
            return null;
        }
        int res;
        switch (code) {
            case "QUOTE_EXPIRED": res = R.string.error_quote_expired; break;
            case "QUOTE_FEES_UNVERIFIED":
            case "QUOTE_NOT_FORMAL": res = R.string.error_fees_unverified; break;
            case "MOQ_NOT_MET": res = R.string.error_moq; break;
            case "GROUP_DEADLINE_REACHED":
            case "GROUP_NOT_RECRUITING":
            case "GROUP_NOT_FROZEN": res = R.string.error_group_closed; break;
            case "QUANTITY_STEP_INVALID":
            case "QUANTITY_BELOW_MIN":
            case "QUANTITY_NOT_INTEGER":
            case "QUANTITY_INVALID": res = R.string.error_quantity_rules; break;
            case "ALREADY_JOINED": res = R.string.error_already_joined; break;
            case "DEMAND_CHANGED":
            case "STALE_DEMAND_VERSION": res = R.string.error_demand_changed; break;
            case "QUOTE_SUPERSEDED": res = R.string.error_quote_superseded; break;
            case "QUOTE_NOT_ACCEPTABLE":
            case "QUOTE_VERSION_CLOSED": res = R.string.error_quote_not_acceptable; break;
            case "CHANNEL_CONFLICT":
            case "DEMAND_IN_GROUP": res = R.string.error_channel_conflict; break;
            case "UNAUTHORIZED": res = R.string.session_expired; break;
            case "FORBIDDEN": res = R.string.error_forbidden; break;
            case "FILE_TOO_LARGE": res = R.string.error_file_too_large; break;
            case "FILE_TYPE_NOT_ALLOWED": res = R.string.error_attachment_type; break;
            case "TOO_MANY_FILES": res = R.string.error_attachment_limit; break;
            case "FILE_EMPTY": res = R.string.error_file_upload; break;
            default: return null;
        }
        return context.getString(res);
    }
}
