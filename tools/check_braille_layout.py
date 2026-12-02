"""Checks a chord .kti: no duplicate chords, every offset named in BrlttyWrapper.c, and
SupportedCommand.java resolves each chord (first match, as convertToCommand does) to the
same command. SupportedCommand.java describes the layout in the app and maps the keys of
external displays, so it has to agree with the .kti file brltty uses.

Usage: python3 tools/check_braille_layout.py \
  braille/brltty/src/phone/tables/android-chords-standard.kti \
  braille/brltty/src/phone/jni/brlttywrapper/BrlttyWrapper.c \
  braille/brailledisplay/src/phone/java/com/google/android/accessibility/braille/brailledisplay/SupportedCommand.java
"""
import re, sys
from collections import defaultdict

kti, wrapper, java = sys.argv[1:4]
names = {int(o): n for n, o in re.findall(r'\{"(CMD_\w+)",\s*CUSTOM_KEY \+ (\d+)\}', open(wrapper).read())}
bad = []
kti_chords = defaultdict(list)
for line in open(kti):
    m = re.match(r"^(?:ifVar \w+ )?bind (.+?) ?KEY_FUNCTION\+(\d+)\s*$", line.strip())
    if not m:
        continue
    keys = m.group(1)
    space = keys.split("+")[0] == r"\{chord}"
    dots = tuple(sorted(int(d) for d in re.findall(r"\\\{chord(\d)\}", keys)))
    off = int(m.group(2)) - 100
    if off not in names:
        bad.append("offset %d has no command in BrlttyWrapper.c" % off)
    kti_chords[(space, dots)].append(names.get(off, "?"))
for k, v in kti_chords.items():
    if len(v) > 1:
        bad.append("duplicate chord %s: %s" % (k, v))

java_list = []
for p in open(java).read().split("new SupportedCommand(")[1:]:
    body = p.split(".add(")[0]
    cmd = re.search(r"BrailleInputEvent\s*\.\s*(CMD_\w+)", body).group(1)
    d = re.search(r"new BrailleCharacter\(([\d,\s]*)\)", body)
    if not d:
        continue
    dots = tuple(sorted(int(x) for x in d.group(1).split(",")))
    java_list.append((cmd, ("setSpace(true)" in body, dots)))
first = {}
for cmd, chord in java_list:
    first.setdefault(chord, cmd)
for chord, v in kti_chords.items():
    if first.get(chord) != v[0]:
        bad.append("chord %s: kti %s, Java resolves to %s" % (chord, v[0], first.get(chord)))
# Java entries that are reached through the context commands while typing.
VIA_CONTEXT = {"CMD_NAV_CHARACTER_PREVIOUS", "CMD_NAV_CHARACTER_NEXT", "CMD_NAV_WORD_PREVIOUS", "CMD_NAV_WORD_NEXT"}
# Keys not bound by these chord files: dots 7 and 8 alone, and the auto-scroll speed keys.
UNCHORDED = {"CMD_KEY_ENTER", "CMD_KEY_DEL", "CMD_INCREASE_AUTO_SCROLL_DURATION", "CMD_DECREASE_AUTO_SCROLL_DURATION"}
# Listed in Java but left unbound in Google's table too, since selecting by line doesn't work yet.
UNCHORDED |= {"CMD_SELECT_PREVIOUS_LINE", "CMD_SELECT_NEXT_LINE"}
for chord, cmd in first.items():
    if chord not in kti_chords and cmd not in UNCHORDED | VIA_CONTEXT:
        bad.append("Java lists %s on %s, which the kti does not bind" % (cmd, chord))
for cmd, chord in java_list:
    if cmd in VIA_CONTEXT and first[chord] == cmd:
        bad.append("%s shadows its context command on %s" % (cmd, chord))
print("\n".join(bad) or "ok")
sys.exit(1 if bad else 0)
