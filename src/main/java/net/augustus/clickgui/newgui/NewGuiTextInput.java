package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.settings.TextInputSetting;

/**
 * Free text setting rendered like Rise's StringValueComponent: 16px label with
 * the editable text box on the second line (row height 28, field width 230.5,
 * exactly like Rise).
 */
public final class NewGuiTextInput extends NewGuiValue {

   private final TextInputSetting textInputSetting;
   private final NewGuiTextBox textBox;

   public NewGuiTextInput(TextInputSetting setting) {
      super(setting);
      this.textInputSetting = setting;
      this.height = 28.0;
      this.textBox = new NewGuiTextBox("", 230.5F);
      this.textBox.setText(setting.getValue());
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      this.frameDelta();

      String label = this.setting.getDisplayName();
      CustomFontUtil font = NewGuiFonts.font(16);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), Math.min(alpha, 220)));

      double fieldY = y + 14.0;
      this.textBox.setPosition(x, fieldY);
      this.textBox.setWidth(230.5F);
      this.textBox.setColor(NewGuiColors.withAlpha(NewGuiColors.TEXT.getRgb(), alpha));
      if (!this.textBox.isSelected()) {
         this.textBox.setText(this.textInputSetting.getValue());
      }
      this.textBox.draw(alpha);

      // subtle underline like the rest of the Rise fields
      net.augustus.render.RenderUtil.drawRoundedRect(
         (float)x,
         (float)(fieldY + 12.0),
         (float)(x + 230.5),
         (float)(fieldY + 13.0),
         0.5F,
         1,
         NewGuiColors.BACKGROUND.rgbWithAlpha(alpha)
      );
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (this.textBox.click(mouseX, mouseY)) {
         return true;
      }
      return this.hover(NewGuiContext.hitWidth(this.x), this.height);
   }

   @Override
   public void key(char typedChar, int keyCode) {
      if (this.textBox.key(typedChar, keyCode)) {
         if (keyCode == 28 || keyCode == 156) {
            this.textInputSetting.setValue(this.textBox.getText());
         }
         return;
      }

      // keep the setting in sync while typing (Rise updates every frame)
      if (this.textBox.isSelected()) {
         this.textInputSetting.setValue(this.textBox.getText());
      }
   }
}
