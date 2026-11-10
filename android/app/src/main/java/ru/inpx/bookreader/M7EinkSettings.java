package ru.inpx.bookreader;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * MEEBOOK M7 (rk356x, ROM Haoqing): per-app e-ink refresh-mode settings, written through the
 * system's exported provider {@code content://com.android.systemui.eink/einksettings}
 * (class {@code com.android.systemui.statusbar.phone.EinkSettingsProvider}, no permission
 * checks on insert/update).
 *
 * <p>The framework applies this row to our Activity on window focus
 * ({@code Activity.haoqingCustomOther → autoUpdateMode}): it pushes
 * {@code refresh_mode} into {@code sys.hq.updatemode} via the HqAddition service and
 * fires a full e-ink frame. So toggling here changes how <b>this app</b> is rendered
 * on the panel:
 * <ul>
 *   <li>{@code is_refresh_setting=1, refresh_mode=12} — A2 mode («R» in QS): fast
 *       animated updates, less ghosting, slightly more power;</li>
 *   <li>{@code is_refresh_setting=1, refresh_mode=256} — 256-shade gray (gamma256,
 *       «256» in QS): photos/gradients in 256 levels instead of the panel's default;</li>
 *   <li>{@code is_refresh_setting=0} — off: system default refresh for this app.</li>
 * </ul>
 *
 * <p>The two QS tiles on the system status bar (R / 256) reflect <i>global</i>
 * {@code sys.hq.updatemode.global} / {@code persist.hq.gray256} properties that only
 * uid system can write; a regular app cannot flip those icons directly. This class
 * gives the equivalent per-app switch (exactly the mechanism SystemUI's own tiles use
 * when a third-party app is in the foreground — {@code PaintConf.setAutoA2Enabled} /
 * {@code setColor256Enabled}).
 *
 * <p>Detected like {@link M7EpdRefresh}: rk356x board or Haoqing/MEEBOOK brand.
 */
final class M7EinkSettings {
    private static final String TAG = "M7EinkSettings";
    private static final String PROVIDER_AUTHORITY = "com.android.systemui.eink";
    private static final String PATH = "einksettings";

    private static final String COL_PKG = "package_name";
    private static final String COL_IS_REFRESH = "is_refresh_setting";
    private static final String COL_REFRESH_MODE = "refresh_mode";
    private static final String COL_256 = "app_256";

    /** A2 refresh mode id (EPD_A2) — the «R» QS switch, per app. */
    static final int MODE_A2 = 12;
    /** 256-shade gray mode id (gamma256) — the «256» QS switch, per app. */
    static final int MODE_GRAY256 = 256;

    static boolean supported;
    static boolean a2On;
    static boolean gray256On;

    private static boolean probed;
    private static boolean m7;
    private static Method sysPropGet;
    private static String lastError = "";

    private M7EinkSettings() {}

    static String lastError() {
        return lastError;
    }

    static synchronized boolean isSupported() {
        if (probed) return m7 && supported;
        probed = true;
        m7 = isLikelyM7();
        if (!m7) {
            lastError = "not m7";
            return false;
        }
        ensureSysPropGetter();
        // The provider is SystemUI's; it exists only on Haoqing ROMs.
        supported = true;
        Log.i(TAG, "init supported=true");
        return true;
    }

    /** Current per-app state from the provider row. Call on the main thread. */
    static synchronized void loadState(Context context) {
        if (!isSupported()) return;
        a2On = false;
        gray256On = false;
        lastError = "";
        String pkg = context.getPackageName();
        Uri uri = Uri.parse("content://" + PROVIDER_AUTHORITY + "/" + PATH);
        try {
            Cursor c = context.getContentResolver().query(uri, null, COL_PKG + " = ?", new String[]{pkg}, null);
            if (c == null) {
                lastError = "no provider row for " + pkg;
                Log.w(TAG, lastError);
                return;
            }
            if (c.moveToFirst()) {
                int isRefresh = c.getInt(c.getColumnIndexOrThrow(COL_IS_REFRESH));
                String mode = c.getString(c.getColumnIndexOrThrow(COL_REFRESH_MODE));
                a2On = isRefresh == 1 && String.valueOf(MODE_A2).equals(mode);
                gray256On = isRefresh == 1 && String.valueOf(MODE_GRAY256).equals(mode);
            }
            c.close();
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.w(TAG, "loadState failed", t);
        }
    }

