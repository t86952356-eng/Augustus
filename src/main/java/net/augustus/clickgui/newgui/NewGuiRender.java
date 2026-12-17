package net.augustus.clickgui.newgui;

import java.awt.Color;
import net.augustus.render.RenderUtil;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Small rendering helpers used by the NewGUI. Everything here is drawn with
 * plain GL primitives (no post-processing shaders) so it stays fully compatible
 * with GL4ES on Android.
 */
public final class NewGuiRender {

   private NewGuiRender() {
   }

   public static boolean hover(double x, double y, double w, double h, double mouseX, double mouseY) {
      return mouseX > x && mouseX < x + w && mouseY > y && mouseY < y + h;
   }

   /** Two color linear gradient rectangle (used by the color picker). */
   public static void gradientRect(float x1, float y1, float x2, float y2, int color1, int color2, boolean vertical) {
      float r1 = (float)(color1 >> 16 & 255) / 255.0F;
      float g1 = (float)(color1 >> 8 & 255) / 255.0F;
      float b1 = (float)(color1 & 255) / 255.0F;
      float a1 = (float)(color1 >>> 24) / 255.0F;
      float r2 = (float)(color2 >> 16 & 255) / 255.0F;
      float g2 = (float)(color2 >> 8 & 255) / 255.0F;
      float b2 = (float)(color2 & 255) / 255.0F;
      float a2 = (float)(color2 >>> 24) / 255.0F;

      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
      GlStateManager.disableTexture2D();
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer worldRenderer = tessellator.getWorldRenderer();
      worldRenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
      if (vertical) {
         worldRenderer.pos((double)x1, (double)y2, 0.0).color(r1, g1, b1, a1).endVertex();
         worldRenderer.pos((double)x2, (double)y2, 0.0).color(r1, g1, b1, a1).endVertex();
         worldRenderer.pos((double)x2, (double)y1, 0.0).color(r2, g2, b2, a2).endVertex();
         worldRenderer.pos((double)x1, (double)y1, 0.0).color(r2, g2, b2, a2).endVertex();
      } else {
         worldRenderer.pos((double)x1, (double)y2, 0.0).color(r1, g1, b1, a1).endVertex();
         worldRenderer.pos((double)x1, (double)y1, 0.0).color(r2, g2, b2, a2).endVertex();
         worldRenderer.pos((double)x2, (double)y1, 0.0).color(r2, g2, b2, a2).endVertex();
         worldRenderer.pos((double)x2, (float)y2, 0.0).color(r1, g1, b1, a1).endVertex();
      }
      tessellator.draw();
      GlStateManager.enableTexture2D();
      GlStateManager.disableBlend();
   }

   /**
    * Soft fake drop shadow behind a rounded panel: layered rounded rectangles
    * with growing spread and decreasing alpha. Visual approximation of Rise's
    * RenderUtil.dropShadow that does not need any shader.
    */
   public static void dropShadow(float x, float y, float w, float h, float radius, int layers, float spread, int maxAlpha) {
      for (int i = layers; i >= 1; i--) {
         float expand = spread * ((float)i / (float)layers);
         int alpha = (int)((float)maxAlpha * (1.0F - (float)i / ((float)layers + 1.0F)));
         if (alpha <= 0) {
            continue;
         }
         RenderUtil.drawRoundedRect(
            x - expand,
            y - expand,
            x + w + expand,
            y + h + expand,
            radius + expand,
            1,
            NewGuiColors.withAlpha(Color.BLACK.getRGB(), alpha)
         );
      }
   }

   /** Accent colored soft glow behind a rounded panel (shader free "bloom"). */
   public static void glow(float x, float y, float w, float h, float radius, int accent, int layers, float spread) {
      for (int i = layers; i >= 1; i--) {
         float expand = spread * ((float)i / (float)layers);
         int alpha = (int)(26.0F * (1.0F - (float)i / ((float)layers + 1.0F)));
         if (alpha <= 0) {
            continue;
         }
         RenderUtil.drawRoundedRect(
            x - expand,
            y - expand,
            x + w + expand,
            y + h + expand,
            radius + expand,
            1,
            NewGuiColors.withAlpha(accent, alpha)
         );
      }
   }

   /** Rainbow strip used by the color picker hue slider. */
   public static void rainbowRect(float x, float y, float w, float h, float radius) {
      int slices = 24;
      float sliceW = w / (float)slices;
      for (int i = 0; i < slices; i++) {
         Color c = Color.getHSBColor((float)i / (float)slices, 1.0F, 1.0F);
         net.augustus.render.RenderUtil.drawRect(
            (float)(x + (double)(sliceW * (float)i)),
            (float)y,
            (float)(x + (double)(sliceW * (float)(i + 1))),
            (float)(y + h),
            (float)c.getRed() / 255.0F,
            (float)c.getGreen() / 255.0F,
            (float)c.getBlue() / 255.0F
         );
      }
   }
}
