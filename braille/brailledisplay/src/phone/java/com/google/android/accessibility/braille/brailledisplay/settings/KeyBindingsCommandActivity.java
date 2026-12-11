/*
 * Copyright (C) 2023 Google Inc.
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

package com.google.android.accessibility.braille.brailledisplay.settings;

import static com.google.android.accessibility.braille.brailledisplay.settings.KeyBindingsActivity.PROPERTY_KEY;
import static com.google.android.accessibility.braille.common.BrailleUserPreferences.BRAILLE_SHARED_PREFS_FILENAME;

import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import com.google.android.accessibility.braille.brailledisplay.BrailleDisplayLog;
import com.google.android.accessibility.braille.brailledisplay.R;
import com.google.android.accessibility.braille.brailledisplay.SupportedCommand;
import com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category;
import com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Subcategory;
import com.google.android.accessibility.braille.brailledisplay.controller.utils.BrailleKeyBindingUtils;
import com.google.android.accessibility.braille.brailledisplay.layout.BrailleChord;
import com.google.android.accessibility.braille.brailledisplay.layout.BrailleCommandNames;
import com.google.android.accessibility.braille.brailledisplay.layout.CommandLayout;
import com.google.android.accessibility.braille.brailledisplay.layout.CommandLayouts;
import com.google.android.accessibility.braille.brailledisplay.platform.Connectioneer;
import com.google.android.accessibility.braille.brailledisplay.platform.Connectioneer.AspectDisplayer;
import com.google.android.accessibility.braille.brltty.BrailleDisplayProperties;
import com.google.android.accessibility.braille.brltty.BrailleInputEvent;
import com.google.android.accessibility.braille.brltty.BrailleKeyBinding;
import com.google.android.accessibility.utils.PreferenceSettingsUtils;
import com.google.android.accessibility.utils.material.MaterialComponentUtils;
import com.google.android.accessibility.utils.preference.PreferencesActivity;
import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Shows the key bindings of one category of commands, for the connected braille display if there
 * is one. Choosing a command assigns it new keys or removes its keys, as on VoiceOver for iOS: the
 * chords come from the command layout (see {@link CommandLayouts}).
 */
public class KeyBindingsCommandActivity extends PreferencesActivity {
  private static final String TAG = "KeyBindingCommandActivity";
  public static final String TITLE_KEY = "title";
  public static final String TYPE_KEY = "type";

  @Override
  protected PreferenceFragmentCompat createPreferenceFragment() {
    return new KeyBindingsCommandFragment();
  }

  @Override
  protected String getFragmentTag() {
    return TAG;
  }

  /** Fragment that holds the braille elements preference. */
  public static class KeyBindingsCommandFragment extends PreferenceFragmentCompat {
    // Commands whose keys are fixed: auto scroll reads dots 1 and 4 itself while it runs.
    private static final ImmutableSet<Integer> FIXED_COMMANDS =
        ImmutableSet.of(
            BrailleInputEvent.CMD_INCREASE_AUTO_SCROLL_DURATION,
            BrailleInputEvent.CMD_DECREASE_AUTO_SCROLL_DURATION);

    private Category supportedCommandCategory;
    private Connectioneer connectioneer;
    private Preference descriptionPreference;
    @Nullable private BrailleDisplayProperties displayProperties;
    @Nullable private AlertDialog assignDialog;

    @Override
    public void onCreate(Bundle savedInstanceState) {
      super.onCreate(savedInstanceState);
      connectioneer = Connectioneer.getInstance(getContext());
    }

    @Override
    public void onResume() {
      super.onResume();
      connectioneer.aspectDisplayer.attach(displayerCallback);
      if (supportedCommandCategory != null) {
        // The layout may have changed on another screen.
        refresh(displayProperties);
      }
    }

