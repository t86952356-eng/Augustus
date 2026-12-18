package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.settings.KeybindSetting;
import net.augustus.utils.input.KeyboardInputUtil;

/**
 * Key bind row: "Label: [KEY]" in the Rise single choice style. Click arms the
 * row ("..."), the next key presses the bind, Escape clears it. Key bind rows
 * are not part of Rise's module settings (its binds live elsewhere), so the
 * Rise Mode row styling is reused for a consistent look.
 */
public final class NewGuiKeybind extends NewGuiValue {

   private final KeybindSetting keybindSetting;
   private boolean binding;

   public NewGuiKeybind(KeybindSetting setting) {
      super(setting);
      this.keybindSetting = setting;
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      this.frameDelta();

      String label = this.setting.getDisplayName() + ":";
      String value = this.binding ? "..." : KeyboardInputUtil.getKeyDisplayName(this.keybindSetting.getKeyCode());

      CustomFontUtil font = NewGuiFonts.font(16);
      int textAlpha = Math.min(alpha, 220);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), textAlpha));
      font.drawString(
         value,
         x + font.getStringWidth(label) + 2.0,
         y,
         this.binding
            ? NewGuiColors.withAlpha(NewGuiContext.accent, textAlpha)
            : NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), textAlpha)
      );
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (this.hover(NewGuiContext.hitWidth(this.x), this.height)) {
         this.binding = !this.binding;
         return true;
      }
      this.binding = false;
      return false;
   }

   @Override
   public void key(char typedChar, int keyCode) {
      if (!this.binding) {
         return;
      }

      if (keyCode == 1) {
         this.keybindSetting.setKeyCode(0);
         this.binding = false;
         return;
      }

      if (keyCode > 0) {
         this.keybindSetting.setKeyCode(keyCode);
         this.binding = false;
      }
   }
}
