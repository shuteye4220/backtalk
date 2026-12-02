"""Checks braille display command layout files, as Backtalk reads them.

Every line must name a command in BrailleInputEvent.java, without its CMD_ prefix, and give
chords that parse. A chord may only appear once in a file: Backtalk would use the later line,
which in a built-in layout is a mistake. A command that takes an argument (ROUTE,
LONG_PRESS_ROUTE, SELECTION_START, SELECTION_END, BRAILLE_KEY) can't be run by a chord.

Usage: python3 tools/check_braille_layout.py [layout files...]
With no files it checks the built-in layouts. Run from the top of the repository.
"""
import re
import sys

EVENT = ("braille/brltty/src/phone/java/com/google/android/accessibility/braille/brltty/"
         "BrailleInputEvent.java")
BUILT_IN = [
    "braille/brailledisplay/src/phone/res/raw/bd_layout_google.txt",
    "braille/brailledisplay/src/phone/res/raw/bd_layout_standard.txt",
]
NOT_BINDABLE = {"NONE", "ROUTE", "LONG_PRESS_ROUTE", "SELECTION_START", "SELECTION_END",
                "BRAILLE_KEY"}


def commands():
    text = open(EVENT).read()
    return {m.group(1) for m in re.finditer(r"public static final int CMD_(\w+)\s*=", text)}


def parse_chord(text):
    """Mirrors BrailleChord.parse: returns (space, dots) or None."""
    rest = text.strip().lower()
    space = False
    if rest.startswith("space"):
        space = True
        rest = rest[len("space"):].strip()
        if rest.startswith("+"):
            rest = rest[1:].strip()
        elif rest:
            return None
    dots = set()
    for c in rest:
        if "1" <= c <= "8":
            if c in dots:
                return None
            dots.add(c)
        elif c not in "- ":
            return None
    if not dots:
        return None
    return space, "".join(sorted(dots))


def check(path, names):
    problems = []
    seen = {}
    for number, line in enumerate(open(path, encoding="utf-8"), 1):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        key, colon, value = line.partition(":")
        key = key.strip()
        if not colon or not key:
            problems.append("%s:%d: expected a command, a colon and chords" % (path, number))
            continue
        if key.lower() == "name":
            continue
        name = key.upper()
        if name not in names:
            problems.append("%s:%d: unknown command %s" % (path, number, key))
            continue
        if name in NOT_BINDABLE:
            problems.append("%s:%d: %s can't be run by a chord" % (path, number, key))
            continue
        for text in value.split(","):
            chord = parse_chord(text)
            if chord is None:
                problems.append("%s:%d: not a chord: %s" % (path, number, text.strip()))
            elif chord in seen:
                problems.append("%s:%d: %s is also on line %d" % (path, number, text.strip(),
                                                                  seen[chord]))
            else:
                seen[chord] = number
    return problems


def main():
    names = commands()
    paths = sys.argv[1:] or BUILT_IN
    problems = [p for path in paths for p in check(path, names)]
    print("\n".join(problems) or "ok")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
