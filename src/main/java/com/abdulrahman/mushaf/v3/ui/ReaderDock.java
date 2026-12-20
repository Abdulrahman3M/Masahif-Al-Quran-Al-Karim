package com.abdulrahman.mushaf.v3.ui;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class ReaderDock {
    private ReaderDock() {}

    public static LinearLayout item(View icon, TextView title, int size, Runnable action) {
        LinearLayout cell = new LinearLayout(title.getContext());
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setContentDescription(title.getText());
        cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        cell.setFocusable(true);
        cell.setOnClickListener(view -> action.run());
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 0);
        title.setSingleLine();
        title.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        cell.addView(icon, size, size);
        cell.addView(title, -1, size);
        return cell;
    }
}