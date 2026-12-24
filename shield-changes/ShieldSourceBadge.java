package com.vesper.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Your Shield change "source-badge": which app a Continue watching title came from, as a small icon on the highlighted card only. Added by the update script (apply-shield-changes.py). */
final class ShieldSourceBadge {
    private ShieldSourceBadge() {}
    /** Adds the badge to the card's picture, hidden; returns it (null if the app is unknown). */
    static View sourceBadge(Context c, FrameLayout thumb, String pkg) {
        if (TextUtils.isEmpty(pkg)) return null;
        Drawable icon = Apps.loadCustomIcon(c, pkg);
        if (icon == null) {
            try { icon = c.getPackageManager().getApplicationIcon(pkg); } catch (Throwable notInstalled) { return null; }
        }
        ImageView badge = new ImageView(c);
        badge.setImageDrawable(icon);
        badge.setScaleType(ImageView.ScaleType.FIT_CENTER);
        badge.setBackground(V.shape(0xCC080A10, 4.5f, V.EDGE_LIGHT));
        badge.setPadding(V.dp(2), V.dp(2), V.dp(2), V.dp(2));
        badge.setVisibility(View.GONE);
        thumb.addView(badge, U.flp(V.dp(18), V.dp(18), Gravity.TOP | Gravity.END, 0, 3, 3, 0));
        return badge;
    }

    static void showBadge(View badge, boolean has) {
        if (badge != null) badge.setVisibility(has ? View.VISIBLE : View.GONE);
    }
}
