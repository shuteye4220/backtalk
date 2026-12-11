/*
 * Copyright 2026 Backtalk contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.android.accessibility.braille.brailledisplay.layout;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.android.accessibility.braille.brltty.BrailleInputEvent;
import com.google.common.collect.ImmutableList;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public final class CommandLayoutTest {
  private static final int NEXT = BrailleInputEvent.CMD_NAV_ITEM_NEXT;
  private static final int PREVIOUS = BrailleInputEvent.CMD_NAV_ITEM_PREVIOUS;
  private static final int COPY = BrailleInputEvent.CMD_SELECTION_COPY;

  @Test
  public void parse_readsNameCommandsAndChords() {
    CommandLayout.ParseResult result =
        CommandLayout.parse(
            "# A comment\n"
                + "name: My layout\n"
                + "\n"
                + "NAV_ITEM_NEXT: space+4, 4-8\r\n"
                + "nav_item_previous: space+1\n");
    assertEquals(ImmutableList.of(), result.errors);
    assertEquals("My layout", result.layout.getName());
    assertEquals(3, result.chordCount);
    assertEquals(NEXT, result.layout.commandFor(BrailleChord.parse("space+4")));
    assertEquals(NEXT, result.layout.commandFor(BrailleChord.parse("4-8")));
    assertEquals(PREVIOUS, result.layout.commandFor(BrailleChord.parse("space+1")));
    assertEquals(
        BrailleInputEvent.CMD_NONE, result.layout.commandFor(BrailleChord.parse("space+2")));
    assertEquals(
        ImmutableList.of(BrailleChord.parse("space+4"), BrailleChord.parse("4-8")),
        result.layout.chordsFor(NEXT));
    assertTrue(result.layout.hasChord(PREVIOUS));
    assertFalse(result.layout.hasChord(COPY));
  }

  @Test
  public void parse_laterLineWins() {
    CommandLayout layout =
        CommandLayout.parse("NAV_ITEM_NEXT: space+4\nNAV_ITEM_PREVIOUS: space+4\n").layout;
    assertEquals(PREVIOUS, layout.commandFor(BrailleChord.parse("space+4")));
    assertFalse(layout.hasChord(NEXT));
  }

  @Test
  public void parse_reportsAndSkipsBadLines() {
    CommandLayout.ParseResult result =
        CommandLayout.parse(
            "NO_SUCH_COMMAND: space+1\n"
                + "ROUTE: space+2\n"
                + "NAV_ITEM_NEXT:\n"
                + "just text\n"
                + "SELECTION_COPY: space+1-4, space+9\n");
    assertEquals(
        ImmutableList.of(
            "Line 1: unknown command NO_SUCH_COMMAND",
            "Line 2: ROUTE can't be run by a chord",
            "Line 3: no chords for NAV_ITEM_NEXT",
            "Line 4: expected a command, a colon and chords",
            "Line 5: not a chord: space+9"),
        result.errors);
    // The good chord on a line with a bad one is kept.
    assertEquals(1, result.chordCount);
    assertEquals(COPY, result.layout.commandFor(BrailleChord.parse("space+1-4")));
  }

  @Test
  public void parse_reportsAtMostTwentyErrors() {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < 50; i++) {
      text.append("NOPE: 1\n");
    }
    assertEquals(20, CommandLayout.parse(text.toString()).errors.size());
  }

  @Test
  public void parse_refusesTooLongText() {
    StringBuilder text = new StringBuilder("NAV_ITEM_NEXT: space+4\n");
    while (text.length() <= CommandLayout.MAX_TEXT_LENGTH) {
      text.append("# padding padding padding padding\n");
    }
    CommandLayout.ParseResult result = CommandLayout.parse(text.toString());
    assertEquals(0, result.chordCount);
    assertEquals(1, result.errors.size());
  }

  @Test
  public void cleanName_keepsOneShortLine() {
    assertEquals("A b", CommandLayout.cleanName(" A\nb\t"));
    assertEquals(60, CommandLayout.cleanName("x".repeat(100)).length());
  }

  @Test
  public void withChanges_addsMovesAndRemovesChords() {
    CommandLayout layout =
        CommandLayout.parse("NAV_ITEM_NEXT: space+4\nNAV_ITEM_PREVIOUS: space+1\n").layout;
    Map<Integer, Integer> changes = new HashMap<>();
    changes.put(BrailleChord.parse("space+1"), BrailleInputEvent.CMD_NONE);
    changes.put(BrailleChord.parse("space+4"), COPY);
    changes.put(BrailleChord.parse("4-8"), NEXT);
    CommandLayout changed = layout.withChanges(changes);
    assertEquals(BrailleInputEvent.CMD_NONE, changed.commandFor(BrailleChord.parse("space+1")));
    assertEquals(COPY, changed.commandFor(BrailleChord.parse("space+4")));
    assertEquals(NEXT, changed.commandFor(BrailleChord.parse("4-8")));
    // The original is unchanged.
    assertEquals(PREVIOUS, layout.commandFor(BrailleChord.parse("space+1")));
  }

  @Test
  public void toText_isReadBackAsTheSameLayout() {
    CommandLayout layout =
        CommandLayout.parse("NAV_ITEM_NEXT: space+4, 4-8\nSELECTION_COPY: space+1-4\n").layout;
    CommandLayout.ParseResult result =
        CommandLayout.parse(layout.toText("Mine\nsecond line", "First\nSecond"));
    assertEquals(ImmutableList.of(), result.errors);
    assertEquals("Mine second line", result.layout.getName());
    assertEquals(3, result.chordCount);
    assertEquals(layout.chordsFor(NEXT), result.layout.chordsFor(NEXT));
    assertEquals(layout.chordsFor(COPY), result.layout.chordsFor(COPY));
  }

  @Test
  public void builtInLayouts_readWithoutErrorsOrRepeatedChords() throws IOException {
    for (String name : new String[] {"bd_layout_google.txt", "bd_layout_standard.txt"}) {
      // Unit tests run in the module's folder.
      String text =
          new String(
              Files.readAllBytes(new File("src/phone/res/raw", name).toPath()),
              StandardCharsets.UTF_8);
      CommandLayout.ParseResult result = CommandLayout.parse(text);
      assertEquals(name, ImmutableList.of(), result.errors);
      // A chord given twice would leave the layout with fewer chords than the file lists.
      int listed = 0;
      for (String line : text.split("\n")) {
        String trimmed = line.trim();
        if (!trimmed.isEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("name:")) {
          listed += trimmed.substring(trimmed.indexOf(':') + 1).split(",").length;
        }
      }
      assertEquals(name, listed, result.chordCount);
      assertFalse(name, result.layout.getName().isEmpty());
    }
  }
}
