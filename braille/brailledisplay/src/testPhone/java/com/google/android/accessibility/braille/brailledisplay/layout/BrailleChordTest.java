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

import org.junit.Test;

public final class BrailleChordTest {
  private static final int DOT1 = 1;
  private static final int DOT4 = 1 << 3;
  private static final int DOT5 = 1 << 4;
  private static final int DOT7 = 1 << 6;
  private static final int DOT8 = 1 << 7;

  @Test
  public void parse_readsSpaceAndDots() {
    assertEquals(BrailleChord.SPACE | DOT1 | DOT4, BrailleChord.parse("space+1-4"));
    assertEquals(DOT7 | DOT8, BrailleChord.parse("7-8"));
    assertEquals(DOT1 | DOT4 | DOT5, BrailleChord.parse("145"));
  }

  @Test
  public void parse_ignoresCaseAndSpacing() {
    assertEquals(BrailleChord.SPACE | DOT1 | DOT4, BrailleChord.parse("  Space + 1 4 "));
    assertEquals(BrailleChord.SPACE | DOT7, BrailleChord.parse("SPACE+7"));
  }

  @Test
  public void parse_rejectsWhatIsNotABindableChord() {
    assertEquals(BrailleChord.NONE, BrailleChord.parse(null));
    assertEquals(BrailleChord.NONE, BrailleChord.parse(""));
    // The space bar alone types a space, so it can't run a command.
    assertEquals(BrailleChord.NONE, BrailleChord.parse("space"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("space+"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("spacebar+1"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("1-1"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("9"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("0"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("1+4"));
    assertEquals(BrailleChord.NONE, BrailleChord.parse("dot1"));
  }

  @Test
  public void format_isReadBackByParse_forEveryChord() {
    for (int chord = 0; chord <= (BrailleChord.SPACE | BrailleChord.DOTS); chord++) {
      if (BrailleChord.isBindable(chord)) {
        String text = BrailleChord.format(chord);
        assertEquals(text, chord, BrailleChord.parse(text));
      }
    }
  }

  @Test
  public void format_writesLayoutFileStyle() {
    assertEquals("space+1-4", BrailleChord.format(BrailleChord.SPACE | DOT1 | DOT4));
    assertEquals("7-8", BrailleChord.format(DOT7 | DOT8));
  }

  @Test
  public void isBindable_needsADotAndNoOtherBits() {
    assertTrue(BrailleChord.isBindable(DOT1));
    assertTrue(BrailleChord.isBindable(BrailleChord.SPACE | DOT8));
    assertFalse(BrailleChord.isBindable(0));
    assertFalse(BrailleChord.isBindable(BrailleChord.SPACE));
    assertFalse(BrailleChord.isBindable(BrailleChord.NONE));
    assertFalse(BrailleChord.isBindable(0x200 | DOT1));
  }

  @Test
  public void of_and_parts() {
    int chord = BrailleChord.of(/* space= */ true, DOT1 | DOT4);
    assertTrue(BrailleChord.hasSpace(chord));
    assertEquals(DOT1 | DOT4, BrailleChord.dots(chord));
    assertFalse(BrailleChord.hasSpace(BrailleChord.of(/* space= */ false, DOT1)));
    // Bits above dot 8 are dropped.
    assertEquals(DOT1, BrailleChord.of(/* space= */ false, 0x300 | DOT1));
  }
}
