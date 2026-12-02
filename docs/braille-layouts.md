# Braille display command layouts

A command layout decides which chord on a braille display's keyboard runs which command. Backtalk has two layouts built in, and can use layout files that you write or get from someone else.

* **Google**: TalkBack's layout, the default. It uses dots 7 and 8 with many commands, such as dots 4 and 8 for the next item.
* **Standard, like iOS and notetakers**: the chords of VoiceOver on iOS and of braille notetakers. Space with dot 1 or dot 4 moves to the previous or next item, Space with dot 2 or dot 5 pans, and Space with dot 3 or dot 6 moves by the reading control. While you type in a text field, Space with dots 2, 3, 5 and 6 move by word and character instead, as on a notetaker.

Choose the layout in **Braille display** settings > **Key bindings** > **Command layout**, which can also import and export layout files.

## Changing keys

To change the keys of a command, choose it in one of the groups of commands on the **Key bindings** screen:

* **Assign new keys** waits for you to press a chord on your braille display, and gives it to the command. If the chord already runs another command, Backtalk asks before taking it.
* **Remove** takes a chord away from the command.
* **Reset to the layout's keys** gives the command back the chords of the layout.

Your changes belong to the layout you made them in. **Reset your changes** undoes all of them, and **Export this layout** saves the layout with your changes as a file.

## Layout files

A layout file is a text file in UTF-8 of up to 32,000 characters. Each line is a command, a colon, and one or more chords separated by commas:

```
# Comments start with #.
name: My layout
NAV_ITEM_PREVIOUS: space+1
NAV_ITEM_NEXT: space+4, 4-8
SELECTION_COPY: space+1-4
KEY_DEL: 7
```

* `name:` gives the layout's name. Without it, the file's name is used.
* A chord is `space+` and dots, such as `space+1-4`, or dots alone, such as `7-8`. The dashes are optional: `space+14` is the same chord.
* Chords without Space type their dots in a text field, so dots alone suit commands that you don't need while typing, or dots 7 and 8.
* A chord runs one command. If two lines give the same chord, the later one wins.
* Lines that can't be read are left out, and Backtalk lists them when you import the file.

Some keys aren't in layouts: the space bar alone types a space, the display's own keys, such as its panning and routing keys, keep their commands, and while auto scroll runs, dots 1 and 4 change its speed.

`tools/check_braille_layout.py` checks layout files for unknown commands, chords that don't parse and chords given twice.

## Commands

The commands, with their chords in the built-in layouts. A command without chords can still be given some.

