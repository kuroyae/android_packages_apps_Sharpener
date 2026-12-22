// SPDX-License-Identifier: Apache-2.0
package com.arrow.support.preferences;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.widget.Toast;

import androidx.preference.MultiSelectListPreference;

import com.android.settings.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PrivatePackagesPreference extends MultiSelectListPreference {
    private static final String KEY = "arrow_private_packages";

    public PrivatePackagesPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
    }

    @Override
    protected void onClick() {
        Context context = getContext();
        PackageManager pm = context.getPackageManager();
        String raw = Settings.Secure.getString(context.getContentResolver(), KEY);
        Set<String> selected = new HashSet<>();
        if (!TextUtils.isEmpty(raw)) selected.addAll(Arrays.asList(raw.split(":")));

        List<ApplicationInfo> apps = new ArrayList<>();
        for (ApplicationInfo app : pm.getInstalledApplications(0)) {
            if ((app.flags & (ApplicationInfo.FLAG_SYSTEM
                    | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0) {
                apps.add(app);
            }
        }
        apps.sort(new ApplicationInfo.DisplayNameComparator(pm));
        List<String> labels = new ArrayList<>();
        List<String> packages = new ArrayList<>();
        for (ApplicationInfo app : apps) {
            labels.add(app.loadLabel(pm) + "\n" + app.packageName);
            packages.add(app.packageName);
        }
        // Stale selections can be cleared even after uninstalling an app.
        for (String name : selected) {
            if (!packages.contains(name)) {
                labels.add(name);
                packages.add(name);
            }
        }
        setEntries(labels.toArray(new String[0]));
        setEntryValues(packages.toArray(new String[0]));
        setValues(selected);
        super.onClick();
    }

    @Override
    public boolean callChangeListener(Object newValue) {
        if (!super.callChangeListener(newValue)) return false;
        boolean saved = Settings.Secure.putString(getContext().getContentResolver(),
                KEY, TextUtils.join(":", (Set<?>) newValue));
        if (!saved) {
            Toast.makeText(getContext(), R.string.arrow_private_apps_error, Toast.LENGTH_LONG).show();
        }
        return saved;
    }
}
