package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.font.DynamicFontUtil;

/**
 * Font access for the NewGUI. Rise's standard ClickGUI renders everything with
 * Product Sans (rise/font/product_sans_medium.ttf) at sizes 13-32; this project
 * ships the same family (assets/augustus/fonts/productsans.ttf), so one dynamic
 * instance is switched to the requested size before every draw.
 *
 * The instance is created lazily on the first draw call, i.e. on the render
 * thread, which keeps the GL4ES "fonts load lazily on the render thread" rule.
 */
public final class NewGuiFonts {

   private static DynamicFontUtil productSans;

   private NewGuiFonts() {
   }

   public static CustomFontUtil font(int size) {
      if (productSans == null) {
         productSans = new DynamicFontUtil("newGuiProductSans", "productsans.ttf", 16);
      }
      productSans.setFontSize(size);
      return productSans;
   }

   public static float width(int size, String text) {
      return font(size).getStringWidth(text);
   }
}