| Command | What it does | Google | Standard |
| --- | --- | --- | --- |
| `NAV_ITEM_NEXT` | Next item | `4-8` | `space+4` |
| `NAV_ITEM_PREVIOUS` | Previous item | `1-7` | `space+1` |
| `NAV_LINE_NEXT` | Next line |  | `space+4-7` |
| `NAV_LINE_PREVIOUS` | Previous line |  | `space+1-7` |
| `SCROLL_FORWARD` | Scroll forward | `1-3-5-8` | `space+1-4-5-6` |
| `SCROLL_BACKWARD` | Scroll backward | `2-4-6-7` | `space+3-4-5-6` |
| `NAV_TOP` | Top of page or beginning of text | `space+1-2-3` | `space+1-2-3` |
| `NAV_BOTTOM` | Bottom of page or end of text | `space+4-5-6` | `space+4-5-6` |
| `TABLE_ROW_NEXT` | Next row | `space+4-7-8` | `space+4-7-8` |
| `TABLE_ROW_PREVIOUS` | Previous row | `space+1-7-8` | `space+1-7-8` |
| `TABLE_COL_NEXT` | Next column | `space+5-7-8` | `space+5-7-8` |
| `TABLE_COL_PREVIOUS` | Previous column | `space+2-7-8` | `space+2-7-8` |
| `GLOBAL_BACK` | Go back | `space+1-2` | `space+1-2` |
| `GLOBAL_HOME` | Go home | `space+1-2-5` | `space+1-2-5` |
| `GLOBAL_RECENTS` | Open recent apps | `space+1-2-3-5` | `space+1-2-3-5` |
| `GLOBAL_NOTIFICATIONS` | Open notifications | `space+1-3-4-5` | `space+4-6` |
| `HELP` | Open braille display commands | `1-3-7-8` | `space+1-3` |
| `UNVISITED_LINK_NEXT_IN_BROWSE` | Next unvisited link, in browse mode | `1-3-6` | `1-3-6` |
| `UNVISITED_LINK_NEXT` | Next unvisited link, outside browse mode | `1-3-6-8` | `1-3-6-8` |
| `UNVISITED_LINK_PREVIOUS` | Previous unvisited link | `1-3-6-7` | `1-3-6-7` |
| `TOGGLE_SCREEN_SEARCH` | Open screen search | `space+3-4` | `space+1-2-4` |
| `EDIT_CUSTOM_LABEL` | Edit custom label | `space+1-3-4-8` | `space+1-2-3-4-6` |
| `SWITCH_TO_NEXT_INPUT_LANGUAGE` | Switch to the next typing language | `2-4-7-8` | `2-4-7-8` |
| `SWITCH_TO_NEXT_OUTPUT_LANGUAGE` | Switch to the next reading language | `1-3-5-7-8` | `1-3-5-7-8` |
| `BRAILLE_DISPLAY_SETTINGS` | Open braille display settings | `1-2-7-8` | `1-2-7-8` |
| `TALKBACK_SETTINGS` | Open Backtalk settings | `2-3-4-5-7-8` | `2-3-4-5-7-8` |
| `QUICK_SETTINGS` | Open Quick Settings | `space+1-2-3-4-5` | `space+2-5` |
| `ALL_APPS` | Open all apps | `space+1-2-3-4` | `space+1-2-3-4` |
| `OPEN_TALKBACK_MENU` | Open Backtalk menu | `space+1-3-4` | `space+1-3-4` |
| `KEY_DEL` | Delete | `7` | `7` |
| `KEY_ENTER` | Activate current item | `8` | `8, space+3-6` |
| `TURN_OFF_BRAILLE_DISPLAY` | Turn off braille display | `1-2-3-4-5-6-7-8` | `1-2-3-4-5-6-7-8` |
| `NAV_WINDOW_PREVIOUS` | Previous window | `2-4-5-6-7` | `2-4-5-6-7` |
| `NAV_WINDOW_NEXT` | Next window | `2-4-5-6-8` | `2-4-5-6-8` |
| `DEL_WORD` | Delete a word | `space+2-7` | `space+2-7` |
| `TOGGLE_VOICE_FEEDBACK` | Turn Backtalk speech on or off | `1-3-4-7-8` | `1-3-4-7-8` |
| `PREVIOUS_READING_CONTROL` | Previous reading control | `2-3-7-8` | `space+2-3` |
| `NEXT_READING_CONTROL` | Next reading control | `5-6-7-8` | `space+5-6` |
| `TOGGLE_BRAILLE_GRADE` | Switch between contracted and uncontracted | `space+1-2-4-5` | `space+1-2-4-5` |
| `LONG_PRESS_CURRENT` | Touch and hold current item | `space+8` | `space+3-6-7-8` |
| `STOP_READING` | Stop reading | `7-8` | `7-8` |
| `SELECTION_CUT` | Cut text | `space+1-3-4-6-8` | `space+1-3-4-6` |
| `SELECTION_COPY` | Copy text | `space+1-4-8` | `space+1-4` |
| `SELECTION_PASTE` | Paste text | `space+1-2-3-6-8` | `space+1-2-3-6` |
| `SELECTION_SELECT_ALL` | Select all text | `space+1-2-3-4-5-6-8` | `space+2-3-5-6` |
| `SELECT_PREVIOUS_CHARACTER` | Select previous character | `space+3-8` | `space+3-8` |
| `SELECT_NEXT_CHARACTER` | Select next character | `space+6-8` | `space+6-8` |
| `SELECT_PREVIOUS_WORD` | Select previous word | `space+2-8` | `space+2-8` |
| `SELECT_NEXT_WORD` | Select next word | `space+5-8` | `space+5-8` |
| `TOGGLE_AUTO_SCROLL` | Turn auto-scroll on or off | `space+1-2-4-5-6` | `space+1-2-4-5-6` |
| `PLAY_PAUSE_MEDIA` | Play or pause media | `space+7-8` | `space+1-5-6` |
| `NEXT_INPUT_METHOD` | Switch to next keyboard | `space+1-3-8` | `space+1-3-8` |
| `SELECTION_SELECT_CURRENT_TO_START` | Select from cursor to beginning of text box | `space+1-2-3-7-8` | `space+1-2-3-7-8` |
| `SELECTION_SELECT_CURRENT_TO_END` | Select from cursor to end of text box | `space+4-5-6-7-8` | `space+4-5-6-7-8` |
| `SHOW_POPUP_MESSAGE_HISTORY` | Show recent device messages | `space+1-3-4-5-7-8` | `space+1-3-4-5` |
| `CAPTION_ENTER_OR_EXIT` | Show or hide captions | `space+1-4-7-8` | `space+1-4-7-8` |
| `TOGGLE_BROWSE_MODE` | Enter or exit browse mode | `space+1-3-4-6` | `space+1-2-3-4-5` |
| `ARIA_LANDMARK_NEXT_IN_BROWSE` | Next ARIA Landmark, in browse mode | `1-4-5` | `1-4-5` |
| `ARIA_LANDMARK_NEXT` | Next ARIA Landmark, outside browse mode | `1-4-5-8` | `1-4-5-8` |
| `ARIA_LANDMARK_PREVIOUS` | Previous ARIA Landmark | `1-4-5-7` | `1-4-5-7` |
| `GRAPHIC_NEXT_IN_BROWSE` | Next graphic, in browse mode | `1-2-4-5` | `1-2-4-5` |
| `GRAPHIC_NEXT` | Next graphic, outside browse mode | `1-2-4-5-8` | `1-2-4-5-8` |
| `GRAPHIC_PREVIOUS` | Previous graphic | `1-2-4-5-7` | `1-2-4-5-7` |
| `LIST_NEXT_IN_BROWSE` | Next list, in browse mode | `1-2-3` | `1-2-3` |
| `LIST_NEXT` | Next list, outside browse mode | `1-2-3-8` | `1-2-3-8` |
| `LIST_PREVIOUS` | Previous list | `1-2-3-7` | `1-2-3-7` |
| `LIST_ITEM_NEXT_IN_BROWSE` | Next list item, in browse mode | `2-4` | `2-4` |
| `LIST_ITEM_NEXT` | Next list item, outside browse mode | `2-4-8` | `2-4-8` |
| `LIST_ITEM_PREVIOUS` | Previous list item | `2-4-7` | `2-4-7` |
| `TABLE_NEXT_IN_BROWSE` | Next table, in browse mode | `2-3-4-5` | `2-3-4-5` |
| `TABLE_NEXT` | Next table, outside browse mode | `2-3-4-5-8` | `2-3-4-5-8` |
| `TABLE_PREVIOUS` | Previous table | `2-3-4-5-7` | `2-3-4-5-7` |
| `HEADING_NEXT_IN_BROWSE` | Next heading, in browse mode | `1-2-5` | `1-2-5` |
| `HEADING_NEXT` | Next heading, outside browse mode | `1-2-5-8` | `1-2-5-8` |
| `HEADING_PREVIOUS` | Previous heading | `1-2-5-7` | `1-2-5-7` |
| `HEADING_1_NEXT_IN_BROWSE` | Next heading level 1, in browse mode | `2` | `2` |
| `HEADING_1_NEXT` | Next heading level 1, outside browse mode | `2-8` | `2-8` |
| `HEADING_1_PREVIOUS` | Previous heading level 1 | `2-7` | `2-7` |
| `HEADING_2_NEXT_IN_BROWSE` | Next heading level 2, in browse mode | `2-3` | `2-3` |
| `HEADING_2_NEXT` | Next heading level 2, outside browse mode | `2-3-8` | `2-3-8` |
| `HEADING_2_PREVIOUS` | Previous heading level 2 | `2-3-7` | `2-3-7` |
| `HEADING_3_NEXT_IN_BROWSE` | Next heading level 3, in browse mode | `2-5` | `2-5` |
| `HEADING_3_NEXT` | Next heading level 3, outside browse mode | `2-5-8` | `2-5-8` |
| `HEADING_3_PREVIOUS` | Previous heading level 3 | `2-5-7` | `2-5-7` |
| `HEADING_4_NEXT_IN_BROWSE` | Next heading level 4, in browse mode | `2-5-6` | `2-5-6` |
| `HEADING_4_NEXT` | Next heading level 4, outside browse mode | `2-5-6-8` | `2-5-6-8` |
| `HEADING_4_PREVIOUS` | Previous heading level 4 | `2-5-6-7` | `2-5-6-7` |
| `HEADING_5_NEXT_IN_BROWSE` | Next heading level 5, in browse mode | `2-6` | `2-6` |
| `HEADING_5_NEXT` | Next heading level 5, outside browse mode | `2-6-8` | `2-6-8` |
| `HEADING_5_PREVIOUS` | Previous heading level 5 | `2-6-7` | `2-6-7` |
| `HEADING_6_NEXT_IN_BROWSE` | Next heading level 6, in browse mode | `2-3-5` | `2-3-5` |
| `HEADING_6_NEXT` | Next heading level 6, outside browse mode | `2-3-5-8` | `2-3-5-8` |
| `HEADING_6_PREVIOUS` | Previous heading level 6 | `2-3-5-7` | `2-3-5-7` |
| `CONTROL_NEXT_IN_BROWSE` | Next control, in browse mode | `1-2-4` | `1-2-4` |
| `CONTROL_NEXT` | Next control, outside browse mode | `1-2-4-8` | `1-2-4-8` |
| `CONTROL_PREVIOUS` | Previous control | `1-2-4-7` | `1-2-4-7` |
| `BUTTON_NEXT_IN_BROWSE` | Next button, in browse mode | `1-2` | `1-2` |
| `BUTTON_NEXT` | Next button, outside browse mode | `1-2-8` | `1-2-8` |
| `BUTTON_PREVIOUS` | Previous button | `1-2-7` | `1-2-7` |
| `CHECKBOX_NEXT_IN_BROWSE` | Next checkbox, in browse mode | `1-3-4-6` | `1-3-4-6` |
| `CHECKBOX_NEXT` | Next checkbox, outside browse mode | `1-3-4-6-8` | `1-3-4-6-8` |
| `CHECKBOX_PREVIOUS` | Previous checkbox | `1-3-4-6-7` | `1-3-4-6-7` |
| `RADIO_BUTTON_NEXT_IN_BROWSE` | Next radio button, in browse mode | `1-2-3-5` | `1-2-3-5` |
| `RADIO_BUTTON_NEXT` | Next radio button, outside browse mode | `1-2-3-5-8` | `1-2-3-5-8` |
| `RADIO_BUTTON_PREVIOUS` | Previous radio button | `1-2-3-5-7` | `1-2-3-5-7` |
| `COMBO_BOX_NEXT_IN_BROWSE` | Next combo box, in browse mode | `1-4` | `1-4` |
| `COMBO_BOX_NEXT` | Next combo box, outside browse mode | `1-4-8` | `1-4-8` |
| `COMBO_BOX_PREVIOUS` | Previous combo box | `1-4-7` | `1-4-7` |
| `EDIT_FIELD_NEXT_IN_BROWSE` | Next edit field, in browse mode | `1-5` | `1-5` |
| `EDIT_FIELD_NEXT` | Next edit field, outside browse mode | `1-5-8` | `1-5-8` |
| `EDIT_FIELD_PREVIOUS` | Previous edit field | `1-5-7` | `1-5-7` |
| `LINK_NEXT_IN_BROWSE` | Next link, in browse mode | `1-3` | `1-3` |
| `LINK_NEXT` | Next link, outside browse mode | `1-3-8` | `1-3-8` |
| `LINK_PREVIOUS` | Previous link | `1-3-7` | `1-3-7` |
| `VISITED_LINK_NEXT_IN_BROWSE` | Next visited link, in browse mode | `1-2-3-6` | `1-2-3-6` |
| `VISITED_LINK_NEXT` | Next visited link, outside browse mode | `1-2-3-6-8` | `1-2-3-6-8` |
| `VISITED_LINK_PREVIOUS` | Previous visited link | `1-2-3-6-7` | `1-2-3-6-7` |
| `NAV_PAN_UP_OR_WORD_PREVIOUS` | Pan up, or previous word while typing |  | `space+2` |
| `NAV_PAN_DOWN_OR_WORD_NEXT` | Pan down, or next word while typing |  | `space+5` |
| `READING_CONTROL_BACKWARD_OR_CHARACTER_PREVIOUS` | Move backward by reading control, or previous character while typing |  | `space+3` |
| `READING_CONTROL_FORWARD_OR_CHARACTER_NEXT` | Move forward by reading control, or next character while typing |  | `space+6` |
| `NAV_CHARACTER_PREVIOUS` | Previous character | `space+3` |  |
| `NAV_CHARACTER_NEXT` | Next character | `space+6` |  |
| `NAV_WORD_PREVIOUS` | Previous word | `space+2` |  |
| `NAV_WORD_NEXT` | Next word | `space+5` |  |
| `NAVIGATE_BY_READING_GRANULARITY_OR_ADJUST_READING_CONTROL_BACKWARD` | Move navigation focus backward or adjust reading control down | `3-7` |  |
| `NAVIGATE_BY_READING_GRANULARITY_OR_ADJUST_READING_CONTROL_FORWARD` | Move navigation focus forward or adjust reading control up | `6-8` |  |

Some more commands can be given chords, though neither built-in layout uses them, such as `NAV_PAN_UP` and `NAV_PAN_DOWN`, which pan without moving by word in a text field. Any command in `BrailleInputEvent` can be named without its `CMD_` prefix, except those that take an argument: `ROUTE`, `LONG_PRESS_ROUTE`, `SELECTION_START`, `SELECTION_END` and `BRAILLE_KEY`.
