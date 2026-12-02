/*
 * Copyright (C) 2012 Google Inc.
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

import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.BASIC;
import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.BRAILLE_SETTINGS;
import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.EDITING;
import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.NAVIGATION;
import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.SYSTEM_ACTIONS;
import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.TALKBACK_FEATURES;
import static com.google.android.accessibility.braille.brailledisplay.SupportedCommand.Category.WEB_NAVIGATION;
import static com.google.android.accessibility.braille.common.BrailleUserPreferences.BRAILLE_SHARED_PREFS_FILENAME;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.MenuItem;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import com.google.android.accessibility.braille.brailledisplay.FeatureFlagReader;
import com.google.android.accessibility.braille.brailledisplay.R;
import com.google.android.accessibility.braille.brailledisplay.SupportedCommand;
import com.google.android.accessibility.braille.brailledisplay.controller.utils.BrailleKeyBindingUtils;
import com.google.android.accessibility.braille.brailledisplay.layout.BrailleCommandNames;
import com.google.android.accessibility.braille.brailledisplay.layout.CommandLayout;
import com.google.android.accessibility.braille.brailledisplay.layout.CommandLayouts;
import com.google.android.accessibility.braille.brltty.BrailleDisplayProperties;
import com.google.android.accessibility.braille.brltty.BrailleKeyBinding;
import com.google.android.accessibility.utils.PreferenceSettingsUtils;
import com.google.android.accessibility.utils.material.MaterialComponentUtils;
import com.google.android.accessibility.utils.preference.PreferencesActivity;
import com.google.common.collect.ImmutableList;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;

/** Shows the category of key bindings for the currently connected Braille display. */
public class KeyBindingsActivity extends PreferencesActivity {
  public static final String PROPERTY_KEY = "property_key";
  private static final String TAG = "KeyBindingsActivity";

  @Override
  protected PreferenceFragmentCompat createPreferenceFragment() {
    return new KeyBindingsFragment();
  }

  @Override
  protected String getFragmentTag() {
    return TAG;
  }

  /** Fragment that holds the key binding preference. */
  public static class KeyBindingsFragment extends PreferenceFragmentCompat {
    private static final String TEXT_TYPE = "text/plain";

    private final ActivityResultLauncher<String[]> importLauncher =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importLayout);
    private final ActivityResultLauncher<String> exportLauncher =
        registerForActivityResult(
            new ActivityResultContracts.CreateDocument(TEXT_TYPE), this::exportLayout);
    private Preference layoutPreference;
    private Preference deletePreference;
    private Preference resetPreference;

    @Override
    public void onResume() {
      super.onResume();
      updateLayoutPreferences();
    }

    @Override
    public void onCreatePreferences(Bundle bundle, String rootKey) {
      getPreferenceManager().setSharedPreferencesName(BRAILLE_SHARED_PREFS_FILENAME);
      PreferenceSettingsUtils.addPreferencesFromResource(this, R.xml.key_bindings);
      BrailleDisplayProperties props = getActivity().getIntent().getParcelableExtra(PROPERTY_KEY);
      for (Map.Entry<SupportedCommand.Category, Integer> entry : createCategoryMap().entrySet()) {
        if (!FeatureFlagReader.useBrowseMode(getContext()) && entry.getKey() == WEB_NAVIGATION) {
          getPreferenceScreen().removePreferenceRecursively(getString(entry.getValue()));
          continue;
        }
        if (props == null) {
          setPreferenceClickListener(entry.getKey(), entry.getValue());
        } else {
          if (isCategoryCommandSupported(props, entry.getKey())) {
            setPreferenceClickListener(entry.getKey(), entry.getValue());
          } else {
            getPreferenceScreen().removePreferenceRecursively(getString(entry.getValue()));
          }
        }
      }
      addLayoutPreferences();
    }

    /** Adds the settings of the command layout, which decides which chord runs which command. */
    private void addLayoutPreferences() {
      PreferenceCategory category = new PreferenceCategory(getContext());
      category.setTitle(R.string.bd_layout_category);
      getPreferenceScreen().addPreference(category);
      Preference hint = new Preference(getContext());
      hint.setSummary(R.string.bd_layout_hint);
      hint.setSelectable(false);
      hint.setPersistent(false);
      category.addPreference(hint);
      layoutPreference =
          actionPreference(category, R.string.bd_layout_title, 0, this::chooseLayout);
      actionPreference(
          category,
          R.string.bd_layout_import,
          R.string.bd_layout_import_summary,
          () -> importLauncher.launch(new String[] {TEXT_TYPE, "*/*"}));
      actionPreference(
          category,
          R.string.bd_layout_export,
          R.string.bd_layout_export_summary,
          () -> exportLauncher.launch(exportFileName()));
      resetPreference =
          actionPreference(
              category, R.string.bd_layout_reset, R.string.bd_layout_reset_summary, this::reset);
      deletePreference = actionPreference(category, R.string.bd_layout_delete, 0, this::delete);
      updateLayoutPreferences();
    }

