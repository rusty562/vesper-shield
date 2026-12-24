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

/** Your Shield change "prefer-nuvio": another app (AIOStreams) repeating a Nuvio episode can get its length wrong, so it looks Added by the update script (apply-shield-changes.py). */
final class ShieldPreferNuvio {
    private ShieldPreferNuvio() {}
    // finished. When both report the same episode at about the same position, keep Nuvio's. Positions further
    // apart mean you watched on elsewhere: both stay, and the newest wins as usual.
    static void preferNuvioCopy(List<Nuvio.Item> list, String nuvioPkg) {
        Map<String, Nuvio.Item> mine = new HashMap<>();
        for (Nuvio.Item it : list) if (nuvioPkg.equals(it.pkg)) mine.put(sameEpisodeKey(it), it);
        for (Iterator<Nuvio.Item> i = list.iterator(); i.hasNext(); ) {
            Nuvio.Item it = i.next();
            if (nuvioPkg.equals(it.pkg)) continue;
            Nuvio.Item own = mine.get(sameEpisodeKey(it));
            if (own == null || Math.abs(own.positionMs - it.positionMs) > 60_000L) continue;
            own.engaged = Math.max(own.engaged, it.engaged);
            i.remove();
        }
    }

    /** Title plus season and episode number; apps word the episode's name differently. */
    private static String sameEpisodeKey(Nuvio.Item it) {
        Matcher m = Pattern.compile("S\\d+\\s*:?\\s*E\\d+").matcher(it.episode == null ? "" : it.episode);
        String ep = m.find() ? m.group().replaceAll("[\\s:]", "") : "";
        return it.title.trim().toLowerCase(Locale.ROOT) + "|" + ep;
    }
}
