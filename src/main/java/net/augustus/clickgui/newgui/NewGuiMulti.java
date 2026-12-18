package net.augustus.clickgui.newgui;

import java.util.List;
import net.augustus.font.CustomFontUtil;
import net.augustus.modules.modes.AbstractSubMode;
import net.augustus.render.RenderUtil;
import net.augustus.settings.MultiModeSetting;

/**
 * Multi choice setting: a label line followed by one boolean-style dot row per
 * option (same dot rendering as Rise's BooleanValueComponent). This project has
 * no Rise equivalent for multi-select, so the closest Rise visual (the boolean
 * row) is reused for every option.
 */
public final class NewGuiMulti extends NewGuiValue {

   private final MultiModeSetting multiModeSetting;

   public NewGuiMulti(MultiModeSetting setting) {
      super(setting);
      this.multiModeSetting = setting;
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      long elapsed = this.frameDelta();

      CustomFontUtil font = NewGuiFonts.font(16);
      String label = this.setting.getDisplayName() + ":";
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), Math.min(alpha, 220)));

      List subModes = this.multiModeSetting.getSubModes();
      boolean[] states = this.multiModeSetting.getEnabledStates();
      double rowY = y + 14.0;
      for (int i = 0; i < subModes.size(); i++) {
         AbstractSubMode subMode = (AbstractSubMode)subModes.get(i);
         boolean enabled = states != null && i < states.length && states[i];
         double dotCenterX = x + 10.0 + font.getStringWidth(subMode.getName()) + 8.0;
         double dotCenterY = rowY + 2.5;

         font.drawString(subMode.getName(), x + 10.0, rowY, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), Math.min(alpha, 220)));

         RenderUtil.drawRoundedRect(
            (float)(dotCenterX - 2.5),
            (float)(dotCenterY - 2.5),
            (float)(dotCenterX + 2.5),
            (float)(dotCenterY + 2.5),
            2.5F,
            1,
            NewGuiColors.BACKGROUND.rgbWithAlpha(alpha)
         );

         double dotSize = enabled ? 5.0 : Math.max(0.0, 5.0 - (double)elapsed / 20.0);
         if (enabled || dotSize > 0.0) {
            double size = enabled ? 5.0 : dotSize;
            if (size > 0.0) {
               RenderUtil.drawRoundedRect(
                  (float)(dotCenterX - size / 2.0),
                  (float)(dotCenterY - size / 2.0),
                  (float)(dotCenterX + size / 2.0),
                  (float)(dotCenterY + size / 2.0),
                  (float)(size / 2.0),
                  1,
                  NewGuiColors.withAlpha(NewGuiContext.accent, alpha)
               );
            }
         }
         rowY += 14.0;
      }

      this.height = 14.0 + 14.0 * (double)subModes.size();
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return false;
      }

      List subModes = this.multiModeSetting.getSubModes();
      boolean[] states = this.multiModeSetting.getEnabledStates();
      double rowY = this.y + 14.0;
      CustomFontUtil font = NewGuiFonts.font(16);
      for (int i = 0; i < subModes.size(); i++) {
         AbstractSubMode subMode = (AbstractSubMode)subModes.get(i);
         double rowWidth = 10.0 + font.getStringWidth(subMode.getName()) + 16.0;
         if (NewGuiRender.hover(this.x + 10.0, rowY - 3.5, rowWidth, 14.0, mouseX, mouseY)) {
            // Same path as MultiModeSetting.mouseClicked: flip the enabled
            // state array (which the dots render from), push the state into
            // the sub mode only while the owning module is toggled, and fire
            // the value-change notifications so config/UI stay in sync.
            boolean flag = !states[i];
            states[i] = flag;
            net.augustus.modules.Module owner = this.multiModeSetting.getParentModule();
            if (owner != null && owner.isToggled()) {
               subMode.setEnabled(flag);
            }
            this.multiModeSetting.notifyValueChanged();
            this.multiModeSetting.notifyUserChanged();
            return true;
         }
         rowY += 14.0;
      }

      if (this.hover(NewGuiContext.hitWidth(this.x), 14.0)) {
         return true;
      }
      return false;
   }
}