    private Preference actionPreference(
        PreferenceCategory category,
        @StringRes int title,
        @StringRes int summary,
        Runnable action) {
      Preference preference = new Preference(getContext());
      preference.setPersistent(false);
      preference.setTitle(title);
      if (summary != 0) {
        preference.setSummary(summary);
      }
      preference.setOnPreferenceClickListener(
          p -> {
            action.run();
            return true;
          });
      category.addPreference(preference);
      return preference;
    }

    private void updateLayoutPreferences() {
      if (layoutPreference == null) {
        return;
      }
      Context context = getContext();
      String id = CommandLayouts.selectedId(context);
      String title = CommandLayouts.title(context, id);
      layoutPreference.setSummary(
          CommandLayouts.hasChanges(context)
              ? getString(R.string.bd_layout_changed_summary, title)
              : title);
      resetPreference.setVisible(CommandLayouts.hasChanges(context));
      deletePreference.setVisible(CommandLayouts.isImported(id));
    }

    private void chooseLayout() {
      Context context = getContext();
      ImmutableList<CommandLayouts.Choice> choices = CommandLayouts.choices(context);
      String selected = CommandLayouts.selectedId(context);
      CharSequence[] titles = new CharSequence[choices.size()];
      int checked = 0;
      for (int i = 0; i < choices.size(); i++) {
        titles[i] = choices.get(i).title;
        if (choices.get(i).id.equals(selected)) {
          checked = i;
        }
      }
      MaterialComponentUtils.alertDialogBuilder(context)
          .setTitle(R.string.bd_layout_title)
          .setSingleChoiceItems(
              titles,
              checked,
              (dialog, which) -> {
                CommandLayouts.select(context, choices.get(which).id);
                updateLayoutPreferences();
                dialog.dismiss();
              })
          .setNegativeButton(android.R.string.cancel, null)
          .show();
    }

    private void reset() {
      Context context = getContext();
      String title = CommandLayouts.title(context, CommandLayouts.selectedId(context));
      MaterialComponentUtils.alertDialogBuilder(context)
          .setMessage(getString(R.string.bd_layout_reset_confirm, title))
          .setPositiveButton(
              R.string.bd_layout_reset,
              (dialog, which) -> {
                CommandLayouts.resetAll(context);
                updateLayoutPreferences();
              })
          .setNegativeButton(android.R.string.cancel, null)
          .show();
    }

    private void delete() {
      Context context = getContext();
      String id = CommandLayouts.selectedId(context);
      if (!CommandLayouts.isImported(id)) {
        return;
      }
      MaterialComponentUtils.alertDialogBuilder(context)
          .setMessage(
              getString(R.string.bd_layout_delete_confirm, CommandLayouts.title(context, id)))
          .setPositiveButton(
              R.string.bd_layout_delete,
              (dialog, which) -> {
                CommandLayouts.deleteImported(context, id);
                updateLayoutPreferences();
              })
          .setNegativeButton(android.R.string.cancel, null)
          .show();
    }

    private String exportFileName() {
      Context context = getContext();
      String title = CommandLayouts.title(context, CommandLayouts.selectedId(context));
      // Keep the name to characters that every file system allows.
      String name = title.replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
      return (name.isEmpty() ? getString(R.string.bd_layout_unnamed) : name) + ".txt";
    }

    private void exportLayout(@Nullable Uri uri) {
      if (uri == null || !isAdded()) {
        return;
      }
      Context context = getContext();
      byte[] text = CommandLayouts.exportText(context).getBytes(StandardCharsets.UTF_8);
      boolean written;
      try (OutputStream out = context.getContentResolver().openOutputStream(uri)) {
        if (out != null) {
          out.write(text);
        }
        written = out != null;
      } catch (IOException | SecurityException e) {
        written = false;
      }
      Toast.makeText(
              context,
              written ? R.string.bd_layout_export_done : R.string.bd_layout_export_failed,
              Toast.LENGTH_SHORT)
          .show();
    }

    private void importLayout(@Nullable Uri uri) {
      if (uri == null || !isAdded()) {
        return;
      }
      Context context = getContext();
      String text = readText(context, uri);
      if (text == null) {
        showMessage(null, getString(R.string.bd_layout_import_failed));
        return;
      }
      CommandLayout.ParseResult result = CommandLayout.parse(text);
      if (result.chordCount == 0) {
        showMessage(
            null, withErrors(getString(R.string.bd_layout_import_empty), result.errors));
        return;
      }
      String name = result.layout.getName();
      if (name.isEmpty()) {
        name = CommandLayout.cleanName(fileName(context, uri));
      }
      if (name.isEmpty()) {
        name = getString(R.string.bd_layout_unnamed);
      }
      String id = CommandLayouts.saveImported(context, name, text);
      if (id == null) {
        showMessage(
            null,
            getString(R.string.bd_layout_import_too_many, CommandLayouts.MAX_IMPORTED));
        return;
      }
      CommandLayouts.select(context, id);
      updateLayoutPreferences();
      // A dialog rather than a toast, so that a screen reader user hears all of it.
      showMessage(
          getString(R.string.bd_layout_imported, CommandLayouts.title(context, id)),
          withErrors(getString(R.string.bd_layout_imported_in_use), result.errors));
    }

