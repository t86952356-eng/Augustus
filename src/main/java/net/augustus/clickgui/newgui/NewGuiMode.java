package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.settings.StringValue;

/**
 * Single choice setting row ("Label: Value"), matching Rise's
 * ModeValueComponent / ListValueComponent rendering. Left click selects the
 * next option, right click the previous one. Used for both ModeSetting and
 * plain StringValue (which is a combo box in this project).
 */
public final class NewGuiMode extends NewGuiValue {

   private final StringValue stringValue;

   public NewGuiMode(StringValue setting) {
      super(setting);
      this.stringValue = setting;
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      this.frameDelta();

      String label = this.setting.getDisplayName() + ":";
      String value = this.stringValue.getSelectedValue();
      if (value == null) {
         value = "";
      }

      CustomFontUtil font = NewGuiFonts.font(16);
      int textAlpha = Math.min(alpha, 220);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), textAlpha));
      font.drawString(
         value,
         x + font.getStringWidth(label) + 2.0,
         y,
         NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), textAlpha)
      );
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (this.hover(NewGuiContext.hitWidth(this.x), this.height)) {
         String[] options = this.stringValue.getOptions();
         if (options == null || options.length == 0) {
            return true;
         }

         int index = this.stringValue.getSelectedIndex();
         if (index < 0) {
            index = 0;
         }

         int next;
         if (button == 1) {
            next = index - 1 < 0 ? options.length - 1 : index - 1;
         } else if (button == 0) {
            next = index + 1 >= options.length ? 0 : index + 1;
         } else {
            return true;
         }

         this.stringValue.setSelectedValue(options[next]);
         return true;
      }
      return false;
   }
}