    /**
     * Write the per-app refresh mode. Mirrors SystemUI's own QS tiles for a third-party app
     * ({@code PaintConf.setAutoA2Enabled} / {@code setColor256Enabled}): they only set
     * {@code is_refresh_setting} + {@code refresh_mode}.
     *
     * @param mode -1 off (system default for this app), {@link #MODE_A2} A2 «R», {@link #MODE_GRAY256} 256-gray «256»
     */
    static synchronized boolean setMode(Context context, int mode) {
        if (!isSupported()) return false;
        String pkg = context.getPackageName();
        Uri uri = Uri.parse("content://" + PROVIDER_AUTHORITY + "/" + PATH);
        try {
            ContentValues values = new ContentValues();
            if (mode == MODE_A2) {
                values.put(COL_IS_REFRESH, 1);
                values.put(COL_REFRESH_MODE, String.valueOf(MODE_A2));
            } else if (mode == MODE_GRAY256) {
                values.put(COL_IS_REFRESH, 1);
                values.put(COL_REFRESH_MODE, String.valueOf(MODE_GRAY256));
            } else {
                // off: clear only the flag, leave refresh_mode as the ROM seeded it
                values.put(COL_IS_REFRESH, 0);
            }

            int rows = context.getContentResolver().update(uri, values, COL_PKG + " = ?", new String[]{pkg});
            if (rows == 0) {
                // Row not seeded by SystemUI yet — insert a full default row mirroring the
                // columns present in the DB (unknown extras would be rejected).
                ContentValues insert = new ContentValues();
                insert.put(COL_PKG, pkg);
                insert.put("app_full_screen", 0);
                insert.put("app_dpi", 0);
                insert.put(COL_IS_REFRESH, mode == MODE_A2 || mode == MODE_GRAY256 ? 1 : 0);
                insert.put(COL_REFRESH_MODE, mode == MODE_A2 ? String.valueOf(MODE_A2)
                    : mode == MODE_GRAY256 ? String.valueOf(MODE_GRAY256) : "13");
                insert.put("refresh_frequency", 20);
                insert.put("app_use_system_contrast", 1);
                insert.put("app_contrast", 0);
                insert.put("app_anim_filter", 0);
                insert.put("app_bleach_mode", 0);
                insert.put("app_bleach_text_plus", 0);
                insert.put("app_bleach_icon_color", 0);
                insert.put("app_bleach_cover_color", 0);
                insert.put("app_bleach_bg_color", 0);
                insert.put("app_page_keys_as_volume_keys", 0);
                insert.put("app_page_slide_start", 20);
                insert.put("app_page_slide_end", 80);
                insert.put(COL_256, 0);
                Uri created = context.getContentResolver().insert(uri, insert);
                if (created == null) throw new IllegalStateException("insert returned null");
            }
            loadState(context);
            return true;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.w(TAG, "setMode(" + mode + ") failed", t);
            return false;
        }
    }

    private static void ensureSysPropGetter() {
        if (sysPropGet != null) return;
        try {
            sysPropGet = Class.forName("android.os.SystemProperties").getMethod("get", String.class);
        } catch (Throwable ignored) {
            sysPropGet = null;
        }
    }

    private static boolean isLikelyM7() {
        String platform = sysProp("ro.board.platform");
        if ("rk356x".equalsIgnoreCase(platform)) return true;
        String m = String.valueOf(Build.MANUFACTURER).toLowerCase(Locale.US);
        String b = String.valueOf(Build.BRAND).toLowerCase(Locale.US);
        String model = String.valueOf(Build.MODEL).toLowerCase(Locale.US);
        String product = String.valueOf(Build.PRODUCT).toLowerCase(Locale.US);
        return b.contains("haoqing") || b.contains("meebook")
            || m.contains("haoqing") || m.contains("meebook")
            || model.contains("meebook") || product.contains("meebook");
    }

    private static String sysProp(String key) {
        ensureSysPropGetter();
        if (sysPropGet == null) return "";
        try {
            Object v = sysPropGet.invoke(null, key);
            return v != null ? String.valueOf(v) : "";
        } catch (Throwable ignored) {
            return "";
        }
    }
}
