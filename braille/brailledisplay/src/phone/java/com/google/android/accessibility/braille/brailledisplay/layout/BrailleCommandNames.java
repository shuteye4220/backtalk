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

import androidx.annotation.Nullable;
import com.google.android.accessibility.braille.brltty.BrailleInputEvent;
import com.google.common.collect.ImmutableMap;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;

/**
 * The names of the commands in {@link BrailleInputEvent}, without the CMD_ prefix, as layout files
 * and the external braille display API write them. The app keeps the names of its own classes and
 * members (see proguard-rules.pro), so they can be read by reflection.
 */
public final class BrailleCommandNames {
  private static final ImmutableMap<String, Integer> CODES;
  private static final ImmutableMap<Integer, String> NAMES;

  static {
    ImmutableMap.Builder<String, Integer> codes = ImmutableMap.builder();
    ImmutableMap.Builder<Integer, String> names = ImmutableMap.builder();
    for (Field field : BrailleInputEvent.class.getFields()) {
      int modifiers = field.getModifiers();
      if (field.getName().startsWith("CMD_")
          && field.getType() == int.class
          && Modifier.isStatic(modifiers)) {
        try {
          String name = field.getName().substring(4);
          int code = field.getInt(null);
          codes.put(name, code);
          names.put(code, name);
        } catch (IllegalAccessException e) {
          // Public constants are always readable.
        }
      }
    }
    CODES = codes.buildKeepingLast();
    NAMES = names.buildKeepingLast();
  }

  private BrailleCommandNames() {}

  /** Returns the command with this name, case ignored, or null if there is none. */
  @Nullable
  public static Integer code(@Nullable String name) {
    return name == null ? null : CODES.get(name.trim().toUpperCase(Locale.ROOT));
  }

  /** Returns the name of a command, or null if it has none. */
  @Nullable
  public static String name(int command) {
    return NAMES.get(command);
  }

  /**
   * Returns whether a chord can run the command. Commands that take an argument, such as routing
   * keys, typing and selecting from a cell, can't.
   */
  public static boolean isBindable(int command) {
    return command != BrailleInputEvent.CMD_NONE
        && NAMES.containsKey(command)
        && BrailleInputEvent.argumentType(command) == BrailleInputEvent.ARGUMENT_NONE;
  }
}