    private String withErrors(String message, ImmutableList<String> errors) {
      if (errors.isEmpty()) {
        return message;
      }
      return message
          + "\n\n"
          + getString(R.string.bd_layout_imported_skipped)
          + "\n"
          + TextUtils.join("\n", errors);
    }

    private void showMessage(@Nullable String title, String message) {
      MaterialComponentUtils.alertDialogBuilder(getContext())
          .setTitle(title)
          .setMessage(message)
          .setPositiveButton(android.R.string.ok, null)
          .show();
    }

    /** Reads a layout file, or returns null if it can't be read or is too long. */
    @Nullable
    private static String readText(Context context, Uri uri) {
      // UTF-8 takes up to 4 bytes a character.
      int maxBytes = CommandLayout.MAX_TEXT_LENGTH * 4;
      try (InputStream in = context.getContentResolver().openInputStream(uri)) {
        if (in == null) {
          return null;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) != -1) {
          bytes.write(buffer, 0, count);
          if (bytes.size() > maxBytes) {
            return null;
          }
        }
        String text = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        return text.length() > CommandLayout.MAX_TEXT_LENGTH ? null : text;
      } catch (IOException | SecurityException e) {
        return null;
      }
    }

    /** Returns a file's name without its extension, or an empty string. */
    private static String fileName(Context context, Uri uri) {
      String name = null;
      try (Cursor cursor =
          context
              .getContentResolver()
              .query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
        if (cursor != null && cursor.moveToFirst()) {
          name = cursor.getString(0);
        }
      } catch (RuntimeException e) {
        // Some providers don't give names.
      }
      if (name == null) {
        return "";
      }
      int dot = name.lastIndexOf('.');
      return dot > 0 ? name.substring(0, dot) : name;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
      switch (item.getItemId()) {
        case android.R.id.home -> {
          Intent intent = new Intent(getContext(), BrailleDisplaySettingsActivity.class);
          intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
          startActivity(intent);
          return true;
        }
        default -> {
          return super.onOptionsItemSelected(item);
        }
      }
    }

    private void setPreferenceClickListener(SupportedCommand.Category category, int keyId) {
      BrailleDisplayProperties displayProperties =
          getActivity().getIntent().getParcelableExtra(PROPERTY_KEY);
      Preference preference = findPreference(getString(keyId));
      Intent intent = new Intent(getContext(), KeyBindingsCommandActivity.class);
      intent.putExtra(KeyBindingsCommandActivity.TITLE_KEY, preference.getTitle());
      intent.putExtra(KeyBindingsCommandActivity.TYPE_KEY, category);
      intent.putExtra(PROPERTY_KEY, displayProperties);
      preference.setIntent(intent);
    }

    private boolean isCategoryCommandSupported(
        BrailleDisplayProperties displayProperties, SupportedCommand.Category category) {
      ArrayList<BrailleKeyBinding> sortedBindings =
          BrailleKeyBindingUtils.getSortedBindingsForDisplay(displayProperties);
      // A command that chords can run is shown on any display, so that it can be given keys.
      return SupportedCommand.getAvailableSupportedCommands(getContext()).stream()
          .filter(supportedCommand -> supportedCommand.getCategory().equals(category))
          .anyMatch(
              supportedCommand ->
                  (BrailleCommandNames.isBindable(supportedCommand.getCommand())
                          && !supportedCommand.hasDisplayKey())
                      || BrailleKeyBindingUtils.getBrailleKeyBindingForCommand(
                              supportedCommand.getCommand(), sortedBindings)
                          != null);
    }

    private Map<SupportedCommand.Category, Integer> createCategoryMap() {
      Map<SupportedCommand.Category, Integer> categoryMap =
          new EnumMap<>(SupportedCommand.Category.class);
      categoryMap.put(BASIC, R.string.pref_key_bd_keybindings_basic);
      categoryMap.put(NAVIGATION, R.string.pref_key_bd_keybindings_navigation);
      categoryMap.put(SYSTEM_ACTIONS, R.string.pref_key_bd_keybindings_system_actions);
      categoryMap.put(TALKBACK_FEATURES, R.string.pref_key_bd_keybindings_talkback_features);
      categoryMap.put(BRAILLE_SETTINGS, R.string.pref_key_bd_keybindings_braille_settings);
      categoryMap.put(EDITING, R.string.pref_key_bd_keybindings_editing);
      categoryMap.put(WEB_NAVIGATION, R.string.pref_key_bd_keybindings_web_navigation);
      return categoryMap;
    }
  }
}
