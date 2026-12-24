package com.vesper.home;

/**
 * Shield fork: "Check for updates" and "Install now" look at the fork's own builds on GitHub, which are signed with the
 * fork's key (the official ones can't install over it). Updater only takes these values.
 */
final class ShieldUpdates {
    private ShieldUpdates() {}

    private static final String REPO = "rusty562/vesper-shield";

    /** GitHub's newest published release; each build has a release and a tag of its own. */
    static final String RELEASE_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    static final String APK_URL = "https://github.com/" + REPO + "/releases/latest/download/VesperHome.apk";
    static final String RELEASES = "/" + REPO + "/releases/";

    /**
     * The fork's build number after the official version ("1.9.0.133"), so a new build of the same official version is
     * an update too. Always three or four digits (shield-changes/build-number.sh); without one it's an official version.
     */
    static final String BUILD = "(?:\\.\\d{3,4})?";
}
