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

import static com.google.android.accessibility.braille.common.BrailleUserPreferences.BRAILLE_SHARED_PREFS_FILENAME;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.annotation.RawRes;
import com.google.android.accessibility.braille.brailledisplay.BrailleDisplayLog;
import com.google.android.accessibility.braille.brailledisplay.R;
import com.google.android.accessibility.braille.brltty.BrailleInputEvent;
import com.google.android.accessibility.braille.common.BrailleUserPreferences;
import com.google.common.collect.ImmutableList;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The braille display command layouts: Google's, the Standard layout, and layout files the user
 * imported, each with the user's own changes to its chords. The chosen layout decides which chord
 * runs which command (see {@link CommandLayout}).
 *
 * <p>Everything is kept in the braille shared preferences, imported files included, so that it
 * goes with the rest of the settings when they are backed up.
 */
public final class CommandLayouts {
  private static final String TAG = "CommandLayouts";

  /** Google's layout, the default. */
  public static final String GOOGLE = "google";

  /** The Standard layout, like VoiceOver on iOS and braille notetakers. */
  public static final String STANDARD = "standard";

  /** How many layout files can be imported. */
  public static final int MAX_IMPORTED = 10;

  private static final String IMPORTED_PREFIX = "imported:";
  private static final String PREF_PREFIX = "bd_command_layout";
  private static final String PREF_LAYOUT = PREF_PREFIX;
  private static final String PREF_IMPORTED = PREF_PREFIX + "s_imported";
  private static final String PREF_CHANGES_PREFIX = PREF_PREFIX + "_changes_";
  private static final String NONE_NAME = "NONE";

  private static final Handler mainHandler = new Handler(Looper.getMainLooper());

  // Guards the cached layouts below, so that a layout read just before a change is never kept
  // after it.
  private static final Object lock = new Object();

  // The layout in use with the user's changes, or null when it has to be read again.
  @Nullable private static CommandLayout current;

  // The last base layout read, without the user's changes, and its id. Reading a built-in layout
  // parses a raw resource, so the settings screens shouldn't do it for every command they show.
  @Nullable private static String baseId;
  @Nullable private static CommandLayout baseLayout;

  // Counts the changes, so that a layout read while one is made isn't cached.
  private static int generation;

  @Nullable private static volatile ChordListener chordListener;
  private static boolean listening;

  // Kept in a field: shared preferences only hold their listeners weakly.
  private static final OnSharedPreferenceChangeListener PREFERENCE_LISTENER =
      (prefs, key) -> {
        if (key == null || key.startsWith(PREF_PREFIX)) {
          invalidate();
        }
      };

  private CommandLayouts() {}

  /** A layout the user can choose. */
  public static final class Choice {
    public final String id;
    public final String title;
    public final boolean imported;

    private Choice(String id, String title, boolean imported) {
      this.id = id;
      this.title = title;
      this.imported = imported;
    }
  }

  /** Receives the chords typed on the braille display while a key is being assigned. */
  public interface ChordListener {
    void onChord(int chord);
  }

  /** Returns the layout in use, with the user's changes. */
  public static CommandLayout current(Context context) {
    int readGeneration;
    synchronized (lock) {
      if (current != null) {
        return current;
      }
      readGeneration = generation;
    }
    Context appContext = context.getApplicationContext();
    String id = selectedId(appContext);
    CommandLayout layout = base(appContext, id).withChanges(readChanges(appContext, id));
    synchronized (lock) {
      // Keep it only if nothing changed while it was read.
      if (generation == readGeneration) {
        current = layout;
      }
    }
    return layout;
  }

  /** Returns the id of the chosen layout. */
  public static String selectedId(Context context) {
    String id = prefs(context).getString(PREF_LAYOUT, GOOGLE);
    if (id.startsWith(IMPORTED_PREFIX) && !readImported(context).containsKey(nameOf(id))) {
      return GOOGLE;
    }
    return id.equals(STANDARD) || id.startsWith(IMPORTED_PREFIX) ? id : GOOGLE;
  }

  /** Chooses a layout. */
  public static void select(Context context, String id) {
    prefs(context).edit().putString(PREF_LAYOUT, id).apply();
    invalidate();
  }

  /** Returns the layouts the user can choose: the built-in ones, then the imported ones. */
  public static ImmutableList<Choice> choices(Context context) {
    ImmutableList.Builder<Choice> choices = ImmutableList.builder();
    choices.add(new Choice(GOOGLE, context.getString(R.string.bd_layout_google), false));
    choices.add(new Choice(STANDARD, context.getString(R.string.bd_layout_standard), false));
    List<String> names = new ArrayList<>(readImported(context).keySet());
    Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
    for (String name : names) {
      choices.add(new Choice(IMPORTED_PREFIX + name, name, true));
    }
    return choices.build();
  }

