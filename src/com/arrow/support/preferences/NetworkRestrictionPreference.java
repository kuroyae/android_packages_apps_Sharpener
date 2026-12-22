// SPDX-License-Identifier: Apache-2.0
package com.arrow.support.preferences;

import android.Manifest;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.widget.Toast;

import androidx.preference.MultiSelectListPreference;

import com.android.settings.R;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class NetworkRestrictionPreference extends MultiSelectListPreference {
    private static final String KEY = "arrow_network_blocked_packages";
    private static final String ERROR = "arrow_network_restriction_error";

    public NetworkRestrictionPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
    }

    @Override
    protected void onClick() {
        Context context = getContext();
        if (Settings.Global.getInt(context.getContentResolver(), ERROR, 1) != 0) {
            Toast.makeText(context, R.string.arrow_network_warning, Toast.LENGTH_LONG).show();
        }
        String raw = Settings.Secure.getString(context.getContentResolver(), KEY);
        Set<String> blocked = new HashSet<>();
        if (!TextUtils.isEmpty(raw)) blocked.addAll(Arrays.asList(raw.split(":")));
        PackageManager pm = context.getPackageManager();
        List<String[]> rows = new ArrayList<>();
        Set<String> missing = new HashSet<>(blocked);
        for (PackageInfo pkg : pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            ApplicationInfo app = pkg.applicationInfo;
            if (app == null || (app.flags & (ApplicationInfo.FLAG_SYSTEM
                    | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                    || pkg.requestedPermissions == null
                    || !Arrays.asList(pkg.requestedPermissions).contains(Manifest.permission.INTERNET)) {
                continue;
            }
            String[] group = pm.getPackagesForUid(app.uid);
            if (group == null || group.length != 1 || !pkg.packageName.equals(group[0])) continue;
            String label = app.loadLabel(pm).toString().replace('\n', ' ');
            rows.add(new String[]{label, pkg.packageName});
            missing.remove(pkg.packageName);
        }
        for (String name : missing) {
            rows.add(new String[]{context.getString(R.string.arrow_network_unavailable), name});
        }
        if (rows.isEmpty()) {
            Toast.makeText(context, R.string.arrow_network_empty, Toast.LENGTH_LONG).show();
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
        String names = TextUtils.join(":", new TreeSet<>((Set<?>) value));
        try {
            if (Settings.Secure.putString(getContext().getContentResolver(), KEY, names)) {
                return true;
            }
        } catch (SecurityException ignored) {
            // Display a failure rather than changing the local checkboxes.
        }
        Toast.makeText(getContext(), R.string.arrow_network_error, Toast.LENGTH_LONG).show();
        return false;
    }
}
