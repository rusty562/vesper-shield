#!/usr/bin/env python3
"""Adds your Shield changes to a fresh copy of Vesper.

Usage: apply-shield-changes.py <source folder> [change names to use...]
With no names, every change is tried. Prints one line per change: "ok <name>", "skip <name>: <why>" or "required <name>: <why>".
The required ones (fork-updates and fork-address: the in-app updater) can't be left out: then nothing is written and the exit code is 2.
Each change is its own file here (Shield*.java) plus a few one-line calls into it, put next to code found by pattern, so it still
finds its place when the developer moves things around. A change whose place can't be found is left out whole.
"""
import os, re, shutil, sys

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = "launcher/src/com/vesper/home/"


def after(pattern, line, start=None):
    """Insert `line` (may use \\1 etc.) after every line matching `pattern` (after `start`, first match only, if given)."""
    return ("after", pattern, line, start)


def before(pattern, line, start=None):
    return ("before", pattern, line, start)


def replace(pattern, line, start=None):
    """Replace what `pattern` matches with `line`; it has to be in the file exactly once."""
    return ("replace", pattern, line, start)


# name: (file, [steps]). Every step must find its place, or the change is skipped.
CHANGES = {
    "fork-updates": ("Updater.java", [ # "Check for updates" looks at your own builds
        replace(r'(Pattern TITLE = Pattern\.compile\(".*)\)"\);', r'\1" + ShieldUpdates.BUILD + ")");'),
        replace(r'(Pattern PLAIN = Pattern\.compile\("[^"]*")\);', r"\1 + ShieldUpdates.BUILD);"),
        replace(r'path\.startsWith\("/KC900/vesper-home/releases/"\)', r"(\g<0> || path.startsWith(ShieldUpdates.RELEASES))"),
    ]),
    "fork-address": ("Http.java", [ # the updater's question to GitHub goes to your own releases
        replace(r"return get\(url, 8000, 12000\);", "return get(ShieldUpdates.at(url), 8000, 12000);"),
    ]),
    "dock-icon": ("Apps.java", [
        after(r"a\.banner = .*\? packed : null;", "ShieldDockIcon.dockIcon(a, ri, pm); // Shield fork"),
    ]),
    "source-badge": ("HomeActivity.java", [
        before(r"p\.addView\(thumb,", "final View shieldBadge = ShieldSourceBadge.sourceBadge(this, thumb, it.pkg); // Shield fork",
               start=r"void fillContinue\("),
        after(r"p\.setOnFocusChangeListener\(\(v, has\) -> \{", "ShieldSourceBadge.showBadge(shieldBadge, has); // Shield fork",
              start=r"ShieldSourceBadge\.sourceBadge\("),
    ]),
    "prefer-nuvio": ("HomeActivity.java", [
        after(r"Streaming\.classify\(([^;]+), (\w+)\.continueWatching\);",
              r"ShieldPreferNuvio.preferNuvioCopy(\2.continueWatching, U.nuvioPkg(\1)); // Shield fork"),
    ]),
    "watch-next-log": ("Nuvio.java", [
        after(r"(\w+)\.engaged = getLong\(\w+, \"last_engagement_time_utc_millis\"\);", r"ShieldWatchNextLog.logWatchNext(\1); // Shield fork",
              start=r"static Result load\(Context \w+, final String"),
    ]),
    "bulk-stamps": ("Nuvio.java", [
        before(r"Collections\.sort\(nuvioNext,", "ShieldBulkStamps.fixBulkStamps(c, nuvioNext, otherNext); // Shield fork"),
    ]),
}

# Each change's own file, and the lines the on-screen text check needs about its texts.
REQUIRED = ["fork-updates", "fork-address"]
FILES = {"fork-updates": "ShieldUpdates.java", "fork-address": "ShieldUpdates.java", "dock-icon": "ShieldDockIcon.java", "source-badge": "ShieldSourceBadge.java", "prefer-nuvio": "ShieldPreferNuvio.java",
         "watch-next-log": "ShieldWatchNextLog.java", "bulk-stamps": "ShieldBulkStamps.java"}
TEXT_LIST = "launcher/tests/texts-to-move.tsv"
TEXT_LINES = {"watch-next-log": ["data\tShieldWatchNextLog.DIAG_TAG\tVesperDiag"],
              "bulk-stamps": ["data\tShieldBulkStamps.TAG\tVesperFork"]}


def apply_step(text, step):
    kind, pattern, line, start = step
    lines = text.split("\n")
    rx = re.compile(pattern)
    begin = 0
    if start:
        srx = re.compile(start)
        begin = next((i for i, l in enumerate(lines) if srx.search(l)), None)
        if begin is None:
            return None
    if kind == "replace":
        return rx.sub(line, text) if len(rx.findall(text)) == 1 else None
    hits = [i for i in range(begin, len(lines)) if rx.search(lines[i])]
    if not hits:
        return None
    if start:
        hits = hits[:1]
    for i in reversed(hits):
        indent = re.match(r"\s*", lines[i]).group()
        if kind == "after" and lines[i].rstrip().endswith("{"):
            indent += "    "
        new = indent + rx.search(lines[i]).expand(line)
        lines.insert(i + 1 if kind == "after" else i, new)
    return "\n".join(lines)


def main():
    root = sys.argv[1]
    wanted = sys.argv[2:] or list(CHANGES)
    wanted = [n for n in CHANGES if n in wanted or n in REQUIRED]
    files, used = {}, []
    for name in wanted:
        fname, steps = CHANGES[name]
        text = files.get(fname) or open(os.path.join(root, SRC, fname), encoding="utf-8").read()
        for step in steps:
            text = apply_step(text, step)
            if text is None:
                must = name in REQUIRED
                print(f"{'required' if must else 'skip'} {name}: couldn't find where it goes ({step[1]})")
                if must:
                    sys.exit(2)
                break
        else:
            files[fname] = text
            used.append(name)
            print(f"ok {name}")
    if not used:
        return
    for fname, text in files.items():
        open(os.path.join(root, SRC, fname), "w", encoding="utf-8").write(text)
    for name in used:
        shutil.copy(os.path.join(HERE, FILES[name]), os.path.join(root, SRC, FILES[name]))
    tsv = os.path.join(root, TEXT_LIST)
    want = [l for name in used for l in TEXT_LINES.get(name, [])]
    if want and os.path.exists(tsv):
        data = open(tsv, "rb").read().decode("utf-8")
        add = [l for l in want if l not in data.split("\n")]
        if add:
            if data and not data.endswith("\n"):
                data += "\n"
            open(tsv, "wb").write((data + "\n".join(add) + "\n").encode("utf-8"))

main()