  /** Returns the title of a layout, as {@link #choices} gives it. */
  public static String title(Context context, String id) {
    for (Choice choice : choices(context)) {
      if (choice.id.equals(id)) {
        return choice.title;
      }
    }
    return context.getString(R.string.bd_layout_google);
  }

  /** Returns whether a layout is an imported file, which the user can delete. */
  public static boolean isImported(String id) {
    return id.startsWith(IMPORTED_PREFIX);
  }

  /** Returns whether a layout file has been imported under this name. */
  public static boolean hasImported(Context context, String name) {
    return readImported(context).containsKey(CommandLayout.cleanName(name));
  }

  /**
   * Saves an imported layout file under a name, replacing a file of the same name, and returns
   * its id. Returns null when {@link #MAX_IMPORTED} files are already imported.
   */
  @Nullable
  public static String saveImported(Context context, String name, String text) {
    String cleanName = CommandLayout.cleanName(name);
    Map<String, String> imported = readImported(context);
    if (!imported.containsKey(cleanName) && imported.size() >= MAX_IMPORTED) {
      return null;
    }
    imported.put(cleanName, text);
    writeImported(context, imported);
    String id = IMPORTED_PREFIX + cleanName;
    // A new file starts without changes.
    prefs(context).edit().remove(PREF_CHANGES_PREFIX + id).apply();
    return id;
  }

  /** Deletes an imported layout, and chooses Google's layout if it was in use. */
  public static void deleteImported(Context context, String id) {
    Map<String, String> imported = readImported(context);
    imported.remove(nameOf(id));
    writeImported(context, imported);
    SharedPreferences.Editor editor = prefs(context).edit().remove(PREF_CHANGES_PREFIX + id);
    if (id.equals(prefs(context).getString(PREF_LAYOUT, GOOGLE))) {
      editor.remove(PREF_LAYOUT);
    }
    editor.apply();
    invalidate();
  }

  /** Writes the layout in use, with the user's changes, as a layout file. */
  public static String exportText(Context context) {
    String id = selectedId(context);
    return current(context)
        .toText(title(context, id), context.getString(R.string.bd_layout_file_comment));
  }

  /** Makes a chord run a command in the chosen layout, taking it from any other command. */
  public static void assign(Context context, int chord, int command) {
    changeChord(context, chord, command);
  }

  /** Makes a chord run nothing in the chosen layout. */
  public static void unassign(Context context, int chord) {
    changeChord(context, chord, BrailleInputEvent.CMD_NONE);
  }

  /** Gives a command back the chords the chosen layout gives it, and drops the others. */
  public static void resetCommand(Context context, int command) {
    String id = selectedId(context);
    CommandLayout base = base(context, id);
    Map<Integer, Integer> changes = readChanges(context, id);
    for (Iterator<Map.Entry<Integer, Integer>> it = changes.entrySet().iterator(); it.hasNext(); ) {
      Map.Entry<Integer, Integer> change = it.next();
      if (change.getValue() == command || base.commandFor(change.getKey()) == command) {
        it.remove();
      }
    }
    writeChanges(context, id, changes);
  }

  /** Drops all the user's changes to the chosen layout. */
  public static void resetAll(Context context) {
    prefs(context).edit().remove(PREF_CHANGES_PREFIX + selectedId(context)).apply();
    invalidate();
  }

  /** Returns whether the user changed the chords of a command in the chosen layout. */
  public static boolean isChanged(Context context, int command) {
    String id = selectedId(context);
    CommandLayout base = base(context, id);
    for (Map.Entry<Integer, Integer> change : readChanges(context, id).entrySet()) {
      if (change.getValue() == command || base.commandFor(change.getKey()) == command) {
        return true;
      }
    }
    return false;
  }

  /** Returns whether the user changed the chosen layout at all. */
  public static boolean hasChanges(Context context) {
    return !readChanges(context, selectedId(context)).isEmpty();
  }

  /**
   * Sends the chords typed on the braille display to a listener instead of running them, or stops
   * when the listener is null. The listener is called on the main thread.
   */
  public static void setChordListener(@Nullable ChordListener listener) {
    chordListener = listener;
  }

  /**
   * Offers a typed chord to the listener set with {@link #setChordListener}. Returns true when
   * there is a listener: then the chord must not run or type anything.
   */
  public static boolean offerChord(int chord) {
    ChordListener listener = chordListener;
    if (listener == null) {
      return false;
    }
    if (BrailleChord.isBindable(chord)) {
      mainHandler.post(
          () -> {
            if (chordListener == listener) {
              listener.onChord(chord);
            }
          });
    }
    return true;
  }

  private static void changeChord(Context context, int chord, int command) {
    String id = selectedId(context);
    Map<Integer, Integer> changes = readChanges(context, id);
    if (base(context, id).commandFor(chord) == command) {
      // The layout already does this.
      changes.remove(chord);
    } else {
      changes.put(chord, command);
    }
    writeChanges(context, id, changes);
  }

