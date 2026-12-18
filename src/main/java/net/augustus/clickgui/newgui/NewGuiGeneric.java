package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.settings.ActionSetting;
import net.augustus.settings.Setting;

/**
 * Fallback row for setting types that exist only in this project (graphs,
 * item filters, dynamic lists, noise layers, weapon filters, ...). It keeps the
 * Rise look (16px label on a 14px row); action settings run their action on
 * click, everything else can be edited in the classic GUI.
 */
public final class NewGuiGeneric extends NewGuiValue {

   private final ActionSetting actionSetting;

   public NewGuiGeneric(Setting setting) {
      super(setting);
      this.actionSetting = setting instanceof ActionSetting ? (ActionSetting)setting : null;
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      this.frameDelta();

      String label = this.setting.getDisplayName();
      if (this.actionSetting != null) {
         label = "Action: " + label;
      }

      CustomFontUtil font = NewGuiFonts.font(16);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), Math.min(alpha, 220)));
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (NewGuiRender.hover(this.x, this.y - 3.5, NewGuiContext.hitWidth(this.x), this.height, mouseX, mouseY)) {
         if (this.actionSetting != null && this.actionSetting.getAction() != null && button == 0) {
            try {
               this.actionSetting.getAction().run();
            } catch (Throwable ignored) {
            }
         }
         return true;
      }
      return false;
   }
}
