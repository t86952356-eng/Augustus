package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import org.lwjgl.input.Keyboard;

/**
 * Minimal in-line text box matching the behavior of Rise's
 * com.alan.clients.util.gui.textbox.TextBox: plain text with a low-alpha
 * placeholder and a blinking "|" caret while selected. No box is drawn around
 * it, exactly like Rise.
 */
public final class NewGuiTextBox {

   private String text = "";
   private String placeholder = "";
   private boolean selected;
   private double x;
   private double y;
   private float width = 100.0F;
   private int color = NewGuiColors.SECONDARY_TEXT.getRgb();
   private int cursorIndex;
   private long lastBlink;
   private boolean caretVisible = true;

   public NewGuiTextBox(String placeholder, float width) {
      this.placeholder = placeholder;
      this.width = width;
   }

   public void draw(int alpha) {
      long now = System.currentTimeMillis();
      if (now - this.lastBlink > 500L) {
         this.caretVisible = !this.caretVisible;
         this.lastBlink = now;
      }

      CustomFontUtil font = NewGuiFonts.font(16);
      this.cursorIndex = Math.max(0, Math.min(this.cursorIndex, this.text.length()));
      boolean empty = this.text.isEmpty();
      String shown = empty ? this.placeholder : this.text;
      // clip horizontally so long text stays inside the field
      while (!shown.isEmpty() && font.getStringWidth(shown) > this.width) {
         shown = shown.substring(0, shown.length() - 1);
      }

      if (empty) {
         font.drawString(shown, this.x, this.y, NewGuiColors.withAlpha(this.color, NewGuiColors.scaleAlpha(alpha, this.selected ? 77 : 51)));
      } else {
         font.drawString(shown, this.x, this.y, NewGuiColors.withAlpha(this.color, alpha));
      }

      if (this.selected && this.caretVisible) {
         String before = this.text.substring(0, this.cursorIndex);
         float caretX = (float)(this.x + font.getStringWidth(before));
         // 1px caret line, Rise draws a "|" glyph
         net.augustus.render.RenderUtil.drawRect(
            (float)caretX,
            (float)this.y,
            (float)(caretX + 1.0),
            (float)(this.y + font.getFontHeight() - 2.0F),
            1.0F,
            1.0F,
            1.0F
         );
      }
   }

   public boolean click(double mouseX, double mouseY) {
      boolean over = mouseX >= this.x - 2.0 && mouseX <= this.x + this.width + 2.0
         && mouseY >= this.y - 3.0 && mouseY <= this.y + 16.0;
      this.selected = over;
      if (over) {
         this.cursorIndex = this.text.length();
         this.lastBlink = System.currentTimeMillis();
         this.caretVisible = true;
         Keyboard.enableRepeatEvents(true);
      }
      return over;
   }

   /** Returns true when the key was consumed. Enter (28) commits and unfocuses. */
   public boolean key(char typedChar, int keyCode) {
      if (!this.selected) {
         return false;
      }

      if (keyCode == 28 || keyCode == 156) {
         this.selected = false;
         return true;
      }

      if (keyCode == 1) {
         this.selected = false;
         return false;
      }

      if (keyCode == 14) { // backspace
         if (this.cursorIndex > 0) {
            this.text = this.text.substring(0, this.cursorIndex - 1) + this.text.substring(this.cursorIndex);
            this.cursorIndex--;
         }
         return true;
      }

      if (keyCode == 205) { // right
         this.cursorIndex = Math.min(this.text.length(), this.cursorIndex + 1);
         return true;
      }

      if (keyCode == 203) { // left
         this.cursorIndex = Math.max(0, this.cursorIndex - 1);
         return true;
      }

      if (keyCode == 207) { // end
         this.cursorIndex = this.text.length();
         return true;
      }

      if (keyCode == 199) { // home
         this.cursorIndex = 0;
         return true;
      }

      if (keyCode == 211 && this.cursorIndex < this.text.length()) { // delete
         this.text = this.text.substring(0, this.cursorIndex) + this.text.substring(this.cursorIndex + 1);
         return true;
      }

      if (typedChar != 0 && Keyboard.getEventKeyState() && (Character.isLetterOrDigit(typedChar) || Character.isSpaceChar(typedChar) || "!@#$%^&*()-_=+[]{};:',.<>?/\\|`\"~".indexOf(typedChar) >= 0)) {
         this.text = this.text.substring(0, this.cursorIndex) + typedChar + this.text.substring(this.cursorIndex);
         this.cursorIndex++;
         return true;
      }

      return false;
   }

   public boolean isSelected() {
      return this.selected;
   }

   public void setSelected(boolean selected) {
      this.selected = selected;
      if (selected) {
         this.lastBlink = System.currentTimeMillis();
         this.caretVisible = true;
      }
   }

   public String getText() {
      return this.text;
   }

   public void setText(String text) {
      this.text = text == null ? "" : text;
      this.cursorIndex = this.text.length();
   }

   public boolean isEmpty() {
      return this.text.isEmpty();
   }

   public void setPosition(double x, double y) {
      this.x = x;
      this.y = y;
   }

   public void setWidth(float width) {
      this.width = width;
   }

   public void setColor(int color) {
      this.color = color;
   }
}
