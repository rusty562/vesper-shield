package com.vesper.home;

/**
 * Shield fork: "Check for updates" and "Install now" look at the fork's own builds on GitHub, which are signed with the
 * fork's key (the official ones can't install over it). Updater only takes these values.
 */
final class ShieldUpdates {
    private ShieldUpdates() {}

    private static final String REPO = "rusty562/vesper-shield";

    /** GitHub's newest published release; each build has a release and a tag of its own. */
    private static final String RELEASE_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String OFFICIAL_API = "https://api.github.com/repos/KC900/vesper-home/releases/";
    static final String RELEASES = "/" + REPO + "/releases/";

    /**
     * Where Http really asks: a question about the official releases goes to the fork's. Updater keeps the official
     * address, as the official checks want it (1.9.1).
     */
    static String at(String url) {
        return url != null && url.startsWith(OFFICIAL_API) ? RELEASE_API : url;
    }

    /**
     * The fork's build number after the official version ("1.9.0.133"), so a new build of the same official version is
     * an update too. Always three or four digits (shield-changes/build-number.sh); without one it's an official version.
     */
    static final String BUILD = "(?:\\.\\d{3,4})?";
}
