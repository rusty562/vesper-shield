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

/** Your Shield change "watch-next-log": silent unless switched on from a computer (adb shell setprop log.tag.VesperDiag DEBUG) Added by the update script (apply-shield-changes.py). */
final class ShieldWatchNextLog {
    private ShieldWatchNextLog() {}
    static final String DIAG_TAG = "VesperDiag";
    static void logWatchNext(Nuvio.Item it) {
        if (!Log.isLoggable(DIAG_TAG, Log.DEBUG)) return;
        Log.d(DIAG_TAG, it.pkg + " | " + it.title + " | ep=" + it.episode + " | type=" + it.watchNextType
                + " | pos=" + it.positionMs / 1000 + "s dur=" + it.durationMs / 1000 + "s | ago="
                + (it.engaged > 0 ? (System.currentTimeMillis() - it.engaged) / 60000 + "min" : "unknown"));
    }
}
