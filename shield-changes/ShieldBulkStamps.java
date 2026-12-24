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

/** Your Shield change "bulk-stamps": an app that rewrites its whole list stamps every title "watched just now" (CloudStream does). Added by the update script (apply-shield-changes.py). */
final class ShieldBulkStamps {
    private ShieldBulkStamps() {}
    private static final String TAG = "VesperFork";
    static void fixBulkStamps(Context c, List<Nuvio.Item> nuvioNext, List<Nuvio.Item> otherNext) {
        List<Nuvio.Item> allNext = new ArrayList<>(nuvioNext);
        allNext.addAll(otherNext);
        try {
            SharedPreferences seen = c.getSharedPreferences("cw_stamps", Context.MODE_PRIVATE);
            Map<String, String> before = new HashMap<>();
            for (Map.Entry<String, ?> e : seen.getAll().entrySet()) before.put(e.getKey(), String.valueOf(e.getValue()));
            Map<String, String> after = fixBulkStamps(allNext, before, System.currentTimeMillis());
            if (!after.equals(before)) {
                SharedPreferences.Editor ed = seen.edit().clear();
                for (Map.Entry<String, String> e : after.entrySet()) ed.putString(e.getKey(), e.getValue());
                ed.apply();
            }
        } catch (Throwable t) {
            Log.w(TAG, "watch next stamps", t);
        }
    }

    /** This many titles from one app stamped within BULK_SPAN_MS of each other: a list rewrite, not watching. */
    static final int BULK_COUNT = 5;
    static final long BULK_SPAN_MS = 10_000;

    /**
     * For titles whose "last watched" time came from a bulk rewrite, uses instead the time Vesper saw the position
     * change (0, "unknown", until it has), so they sort by real watching. Other titles keep their own time.
     * {@code before} and the result map "app|title" to "position:time" for every title read, to compare next time.
     */
    static Map<String, String> fixBulkStamps(List<Nuvio.Item> items, Map<String, String> before, long now) {
        List<Nuvio.Item> byTime = new ArrayList<>(items);
        Collections.sort(byTime, (a, b) -> {
            int app = String.valueOf(a.pkg).compareTo(String.valueOf(b.pkg));
            return app != 0 ? app : Long.compare(a.engaged, b.engaged);
        });
        Set<Nuvio.Item> bulk = new HashSet<>();
        for (int i = 0; i + BULK_COUNT <= byTime.size(); i++) {
            Nuvio.Item first = byTime.get(i), last = byTime.get(i + BULK_COUNT - 1);
            if (first.engaged > 0 && String.valueOf(first.pkg).equals(String.valueOf(last.pkg))
                    && last.engaged - first.engaged <= BULK_SPAN_MS) {
                for (int j = i; j < i + BULK_COUNT; j++) bulk.add(byTime.get(j));
            }
        }
        Set<String> knownApps = new HashSet<>();
        for (String k : before.keySet()) knownApps.add(k.substring(0, Math.max(0, k.indexOf('|'))));
        Map<String, String> after = new HashMap<>();
        for (Nuvio.Item it : items) {
            String key = it.pkg + "|" + it.title;
            String old = before.get(key);
            long changed = 0;
            if (old != null) {
                int cut = old.indexOf(':');
                long position = Long.parseLong(old.substring(0, cut));
                changed = position == it.positionMs ? Long.parseLong(old.substring(cut + 1)) : now;
            } else if (knownApps.contains(String.valueOf(it.pkg))) {
                changed = now; // a title this app didn't have last time: just started
            }
            after.put(key, it.positionMs + ":" + changed);
            if (bulk.contains(it)) it.engaged = changed;
        }
        return after;
    }
}
