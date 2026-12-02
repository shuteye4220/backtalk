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

import static com.google.android.accessibility.braille.common.translate.BrailleTranslateUtils.getDotsDescription;

import android.content.res.Resources;
import androidx.annotation.Nullable;
import com.google.android.accessibility.braille.brailledisplay.R;
import com.google.android.accessibility.braille.interfaces.BrailleCharacter;
import java.util.Locale;

/**
 * A chord on a braille keyboard, as one int: dots 1 to 8 in bits 0 to 7, and {@link #SPACE} when
 * the space bar is down too. This is the argument brltty gives a typed chord.
 */
public final class BrailleChord {
  /** Set when the space bar is part of the chord. It is brltty's BRL_DOTC. */
  public static final int SPACE = 0x100;

  /** The dots of a chord. */
  public static final int DOTS = 0xFF;

  /** Not a chord. */
  public static final int NONE = -1;

  private BrailleChord() {}

  /** Returns whether the space bar is part of the chord. */
  public static boolean hasSpace(int chord) {
    return (chord & SPACE) != 0;
  }

  /** Returns the dots of the chord. */
  public static int dots(int chord) {
    return chord & DOTS;
  }

  /**
   * Returns whether the chord can be bound to a command. It needs at least one dot: the space bar
   * alone types a space.
   */
  public static boolean isBindable(int chord) {
    return chord >= 0 && (chord & ~(SPACE | DOTS)) == 0 && dots(chord) != 0;
  }

  /** Returns the chord with these dots, with or without the space bar. */
  public static int of(boolean space, int dots) {
    return (space ? SPACE : 0) | (dots & DOTS);
  }

  /**
   * Parses a chord such as {@code space+1-4}, {@code 7-8} or {@code 145}. Returns {@link #NONE}
   * when the text isn't a bindable chord.
   */
  public static int parse(@Nullable String text) {
    if (text == null) {
      return NONE;
    }
    String rest = text.trim().toLowerCase(Locale.ROOT);
    boolean space = false;
    if (rest.startsWith("space")) {
      space = true;
      rest = rest.substring("space".length()).trim();
      if (rest.startsWith("+")) {
        rest = rest.substring(1).trim();
      } else if (!rest.isEmpty()) {
        return NONE;
      }
    }
    int dots = 0;
    for (int i = 0; i < rest.length(); i++) {
      char c = rest.charAt(i);
      if (c >= '1' && c <= '8') {
        int bit = 1 << (c - '1');
        if ((dots & bit) != 0) {
          return NONE;
        }
        dots |= bit;
      } else if (c != '-' && c != ' ') {
        return NONE;
      }
    }
    int chord = of(space, dots);
    return isBindable(chord) ? chord : NONE;
  }

  /** Formats a chord the way {@link #parse} reads it, such as {@code space+1-4}. */
  public static String format(int chord) {
    StringBuilder text = new StringBuilder();
    if (hasSpace(chord)) {
      text.append("space+");
    }
    for (int dot = 1; dot <= 8; dot++) {
      if ((chord & (1 << (dot - 1))) != 0) {
        if (text.length() > 0 && text.charAt(text.length() - 1) != '+') {
          text.append('-');
        }
        text.append(dot);
      }
    }
    return text.toString();
  }

  /** Describes a chord for speech and braille, such as "Space + dots 1 and 4". */
  public static String describe(Resources resources, int chord) {
    String dots = getDotsDescription(resources, toCharacter(chord));
    return hasSpace(chord)
        ? resources.getString(
            R.string.bd_commands_delimiter, resources.getString(R.string.bd_key_space), dots)
        : dots;
  }

  /** Returns the dots of a chord as a braille character. */
  public static BrailleCharacter toCharacter(int chord) {
    return new BrailleCharacter((byte) dots(chord));
  }
}
