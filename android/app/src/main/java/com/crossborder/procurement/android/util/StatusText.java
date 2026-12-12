package com.crossborder.procurement.android.util;

import android.content.Context;

import com.crossborder.procurement.android.R;

public final class StatusText {

    private StatusText() {
    }

    public static String of(Context context, String status) {
        if (status == null) {
            return "-";
        }
        int res;
        switch (status) {
            case "SUBMITTED": res = R.string.status_submitted; break;
            case "NEED_INFO": res = R.string.status_need_info; break;
            case "PROCESSING": res = R.string.status_processing; break;
            case "QUOTED": res = R.string.status_quoted; break;
            case "GROUP_INTENT": res = R.string.status_group_intent; break;
            case "INTENT_CONFIRMED": res = R.string.status_intent_confirmed; break;
            case "FOLLOW_UP": res = R.string.status_follow_up; break;
            case "COMPLETED": res = R.string.status_completed; break;
            case "CANCELLED": res = R.string.status_cancelled; break;
            case "CLOSED_LOST": res = R.string.status_closed_lost; break;
            case "DRAFT": res = R.string.status_draft; break;
            case "SENT": res = R.string.status_sent; break;
            case "ACCEPTED": res = R.string.status_accepted; break;
            case "EXPIRED": res = R.string.status_expired; break;
            case "WITHDRAWN": res = R.string.status_withdrawn; break;
            case "SUPERSEDED": res = R.string.status_superseded; break;
            case "RECRUITING": res = R.string.status_recruiting; break;
            case "CLOSED_PENDING_VERIFICATION": res = R.string.status_closed_pending; break;
            case "FORMED": res = R.string.status_formed; break;
            case "FAILED": res = R.string.status_failed; break;
            case "PENDING_VERIFICATION": res = R.string.status_pending_verification; break;
            case "PROCUREMENT": res = R.string.status_procurement; break;
            case "QC": res = R.string.status_qc; break;
            case "SHIPPING": res = R.string.status_shipping; break;
            case "DELIVERED": res = R.string.status_delivered; break;
            case "CLOSED": res = R.string.status_closed; break;
            case "OPEN": res = R.string.status_open; break;
            case "IN_PROGRESS": res = R.string.status_in_progress; break;
            case "RESOLVED": res = R.string.status_resolved; break;
            case "ACTIVE": res = R.string.status_active; break;
            case "WITHDRAWN_AFTER_FREEZE": res = R.string.status_withdrawn_after_freeze; break;
            case "FORMAL": res = R.string.quote_formal; break;
            case "BUDGET": res = R.string.quote_budget; break;
            case "PUBLISHED": res = R.string.status_published; break;
            case "ARCHIVED": res = R.string.status_archived; break;
            default: return status;
        }
        return context.getString(res);
    }
}