    @Override
    public void onPause() {
      super.onPause();
      connectioneer.aspectDisplayer.detach(displayerCallback);
      if (assignDialog != null) {
        // Stops listening for keys too.
        assignDialog.dismiss();
      }
    }

    @Override
    public void onCreatePreferences(Bundle bundle, String rootKey) {
      getPreferenceManager().setSharedPreferencesName(BRAILLE_SHARED_PREFS_FILENAME);
      PreferenceSettingsUtils.addPreferencesFromResource(this, R.xml.key_bindings_command);
      Intent intent = getActivity().getIntent();
      if (intent.getExtras() == null) {
        return;
      }
      getActivity().setTitle(intent.getStringExtra(TITLE_KEY));
      supportedCommandCategory = (Category) intent.getSerializableExtra(TYPE_KEY);
      String description = supportedCommandCategory.getDescription(getResources());
      descriptionPreference =
          findPreference(getString(R.string.pref_key_bd_keybindings_editing_description));
      if (TextUtils.isEmpty(description)) {
        getPreferenceScreen().removePreference(descriptionPreference);
      } else {
        descriptionPreference.setSummary(description);
      }

      displayProperties = intent.getParcelableExtra(PROPERTY_KEY);
    }

    private void refresh(@Nullable BrailleDisplayProperties props) {
      displayProperties = props;
      // Clear all preference except category description to avoid duplicate preferences.
      for (int i = getPreferenceScreen().getPreferenceCount() - 1; i >= 0; i--) {
        Preference preference = getPreferenceScreen().getPreference(i);
        if (!Objects.equals(preference.getKey(), descriptionPreference.getKey())) {
          getPreferenceScreen().removePreference(preference);
        }
      }
      CommandLayout layout = CommandLayouts.current(getContext());
      // Sorted once for the whole screen rather than again for each command.
      ArrayList<BrailleKeyBinding> sortedBindings =
          props == null ? null : BrailleKeyBindingUtils.getSortedBindingsForDisplay(props);
      for (SupportedCommand supportedCommand :
          SupportedCommand.getAvailableSupportedCommands(getContext())) {
        if (!supportedCommand.getCategory().equals(supportedCommandCategory)) {
          continue;
        }
        boolean editable = isEditable(supportedCommand.getCommand());
        String keys =
            editable
                ? getEditableKeyDescription(supportedCommand, layout, props, sortedBindings)
                : getKeyDescription(supportedCommand, props, sortedBindings);
        if (TextUtils.isEmpty(keys)) {
          continue;
        }
        addPreference(
            getPreferenceScreen(),
            supportedCommand.getSubcategory(),
            createPreference(supportedCommand, keys, editable));
      }
    }

    private static boolean isEditable(int command) {
      return BrailleCommandNames.isBindable(command) && !FIXED_COMMANDS.contains(command);
    }

    private String getKeyDescription(
        SupportedCommand command,
        @Nullable BrailleDisplayProperties props,
        @Nullable ArrayList<BrailleKeyBinding> sortedBindings) {
      if (props == null || sortedBindings == null) {
        BrailleDisplayLog.v(TAG, "no property");
        // Use default KeyBindings when display properties is null.
        return command.getKeyDescription(getResources());
      } else {
        return getDisplayKeyDescription(command, props, sortedBindings);
      }
    }

    /**
     * Describes the display's own keys for a command, such as its panning keys. {@code
     * sortedBindings} are the display's bindings, as {@link
     * BrailleKeyBindingUtils#getSortedBindingsForDisplay} sorts them.
     */
    private String getDisplayKeyDescription(
        SupportedCommand command,
        BrailleDisplayProperties props,
        ArrayList<BrailleKeyBinding> sortedBindings) {
      BrailleKeyBinding binding =
          BrailleKeyBindingUtils.getBrailleKeyBindingForCommand(
              command.getCommand(), sortedBindings);
      if (binding == null) {
        // No supported binding for this display. That's normal.
        return "";
      }
      return BrailleKeyBindingUtils.getFriendlyKeyNamesForCommand(
          binding, props.getFriendlyKeyNames(), getContext());
    }

