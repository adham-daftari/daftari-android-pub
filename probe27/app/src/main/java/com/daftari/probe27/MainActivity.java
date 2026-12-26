package com.daftari.probe27;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String ver = "?";
        long code = -1;
        try {
            android.content.pm.PackageInfo pi =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            ver = pi.versionName;
            code = android.os.Build.VERSION.SDK_INT >= 28
                    ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable ignored) { }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(48, 48, 48, 48);

        TextView t = new TextView(this);
        t.setTextSize(24);
        t.setGravity(Gravity.CENTER);
        t.setText("التطبيق شغال\n\n"
                + getPackageName() + "\n"
                + "الإصدار " + ver + " (code " + code + ")\n"
                + "أندرويد " + android.os.Build.VERSION.RELEASE
                + " · API " + android.os.Build.VERSION.SDK_INT + "\n"
                + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
        root.addView(t);
        setContentView(root);
    }
}
