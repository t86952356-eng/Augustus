package net.augustus.clickgui.newgui;

import net.augustus.settings.BooleanValue;

/**
 * Boolean setting row, exact replica of Rise's BooleanValueComponent:
 * 16px label followed by a 5x5 background dot that grows an accent colored
 * 5px dot inside when enabled (grow speed: +1 unit per 20ms).
 */
public final class NewGuiBoolean extends NewGuiValue {

   private final BooleanValue booleanValue;
   private double dotSize;

   public NewGuiBoolean(BooleanValue setting) {
      super(setting);
      this.booleanValue = setting;
      this.dotSize = setting.getValue() ? 5.0 : 0.0;
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      long elapsed = this.frameDelta();

      String label = this.setting.getDisplayName();
      net.augustus.font.CustomFontUtil font = NewGuiFonts.font(16);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), alpha));

      double dotCenterX = x + font.getStringWidth(label) + 3.0 + 5.0;
      double dotCenterY = y + 2.5;
      if (this.booleanValue.getValue()) {
         this.dotSize = Math.min(5.0, this.dotSize + (double)elapsed / 20.0);
      } else {
         this.dotSize = Math.max(0.0, this.dotSize - (double)elapsed / 20.0);
      }

      net.augustus.render.RenderUtil.drawRoundedRect(
         (float)(dotCenterX - 2.5),
         (float)(dotCenterY - 2.5),
         (float)(dotCenterX + 2.5),
         (float)(dotCenterY + 2.5),
         2.5F,
         1,
         NewGuiColors.BACKGROUND.rgbWithAlpha(alpha)
      );

      if (this.dotSize > 0.0) {
         net.augustus.render.RenderUtil.drawRoundedRect(
            (float)(dotCenterX - this.dotSize / 2.0),
            (float)(dotCenterY - this.dotSize / 2.0),
            (float)(dotCenterX + this.dotSize / 2.0),
            (float)(dotCenterY + this.dotSize / 2.0),
            (float)(this.dotSize / 2.0),
            1,
            NewGuiColors.withAlpha(NewGuiContext.accent, alpha)
         );
      }
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (this.hover(NewGuiContext.hitWidth(this.x), this.height)) {
         this.booleanValue.setValue(!this.booleanValue.getValue());
         return true;
      }
      return false;
   }
}
