package com.afu.ct5probe;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.lang.reflect.Method;
import java.util.List;

public class MainActivity extends Activity {
    private final StringBuilder sb = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try { report(); } catch (Throwable t) { sb.append("ERROR: ").append(t).append("\n"); }
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextSize(13);
        tv.setPadding(24, 24, 24, 24);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        setContentView(sv);
        save();
    }

    private void save() {
        try {
            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null && (dir.exists() || dir.mkdirs())) {
                FileWriter w = new FileWriter(new File(dir, "ct5probe.txt"));
                w.write(sb.toString());
                w.close();
            }
        } catch (Throwable ignored) {}
        try {
            FileWriter w = new FileWriter(new File(getExternalFilesDir(null), "ct5probe.txt"));
            w.write(sb.toString());
            w.close();
        } catch (Throwable ignored) {}
    }

    private void report() throws Exception {
        sb.append("CT5 PROBE v1.0.0\n");
        sb.append("Android ").append(Build.VERSION.RELEASE)
          .append(" SDK ").append(Build.VERSION.SDK_INT)
          .append(" ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
          .append(" ").append(Build.DEVICE).append("\n");
        sb.append("Fingerprint: ").append(Build.FINGERPRINT).append("\n\n");

        PackageManager pm = getPackageManager();
        String[] targets = {"com.patac.service", "com.gm.appsdispatcher",
                "com.patac.hmi.settings", "com.ct5.dashboard", "com.android.systemui"};
        for (String p : targets) dumpPackage(pm, p);

        sb.append("\n=== 相关应用包 ===\n");
        try {
            List<PackageInfo> all = pm.getInstalledPackages(0);
            sb.append("total packages: ").append(all.size()).append("\n");
            String[] keys = {"patac", "gm.", "cadillac", "vehicle", "hmi", "onstar", "car.", "ct5", "saic", "pateo"};
            for (PackageInfo pi : all) {
                String n = pi.packageName.toLowerCase();
                for (String k : keys) {
                    if (n.contains(k)) { sb.append(pi.packageName).append(" v").append(pi.versionName).append("\n"); break; }
                }
            }
        } catch (Throwable t) { sb.append("list packages failed: ").append(t).append("\n"); }

        sb.append("\n=== 系统服务 ServiceManager ===\n");
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            Method m = sm.getMethod("listServices");
            String[] svcs = (String[]) m.invoke(null);
            if (svcs != null) {
                sb.append("total services: ").append(svcs.length).append("\n");
                for (String s : svcs) sb.append(s).append("\n");
            }
        } catch (Throwable t) { sb.append("listServices failed: ").append(t).append("\n"); }

        sb.append("\n=== android.car ===\n");
        try {
            Class<?> car = Class.forName("android.car.Car");
            sb.append("android.car.Car exists\n");
            Method m = car.getMethod("createCar", android.content.Context.class);
            Object c = m.invoke(null, this);
            sb.append("createCar: ").append(c).append("\n");
            if (c != null) {
                Method gm = car.getMethod("getCarManager", String.class);
                String[] mgrs = {"car_hvac", "car_info", "car_sensor", "car_property", "car_vendor_extension"};
                for (String name : mgrs) {
                    try { sb.append(name).append(": ").append(gm.invoke(c, name)).append("\n"); }
                    catch (Throwable t) { sb.append(name).append(" failed: ").append(t.getCause()).append("\n"); }
                }
            }
        } catch (Throwable t) { sb.append("android.car failed: ").append(t).append("\n"); }
    }

    private void dumpPackage(PackageManager pm, String pkg) {
        sb.append("\n=== ").append(pkg).append(" ===\n");
        int flags = PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES
                | PackageManager.GET_RECEIVERS | PackageManager.GET_PROVIDERS
                | PackageManager.GET_PERMISSIONS | PackageManager.GET_META_DATA;
        PackageInfo pi;
        try { pi = pm.getPackageInfo(pkg, flags); }
        catch (Throwable t) { sb.append("NOT FOUND / no access: ").append(t.getMessage()).append("\n"); return; }
        ApplicationInfo ai = pi.applicationInfo;
        sb.append("version ").append(pi.versionName)
          .append(" uid ").append(ai.uid)
          .append(" system ").append((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0)
          .append(" targetSdk ").append(ai.targetSdkVersion).append("\n");
        sb.append("sourceDir ").append(ai.sourceDir).append("\n");
        if (ai.metaData != null) sb.append("app metaData keys: ").append(ai.metaData.keySet()).append("\n");
        if (pi.requestedPermissions != null) {
            sb.append("-- requestedPermissions --\n");
            for (String p : pi.requestedPermissions) sb.append(p).append("\n");
        }
        if (pi.permissions != null) {
            sb.append("-- definedPermissions --\n");
            for (PermissionInfo p : pi.permissions)
                sb.append(p.name).append(" level=").append(p.protectionLevel).append("\n");
        }
        if (pi.services != null) {
            sb.append("-- services --\n");
            for (ServiceInfo s : pi.services)
                sb.append(s.name).append(" exported=").append(s.exported)
                  .append(" permission=").append(s.permission).append("\n");
        }
        if (pi.providers != null) {
            sb.append("-- providers --\n");
            for (ProviderInfo p : pi.providers)
                sb.append(p.name).append(" authority=").append(p.authority)
                  .append(" exported=").append(p.exported)
                  .append(" readPerm=").append(p.readPermission)
                  .append(" writePerm=").append(p.writePermission).append("\n");
        }
        if (pi.receivers != null) {
            sb.append("-- receivers --\n");
            for (ActivityInfo r : pi.receivers)
                sb.append(r.name).append(" exported=").append(r.exported)
                  .append(" permission=").append(r.permission).append("\n");
        }
        if (pi.activities != null) {
            sb.append("-- activities --\n");
            for (ActivityInfo a : pi.activities)
                sb.append(a.name).append(" exported=").append(a.exported)
                  .append(" permission=").append(a.permission).append("\n");
        }
    }
}
