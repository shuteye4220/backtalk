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

import com.google.android.accessibility.braille.brltty.BrailleInputEvent;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which braille keyboard chord runs which command. Each chord runs at most one command, and a
 * command can have several chords.
 *
 * <p>A layout file has one command per line: its name without CMD_ (see {@link
 * BrailleCommandNames}), a colon and its chords separated by commas, such as {@code SELECTION_COPY:
 * space+1-4}. A line {@code name: My layout} names the layout, and lines starting with # are
 * comments. When two lines give the same chord, the later one wins.
 */
public final class CommandLayout {
  /** The most text a layout file may have, so that a mistaken file can't use much memory. */
  public static final int MAX_TEXT_LENGTH = 32_000;

  private static final String NAME_KEY = "name";
  private static final int MAX_NAME_LENGTH = 60;
  private static final int MAX_ERRORS = 20;

  private final String name;
  // Chords to commands, in the order the file gave them.
  private final ImmutableMap<Integer, Integer> commands;

  private CommandLayout(String name, Map<Integer, Integer> commands) {
    this.name = name;
    this.commands = ImmutableMap.copyOf(commands);
  }

  /** An empty layout, for when a layout can't be read. */
  public static CommandLayout empty() {
    return new CommandLayout("", ImmutableMap.of());
  }

  /** The name the file gave, or an empty string. */
  public String getName() {
    return name;
  }

  /** Returns the command a chord runs, or {@link BrailleInputEvent#CMD_NONE}. */
  public int commandFor(int chord) {
    Integer command = commands.get(chord);
    return command == null ? BrailleInputEvent.CMD_NONE : command;
  }

  /** Returns the chords that run a command, in the order the layout gave them. */
  public ImmutableList<Integer> chordsFor(int command) {
    ImmutableList.Builder<Integer> chords = ImmutableList.builder();
    for (Map.Entry<Integer, Integer> entry : commands.entrySet()) {
      if (entry.getValue() == command) {
        chords.add(entry.getKey());
      }
    }
    return chords.build();
  }

  /** Returns whether any chord runs the command. */
  public boolean hasChord(int command) {
    return commands.containsValue(command);
  }

  /**
   * Returns this layout with changes: each chord runs the command it's mapped to, or nothing when
   * mapped to {@link BrailleInputEvent#CMD_NONE}.
   */
  public CommandLayout withChanges(Map<Integer, Integer> changes) {
    if (changes.isEmpty()) {
      return this;
    }
    LinkedHashMap<Integer, Integer> result = new LinkedHashMap<>(commands);
    for (Map.Entry<Integer, Integer> change : changes.entrySet()) {
      if (change.getValue() == BrailleInputEvent.CMD_NONE) {
        result.remove(change.getKey());
      } else {
        result.put(change.getKey(), change.getValue());
      }
    }
    return new CommandLayout(name, result);
  }

  /** Writes the layout as a layout file, with the given name. */
  public String toText(String layoutName, String comment) {
    // Group the chords by command, in the order the commands first appear.
    LinkedHashMap<Integer, List<Integer>> chordsByCommand = new LinkedHashMap<>();
    for (Map.Entry<Integer, Integer> entry : commands.entrySet()) {
      chordsByCommand.computeIfAbsent(entry.getValue(), c -> new ArrayList<>()).add(entry.getKey());
    }
    StringBuilder text = new StringBuilder();
    for (String line : comment.split("\n")) {
      text.append("# ").append(line).append('\n');
    }
    text.append(NAME_KEY).append(": ").append(cleanName(layoutName)).append('\n');
    for (Map.Entry<Integer, List<Integer>> entry : chordsByCommand.entrySet()) {
      String commandName = BrailleCommandNames.name(entry.getKey());
      if (commandName == null) {
        continue;
      }
      text.append(commandName).append(": ");
      List<Integer> chords = entry.getValue();
      for (int i = 0; i < chords.size(); i++) {
        if (i > 0) {
          text.append(", ");
        }
        text.append(BrailleChord.format(chords.get(i)));
      }
      text.append('\n');
    }
    return text.toString();
  }

  /** The result of reading a layout file: the layout, and what was wrong with the file. */
  public static final class ParseResult {
    public final CommandLayout layout;

    /** One line for each problem, such as "Line 4: unknown command FOO". At most twenty. */
    public final ImmutableList<String> errors;

    /** How many chords the layout binds. */
    public final int chordCount;

    private ParseResult(CommandLayout layout, ImmutableList<String> errors, int chordCount) {
      this.layout = layout;
      this.errors = errors;
      this.chordCount = chordCount;
    }
  }

  /**
   * Reads a layout file. Lines that can't be read are left out and described in {@link
   * ParseResult#errors}. Error descriptions are in English, like the file format.
   */
  public static ParseResult parse(String text) {
    List<String> errors = new ArrayList<>();
    if (text.length() > MAX_TEXT_LENGTH) {
      errors.add("The file is longer than " + MAX_TEXT_LENGTH + " characters.");
      return new ParseResult(empty(), ImmutableList.copyOf(errors), 0);
    }
    String name = "";
    LinkedHashMap<Integer, Integer> commands = new LinkedHashMap<>();
    String[] lines = text.split("\r?\n|\r", -1);
    for (int i = 0; i < lines.length; i++) {
      String line = lines[i].trim();
      if (line.isEmpty() || line.startsWith("#")) {
        continue;
      }
      int lineNumber = i + 1;
      int colon = line.indexOf(':');
      if (colon <= 0) {
        addError(errors, lineNumber, "expected a command, a colon and chords");
        continue;
      }
      String key = line.substring(0, colon).trim();
      String value = line.substring(colon + 1).trim();
      if (key.equalsIgnoreCase(NAME_KEY)) {
        name = cleanName(value);
        continue;
      }
      Integer command = BrailleCommandNames.code(key);
      if (command == null) {
        addError(errors, lineNumber, "unknown command " + key);
        continue;
      }
      if (!BrailleCommandNames.isBindable(command)) {
        addError(errors, lineNumber, key + " can't be run by a chord");
        continue;
      }
      if (value.isEmpty()) {
        addError(errors, lineNumber, "no chords for " + key);
        continue;
      }
      for (String chordText : value.split(",")) {
        int chord = BrailleChord.parse(chordText);
        if (chord == BrailleChord.NONE) {
          addError(errors, lineNumber, "not a chord: " + chordText.trim());
          continue;
        }
        // The later line wins, and moves the chord to its place in the order.
        commands.remove(chord);
        commands.put(chord, command);
      }
    }
    return new ParseResult(
        new CommandLayout(name, commands), ImmutableList.copyOf(errors), commands.size());
  }

  private static void addError(List<String> errors, int lineNumber, String message) {
    if (errors.size() < MAX_ERRORS) {
      errors.add("Line " + lineNumber + ": " + message);
    }
  }

  /** Keeps a layout name to one short line. */
  public static String cleanName(String name) {
    String clean = name.replaceAll("[\\p{Cntrl}]", " ").trim();
    return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH).trim() : clean;
  }
}
