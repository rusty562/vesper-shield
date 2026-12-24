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

/** Your Shield change "dock-icon": the dock's tiles are square and would cut a banner off, so they keep the app's own icon. Added by the update script (apply-shield-changes.py). */
final class ShieldDockIcon {
    private ShieldDockIcon() {}
    static void dockIcon(Apps.App a, ResolveInfo ri, PackageManager pm) {
        if (a.banner == null) return;
        try {
            Drawable own = ri.loadIcon(pm);
            if (own != null) a.icon = own;
        } catch (Throwable ignored) {}
    }
}