  /** Returns a layout without the user's changes, from the cache when it was read before. */
  private static CommandLayout base(Context context, String id) {
    int readGeneration;
    synchronized (lock) {
      if (baseLayout != null && id.equals(baseId)) {
        return baseLayout;
      }
      readGeneration = generation;
    }
    startListening(context.getApplicationContext());
    CommandLayout layout = readBase(context, id);
    synchronized (lock) {
      if (generation == readGeneration) {
        baseId = id;
        baseLayout = layout;
      }
    }
    return layout;
  }

  private static CommandLayout readBase(Context context, String id) {
    if (id.equals(STANDARD)) {
      return readRaw(context.getResources(), R.raw.bd_layout_standard);
    }
    if (id.startsWith(IMPORTED_PREFIX)) {
      String text = readImported(context).get(nameOf(id));
      if (text != null) {
        return CommandLayout.parse(text).layout;
      }
    }
    return readRaw(context.getResources(), R.raw.bd_layout_google);
  }

  /** Forgets the cached layouts, after the layout settings change. */
  private static void invalidate() {
    synchronized (lock) {
      generation++;
      current = null;
      baseId = null;
      baseLayout = null;
    }
  }

  private static CommandLayout readRaw(Resources resources, @RawRes int resId) {
    try (InputStream in = resources.openRawResource(resId)) {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      byte[] buffer = new byte[4096];
      int count;
      while ((count = in.read(buffer)) != -1) {
        bytes.write(buffer, 0, count);
      }
      return CommandLayout.parse(bytes.toString(StandardCharsets.UTF_8.name())).layout;
    } catch (IOException | Resources.NotFoundException e) {
      BrailleDisplayLog.e(TAG, "Can't read a built-in layout: " + e);
      return CommandLayout.empty();
    }
  }

  private static String nameOf(String id) {
    return id.substring(IMPORTED_PREFIX.length());
  }

  private static Map<String, String> readImported(Context context) {
    Map<String, String> imported = new LinkedHashMap<>();
    String json = prefs(context).getString(PREF_IMPORTED, null);
    if (json == null) {
      return imported;
    }
    try {
      JSONObject object = new JSONObject(json);
      for (Iterator<String> names = object.keys(); names.hasNext(); ) {
        String name = names.next();
        imported.put(name, object.getString(name));
      }
    } catch (JSONException e) {
      BrailleDisplayLog.e(TAG, "Can't read the imported layouts: " + e);
    }
    return imported;
  }

  private static void writeImported(Context context, Map<String, String> imported) {
    prefs(context).edit().putString(PREF_IMPORTED, new JSONObject(imported).toString()).apply();
    invalidate();
  }

  // Chords to commands, with CMD_NONE for chords that run nothing.
  private static Map<Integer, Integer> readChanges(Context context, String id) {
    Map<Integer, Integer> changes = new LinkedHashMap<>();
    String json = prefs(context).getString(PREF_CHANGES_PREFIX + id, null);
    if (json == null) {
      return changes;
    }
    try {
      JSONObject object = new JSONObject(json);
      for (Iterator<String> chords = object.keys(); chords.hasNext(); ) {
        String chordText = chords.next();
        int chord = BrailleChord.parse(chordText);
        String name = object.getString(chordText);
        Integer command =
            name.equals(NONE_NAME)
                ? Integer.valueOf(BrailleInputEvent.CMD_NONE)
                : BrailleCommandNames.code(name);
        if (chord != BrailleChord.NONE
            && command != null
            && (command == BrailleInputEvent.CMD_NONE || BrailleCommandNames.isBindable(command))) {
          changes.put(chord, command);
        }
      }
    } catch (JSONException e) {
      BrailleDisplayLog.e(TAG, "Can't read the layout changes: " + e);
    }
    return changes;
  }

  private static void writeChanges(Context context, String id, Map<Integer, Integer> changes) {
    SharedPreferences.Editor editor = prefs(context).edit();
    if (changes.isEmpty()) {
      editor.remove(PREF_CHANGES_PREFIX + id);
    } else {
      JSONObject object = new JSONObject();
      try {
        for (Map.Entry<Integer, Integer> change : changes.entrySet()) {
          String name =
              change.getValue() == BrailleInputEvent.CMD_NONE
                  ? NONE_NAME
                  : BrailleCommandNames.name(change.getValue());
          if (name != null) {
            object.put(BrailleChord.format(change.getKey()), name);
          }
        }
      } catch (JSONException e) {
        // Only happens for a null name, which is skipped above.
      }
      editor.putString(PREF_CHANGES_PREFIX + id, object.toString());
    }
    editor.apply();
    invalidate();
  }

  private static synchronized void startListening(Context appContext) {
    if (!listening) {
      prefs(appContext).registerOnSharedPreferenceChangeListener(PREFERENCE_LISTENER);
      listening = true;
    }
  }

  private static SharedPreferences prefs(Context context) {
    return BrailleUserPreferences.getSharedPreferences(context, BRAILLE_SHARED_PREFS_FILENAME);
  }
}
