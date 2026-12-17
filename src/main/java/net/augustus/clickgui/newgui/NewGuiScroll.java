package net.augustus.clickgui.newgui;

import net.augustus.Augustus;
import net.augustus.render.RenderUtil;
import net.augustus.utils.MouseWheelTracker;

/**
 * Smooth scrolling extracted from Rise's com.alan.clients.util.gui.ScrollUtil:
 * a wheel accumulator plus a per-millisecond geometric smoothing of the
 * rendered offset, and the same thin white scroll indicator.
 *
 * The wheel itself is read from the client's MouseWheelTracker: Minecraft's
 * runTick polls Mouse.getDWheel() into the tracker every frame before the
 * screen draws, so the raw LWJGL value is already consumed by then. This is
 * the same source MainClickGuiWindow / DoubleValue / ScrollBar use.
 */
public final class NewGuiScroll {

   private double target;
   private double scroll;
   private double contentExtent = 25.0;
   private long lastFrameTime;

   /** Called once per frame from the screen render, like Rise's ScrollUtil.qx(). */
   public void update() {
      long now = System.currentTimeMillis();

      float wheel = 0.0F;
      MouseWheelTracker tracker = Augustus.getInstance() == null ? null : Augustus.getInstance().getMouseWheelTracker();
      if (tracker != null) {
         wheel = (float)tracker.lastDelta;
      }

      if (this.contentExtent >= 0.0) {
         // content fits: no scrolling at all
         this.target = 0.0;
      } else if (wheel != 0.0F) {
         // one standard wheel notch (~120) scrolls ~40px, like the classic GUI
         this.target = Math.min(Math.max(this.target + (double)wheel / 3.0, this.contentExtent - 30.0), 30.0);
      } else {
         this.target = Math.min(Math.max(this.target, this.contentExtent - 30.0), 30.0);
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
      if (this.contentExtent >= 0.0) {
         return;
      }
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