    /**
     * Describes the chords that run a command, and the display's own keys for it. A command with
     * neither is shown too, so that it can be given keys, unless it is for a key that this display
     * doesn't have.
     */
    private String getEditableKeyDescription(
        SupportedCommand command,
        CommandLayout layout,
        @Nullable BrailleDisplayProperties props,
        @Nullable ArrayList<BrailleKeyBinding> sortedBindings) {
      Resources resources = getResources();
      List<String> keys = new ArrayList<>();
      for (int chord : layout.chordsFor(command.getCommand())) {
        keys.add(
            command.getChordDescription(
                resources, BrailleChord.hasSpace(chord), BrailleChord.toCharacter(chord)));
      }
      if (props != null && sortedBindings != null) {
        String displayKeys = getDisplayKeyDescription(command, props, sortedBindings);
        if (!displayKeys.isEmpty()) {
          keys.add(displayKeys);
        }
      } else if (command.hasDisplayKey()) {
        keys.add(command.getKeyDescription(resources));
      }
      if (keys.isEmpty()) {
        return props != null && command.hasDisplayKey()
            ? ""
            : getString(R.string.bd_layout_no_keys);
      }
      String result = keys.get(0);
      for (int i = 1; i < keys.size(); i++) {
        result = getString(R.string.bd_layout_alternatives, result, keys.get(i));
      }
      return result;
    }

    private void addPreference(
        PreferenceScreen preferenceScreen, Subcategory subcategory, Preference preference) {
      if (subcategory == Subcategory.UNDEFINED) {
        preferenceScreen.addPreference(preference);
      } else {
        PreferenceCategory preferenceCategory =
            preferenceScreen.getPreferenceManager().findPreference(subcategory.name());
        if (preferenceCategory == null) {
          preferenceCategory = new PreferenceCategory(getContext());
          preferenceScreen.addPreference(preferenceCategory);
          preferenceCategory.setKey(subcategory.name());
          preferenceCategory.setTitle(subcategory.getTitle(getResources()));
        }
        preferenceCategory.addPreference(preference);
      }
    }

    private Preference createPreference(
        SupportedCommand command, CharSequence keyDescription, boolean editable) {
      String title =
          getResources()
              .getString(
                  R.string.bd_commands_description_template,
                  command.getCommandDescription(getResources()),
                  keyDescription);
      Preference preference = new Preference(getContext());
      preference.setKey(String.valueOf(command.getCommand()));
      preference.setPersistent(false);
      // In order to let title color to not change to gray, when the Preference is not
      // selectable.
      preference.setTitle(changeTextColor(title, R.color.settings_primary_text));
      preference.setSelectable(editable);
      if (editable) {
        preference.setOnPreferenceClickListener(
            p -> {
              showCommandDialog(command);
              return true;
            });
      }
      return preference;
    }

    /** Offers to assign new keys to a command, remove its keys, or give it the layout's keys. */
    private void showCommandDialog(SupportedCommand command) {
      Context context = getContext();
      int code = command.getCommand();
      String commandName = command.getCommandDescription(getResources());
      List<CharSequence> items = new ArrayList<>();
      List<Runnable> actions = new ArrayList<>();
      items.add(getString(R.string.bd_layout_assign));
      actions.add(() -> startAssigning(command));
      for (int chord : CommandLayouts.current(context).chordsFor(code)) {
        String keys = BrailleChord.describe(getResources(), chord);
        items.add(getString(R.string.bd_layout_remove_keys, keys));
        actions.add(
            () -> {
              CommandLayouts.unassign(context, chord);
              changed(code, getString(R.string.bd_layout_keys_removed, keys, commandName));
            });
      }
      if (CommandLayouts.isChanged(context, code)) {
        items.add(getString(R.string.bd_layout_reset_command));
        actions.add(
            () -> {
              CommandLayouts.resetCommand(context, code);
              changed(code, getString(R.string.bd_layout_command_reset, commandName));
            });
      }
      MaterialComponentUtils.alertDialogBuilder(context)
          .setTitle(commandName)
          .setItems(items.toArray(new CharSequence[0]), (dialog, which) -> actions.get(which).run())
          .setNegativeButton(android.R.string.cancel, null)
          .show();
    }

