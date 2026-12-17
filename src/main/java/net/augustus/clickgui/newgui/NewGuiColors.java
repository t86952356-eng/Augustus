package net.augustus.clickgui.newgui;

import java.awt.Color;

/**
 * Color palette extracted 1:1 from the Rise client standard ClickGUI
 * (com.alan.clients.ui.click.standard.UIColors).
 */
public enum NewGuiColors {
   BACKGROUND(23, 26, 33, 254),
   SECONDARY(18, 20, 25),
   TEXT(255, 255, 255, 255),
   SECONDARY_TEXT(255, 255, 255, 220),
   TRINARY_TEXT(255, 255, 255, 130),
   OVERLAY(0, 0, 0, 50);

   private final Color color;

   NewGuiColors(int r, int g, int b, int a) {
      this.color = new Color(r, g, b, a);
   }

   NewGuiColors(int r, int g, int b) {
      this.color = new Color(r, g, b, 255);
   }

   public Color getColor() {
      return this.color;
   }

   public int getRgb() {
      return this.color.getRGB();
   }

   /** Replaces the alpha channel, like Rise's UIColors.Y(int). */
   public Color withAlpha(int alpha) {
      return new Color(this.color.getRed(), this.color.getGreen(), this.color.getBlue(), alpha);
   }

   public int rgbWithAlpha(int alpha) {
      return this.withAlpha(alpha).getRGB();
   }

   public static int withAlpha(int rgb, int alpha) {
      return (rgb & 0x00FFFFFF) | (alpha << 24);
   }

   /** Static variant used by the components: keeps RGB, applies the alpha. */
   public static int rgbWithAlpha(int rgb, int alpha) {
      return (rgb & 0x00FFFFFF) | (alpha << 24);
   }

   public static Color colorWithAlpha(Color c, int alpha) {
      return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
   }

   /** Multiplies two alpha values (0-255) without overflow. */
   public static int scaleAlpha(int alpha, int factor) {
      return alpha * factor / 255;
   }
}
