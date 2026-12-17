package net.augustus.clickgui.newgui;

import net.augustus.settings.ActionSetting;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.KeybindSetting;
import net.augustus.settings.ModeSetting;
import net.augustus.settings.MultiModeSetting;
import net.augustus.settings.RangeSetting;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.settings.TextInputSetting;

/**
 * Maps every setting type of this project onto its NewGUI renderer.
 * Types that exist only in this project (graphs, item filters, dynamic lists,
 * noise settings, ...) get the generic Rise styled row, per the task rule that
 * Rise-only classes without a counterpart must not be ported.
 */
public final class NewGuiValueFactory {

   private NewGuiValueFactory() {
   }

   public static NewGuiValue create(Setting setting) {
      // NOTE: no isVisible() gate here — components are built once per module
      // row while visibility of conditional settings (mode value groups, ...)
      // changes over time. Every renderer checks isVisible() again at draw
      // time, so hiding happens live without rebuilding the row.
      if (setting == null) {
         return null;
      }

      // order matters: ModeSetting extends StringValue, groups contain children
      if (setting instanceof SettingGroup) {
         return new NewGuiGroup((SettingGroup)setting);
      }
      if (setting instanceof BooleanValue) {
         return new NewGuiBoolean((BooleanValue)setting);
      }
      if (setting instanceof DoubleValue) {
         return new NewGuiNumber((DoubleValue)setting);
      }
      if (setting instanceof RangeSetting) {
         return new NewGuiRange((RangeSetting)setting);
      }
      if (setting instanceof ColorSetting) {
         return new NewGuiColor((ColorSetting)setting);
      }
      if (setting instanceof ModeSetting) {
         return new NewGuiMode((StringValue)setting);
      }
      if (setting instanceof StringValue) {
         return new NewGuiMode((StringValue)setting);
      }
      if (setting instanceof MultiModeSetting) {
         return new NewGuiMulti((MultiModeSetting)setting);
      }
      if (setting instanceof TextInputSetting) {
         return new NewGuiTextInput((TextInputSetting)setting);
      }
      if (setting instanceof KeybindSetting) {
         return new NewGuiKeybind((KeybindSetting)setting);
      }
      if (setting instanceof ActionSetting) {
         return new NewGuiGeneric((ActionSetting)setting);
      }

      return new NewGuiGeneric(setting);
   }
}
