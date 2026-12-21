package com.crossborder.procurement.android.ui;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.util.LanguageManager;

/** Shared language picker used by the Profile row and every top-bar language button. */
public final class LanguageDialog {

    private LanguageDialog() {
    }

    public static void show(Context context) {
        String[] modes = LanguageManager.modes();
        String[] labels = new String[modes.length];
        int checked = 0;
        String current = LanguageManager.getMode();
        for (int i = 0; i < modes.length; i++) {
            labels[i] = LanguageManager.modeLabel(context, modes[i]);
            if (modes[i].equals(current)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(context)
                .setTitle(R.string.language_picker_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    String selected = modes[which];
                    if (!selected.equals(LanguageManager.getMode())) {
                        // AppCompat recreates the current Activity with the new locale;
                        // SessionManager keeps the signed-in session in SharedPreferences.
                        LanguageManager.setMode(context, selected);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
