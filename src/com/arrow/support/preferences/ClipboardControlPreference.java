// SPDX-License-Identifier: Apache-2.0
package com.arrow.support.preferences;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.util.AttributeSet;
import android.widget.Toast;

import androidx.preference.MultiSelectListPreference;

import com.android.settings.R;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClipboardControlPreference extends MultiSelectListPreference {
    private static final String READ = AppOpsManager.OPSTR_READ_CLIPBOARD;
    private final AppOpsManager mOps;
    private final PackageManager mPackages;

    public ClipboardControlPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        mOps = context.getSystemService(AppOpsManager.class);
        mPackages = context.getPackageManager();
        setPersistent(false); // AppOps owns the state for the current Android user.
    }

    private static boolean eligible(ApplicationInfo app) {
        return (app.flags & (ApplicationInfo.FLAG_SYSTEM
                | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0;
    }

    @Override
    protected void onClick() {
        List<String[]> rows = new ArrayList<>();
        Set<String> blocked = new HashSet<>();
        try {
            for (ApplicationInfo app : mPackages.getInstalledApplications(0)) {
                if (!eligible(app)) continue;
                String name = app.packageName;
                int mode = mOps.unsafeCheckOpRawNoThrow(READ, app.uid, name);
                if (mode == AppOpsManager.MODE_IGNORED) {
                    blocked.add(name);
                } else if (mode != AppOpsManager.MODE_ALLOWED) {
                    // Leave nonstandard modes managed by other policies alone.
                    continue;
                }
                String label = app.loadLabel(mPackages).toString().replace('\n', ' ');
                rows.add(new String[]{label, name});
            }
        } catch (SecurityException e) {
            showError();
            return;
        }
        if (rows.isEmpty()) {
            Toast.makeText(getContext(), R.string.arrow_clipboard_empty, Toast.LENGTH_LONG).show();
            return;
        }
        Collator order = Collator.getInstance();
        rows.sort((a, b) -> order.compare(a[0], b[0]));
        String[] labels = new String[rows.size()];
        String[] names = new String[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            String[] row = rows.get(i);
            labels[i] = row[0] + "\n" + row[1];
            names[i] = row[1];
        }
        setEntries(labels);
        setEntryValues(names);
        setValues(blocked);
        super.onClick();
    }

    @Override
    public boolean callChangeListener(Object value) {
        if (!super.callChangeListener(value)) return false;
        Set<?> requested = (Set<?>) value;
        Set<String> changed = new HashSet<>(getValues());
        for (Object item : requested) {
            String name = (String) item;
            if (!changed.add(name)) changed.remove(name);
        }
        boolean success = true;
        for (String name : changed) {
            try {
                ApplicationInfo app = mPackages.getApplicationInfo(name, 0);
                if (!eligible(app)) {
                    success = false;
                    continue;
                }
                int wanted = requested.contains(name)
                        ? AppOpsManager.MODE_IGNORED : AppOpsManager.MODE_ALLOWED;
                int current = mOps.unsafeCheckOpRawNoThrow(READ, app.uid, name);
                if (current == wanted) continue;
                if (current != AppOpsManager.MODE_ALLOWED && current != AppOpsManager.MODE_IGNORED) {
                    success = false;
                    continue;
                }
                mOps.setMode(READ, app.uid, name, wanted);
                if (mOps.unsafeCheckOpRawNoThrow(READ, app.uid, name) != wanted) success = false;
            } catch (PackageManager.NameNotFoundException | SecurityException
                    | IllegalArgumentException e) {
                success = false;
            }
        }
        if (!success) showError();
        return success;
    }

    private void showError() {
        Toast.makeText(getContext(), R.string.arrow_clipboard_error, Toast.LENGTH_LONG).show();
    }
}
