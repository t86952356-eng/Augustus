package net.augustus.clickgui.newgui;

import net.augustus.render.RenderUtil;
import org.lwjgl.input.Mouse;

/**
 * Smooth scrolling extracted from Rise's com.alan.clients.util.gui.ScrollUtil:
 * a throttled wheel accumulator plus a per-millisecond geometric smoothing of
 * the rendered offset, and the same thin white scroll indicator.
 */
public final class NewGuiScroll {

   private double target;
   private double scroll;
   private double contentExtent = 25.0;
   private long lastWheelTime;
   private long lastFrameTime;

   /** Called once per frame from the screen render, like Rise's ScrollUtil.qx(). */
   public void update() {
      long now = System.currentTimeMillis();
      if (now - this.lastWheelTime > 50L) {
         float wheel = Mouse.getDWheel();
         if (wheel != 0.0F) {
            double delta = 30.0;
            this.target = Math.min(Math.max(this.target + wheel / 2.0, this.contentExtent - delta), delta);
         } else {
            this.target = Math.min(Math.max(this.target, this.contentExtent), 0.0);
         }
         this.lastWheelTime = now;
      }

      long elapsed = this.lastFrameTime == 0L ? 0L : Math.min(now - this.lastFrameTime, 100L);
      for (long i = 0; i < elapsed; i++) {
         this.scroll = (this.scroll * 29.0 + this.target) / 30.0;
      }
      this.lastFrameTime = now;
   }

   public void setContentExtent(double contentExtent) {
      this.contentExtent = contentExtent;
   }

   public double getScroll() {
      return this.scroll;
   }

   public void reset() {
      this.scroll = 0.0;
      this.target = 0.0;
      this.lastFrameTime = 0L;
   }

   /** Rise draws a 1px white bar (alpha 60) when the content overflows. */
   public void drawIndicator(double barX, double barY, double visibleHeight) {
      double contentHeight = Math.abs(this.contentExtent) + visibleHeight;
      if (contentHeight <= visibleHeight || contentHeight <= 0.0) {
         return;
      }

      double thumbHeight = Math.max(12.0, visibleHeight * (visibleHeight / contentHeight));
      double maxScroll = contentHeight - visibleHeight;
      double progress = maxScroll <= 0.0 ? 0.0 : Math.min(1.0, Math.max(0.0, -this.scroll / maxScroll));
      double thumbY = barY + progress * (visibleHeight - thumbHeight);
      RenderUtil.drawRoundedRect((float)barX, (float)thumbY, (float)(barX + 1.0), (float)(thumbY + thumbHeight), 0.5F, 1, NewGuiColors.withAlpha(NewGuiColors.TEXT.getRgb(), 60));
   }
}
