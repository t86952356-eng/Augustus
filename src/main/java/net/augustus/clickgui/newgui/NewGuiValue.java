package net.augustus.clickgui.newgui;

import net.augustus.settings.Setting;

/**
 * Base class of every setting renderer of the NewGUI. Coordinates are panel
 * relative GUI units, sizes and behavior follow the Rise standard ClickGUI
 * value components (height 14 per row unless overridden).
 */
public abstract class NewGuiValue {

   protected final Setting setting;
   protected double x;
   protected double y;
   protected double height = 14.0;
   protected int alpha = 255;
   protected long lastDrawMs;
   protected boolean visible = true;

   protected NewGuiValue(Setting setting) {
      this.setting = setting;
   }

   /** Renders the component; (x, y) is the top-left of the row. */
   public abstract void draw(double x, double y, int alpha);

   /** Handles a click; return true when the click was consumed. */
   public abstract boolean click(double mouseX, double mouseY, int button);

   public void release() {
   }

   public void key(char typedChar, int keyCode) {
   }

   public double getHeight() {
      return this.height;
   }

   public Setting getSetting() {
      return this.setting;
   }

   public boolean isVisible() {
      return this.setting == null || this.setting.isVisible();
   }

   /** Milliseconds since this component was drawn the last time (frame delta). */
   protected long frameDelta() {
      long now = System.currentTimeMillis();
      long delta = this.lastDrawMs == 0L ? 16L : now - this.lastDrawMs;
      this.lastDrawMs = now;
      return Math.max(1L, Math.min(delta, 100L));
   }

   protected boolean hover(double w, double h) {
      return NewGuiRender.hover(this.x, this.y - 3.5, w, h, NewGuiContext.mouseX, NewGuiContext.mouseY);
   }
}