    /** Waits for the user to press keys on the braille display, and assigns them to a command. */
    private void startAssigning(SupportedCommand command) {
      AlertDialog dialog =
          MaterialComponentUtils.alertDialogBuilder(getContext())
              .setTitle(command.getCommandDescription(getResources()))
              .setMessage(R.string.bd_layout_press_keys)
              .setNegativeButton(android.R.string.cancel, null)
              .create();
      dialog.setOnDismissListener(
          d -> {
            CommandLayouts.setChordListener(null);
            if (assignDialog == d) {
              assignDialog = null;
            }
          });
      CommandLayouts.setChordListener(
          chord -> {
            dialog.dismiss();
            if (isAdded()) {
              onKeysPressed(command, chord);
            }
          });
      assignDialog = dialog;
      dialog.show();
    }

    private void onKeysPressed(SupportedCommand command, int chord) {
      Context context = getContext();
      int code = command.getCommand();
      String keys = BrailleChord.describe(getResources(), chord);
      String commandName = command.getCommandDescription(getResources());
      int other = CommandLayouts.current(context).commandFor(chord);
      if (other == code) {
        MaterialComponentUtils.alertDialogBuilder(context)
            .setMessage(getString(R.string.bd_layout_keys_already, keys, commandName))
            .setPositiveButton(android.R.string.ok, null)
            .show();
      } else if (other != BrailleInputEvent.CMD_NONE) {
        MaterialComponentUtils.alertDialogBuilder(context)
            .setMessage(
                getString(R.string.bd_layout_keys_in_use, keys, commandName(other), commandName))
            .setPositiveButton(
                R.string.bd_layout_use_keys, (d, which) -> assign(code, chord, keys, commandName))
            .setNegativeButton(android.R.string.cancel, null)
            .show();
      } else {
        assign(code, chord, keys, commandName);
      }
    }

    private void assign(int command, int chord, String keys, String commandName) {
      CommandLayouts.assign(getContext(), chord, command);
      changed(command, getString(R.string.bd_layout_keys_assigned, keys, commandName));
    }

    /** Shows the change, and keeps the changed command in view. */
    private void changed(int command, String message) {
      if (!isAdded()) {
        return;
      }
      refresh(displayProperties);
      scrollToPreference(String.valueOf(command));
      Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
    }

    /** Returns what a command is called, such as "Copy". */
    private String commandName(int command) {
      for (SupportedCommand supportedCommand : SupportedCommand.getAllCommands(getContext())) {
        if (supportedCommand.getCommand() == command) {
          return supportedCommand.getCommandDescription(getResources());
        }
      }
      String name = BrailleCommandNames.name(command);
      return name == null ? String.valueOf(command) : name;
    }

    private SpannableString changeTextColor(CharSequence text, int colorResId) {
      SpannableString spannableString = new SpannableString(text);
      spannableString.setSpan(
          new ForegroundColorSpan(
              getContext().getResources().getColor(colorResId, /* theme= */ null)),
          /* start= */ 0,
          text.length(),
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      return spannableString;
    }

    private final AspectDisplayer.Callback displayerCallback =
        new AspectDisplayer.Callback() {
          @Override
          public void onDisplayStarted(BrailleDisplayProperties brailleDisplayProperties) {
            refresh(brailleDisplayProperties);
          }

          @Override
          public void onDisplayStopped() {
            refresh(null);
          }
        };
  }
}
