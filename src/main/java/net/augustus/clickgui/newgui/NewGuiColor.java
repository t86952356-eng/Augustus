package net.augustus.clickgui.newgui;

import java.awt.Color;
import net.augustus.font.CustomFontUtil;
import net.augustus.render.RenderUtil;
import net.augustus.settings.ColorSetting;

/**
 * Color setting with the exact popup of Rise's ColorValueComponent:
 * label + 15x7 preview, expandable 105x105 picker with the saturation/value
 * area, hue strip with knob, live preview square, RGB numbers and a hex line.
 * The SV math matches Rise pixel for pixel (rows of horizontal gradients from
 * hue*t to white*t with alpha t*255).
 */
public final class NewGuiColor extends NewGuiValue {

   private static final double POPUP = 105.0;
   private static final double SV_H = 66.0;

   private final ColorSetting colorSetting;
   private boolean expanded;
   private boolean dragSv;
   private boolean dragHue;
   private double cursorX = 1.0;
   private double cursorY = 1.0;
   private double hueDegrees;
   private Color hueColor = Color.RED;
   // popup geometry, filled during draw and reused by click handling
   private double popupX;
   private double popupY;
   private double svX;
   private double svY;
   private double hueX;
   private double hueY;
   private double hueW = 88.0;
   private double textX;
   private double textY;

   public NewGuiColor(ColorSetting setting) {
      super(setting);
      this.colorSetting = setting;
   }

   private Color currentColor() {
      return new Color(
         this.colorSetting.getRed(),
         this.colorSetting.getGreen(),
         this.colorSetting.getBlue(),
         this.colorSetting.getAlpha()
      );
   }

   private void syncFromColor() {
      Color c = this.currentColor();
      float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
      this.hueDegrees = (double)(hsb[0] * 360.0F);
      this.hueColor = Color.getHSBColor(hsb[0], 1.0F, 1.0F);
      this.cursorX = Math.min(POPUP, Math.max(0.0, (double)hsb[1] * POPUP));
      this.cursorY = Math.min(SV_H, Math.max(0.0, (1.0 - (double)hsb[2]) * SV_H));
   }

   /** Rise's SV picker math for the given cursor position. */
   private Color pickSv(double sx, double sy) {
      double t = Math.min(1.0, Math.max(0.0, sy / SV_H));
      double w = Math.min(1.0, Math.max(0.0, sx / POPUP));
      double r = ((double)this.hueColor.getRed() + (255.0 - (double)this.hueColor.getRed()) * w) * t;
      double g = ((double)this.hueColor.getGreen() + (255.0 - (double)this.hueColor.getGreen()) * w) * t;
      double b = ((double)this.hueColor.getBlue() + (255.0 - (double)this.hueColor.getBlue()) * w) * t;
      return new Color(
         (int)Math.min(255.0, Math.max(0.0, r)),
         (int)Math.min(255.0, Math.max(0.0, g)),
         (int)Math.min(255.0, Math.max(0.0, b)),
         (int)Math.min(255.0, Math.max(0.0, t * 255.0))
      );
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      this.frameDelta();
      this.height = this.expanded ? 110.0 : 15.0;

      String label = this.setting.getDisplayName();
      CustomFontUtil font = NewGuiFonts.font(16);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), Math.min(alpha, 220)));
      double f = font.getStringWidth(label) + 4.0;

      Color color = this.currentColor();
      RenderUtil.drawRoundedRect(
         (float)(x + f),
         (float)y,
         (float)(x + f + 15.0),
         (float)(y + 7.0),
         2.5F,
         1,
         color.getRGB()
      );

      if (!this.expanded) {
         return;
      }

      // continue dragging while the mouse button is held
      if (this.dragSv && org.lwjgl.input.Mouse.isButtonDown(0)) {
         this.updateSv(NewGuiContext.mouseX, NewGuiContext.mouseY);
         color = this.currentColor();
      } else if (this.dragSv) {
         this.dragSv = false;
      }

      if (this.dragHue && org.lwjgl.input.Mouse.isButtonDown(0)) {
         this.updateHue(NewGuiContext.mouseX);
         color = this.currentColor();
      } else if (this.dragHue) {
         this.dragHue = false;
      }

      // ---- popup frame ----
      this.popupX = x + 18.5 + f;
      this.popupY = y + 0.5;
      RenderUtil.drawRoundedRect(
         (float)(this.popupX - 0.5),
         (float)y,
         (float)(this.popupX - 0.5 + POPUP),
         (float)(y + POPUP),
         9.0F,
         1,
         NewGuiColors.SECONDARY.getRgb()
      );
      RenderUtil.drawRoundedRect(
         (float)this.popupX,
         (float)this.popupY,
         (float)(this.popupX + POPUP - 1.0),
         (float)(this.popupY + POPUP - 1.0),
         9.0F,
         1,
         NewGuiColors.BACKGROUND.getRgb()
      );

      // ---- saturation/value area: rows of hue*t -> white*t gradients ----
      this.svX = this.popupX + 1.0;
      this.svY = this.popupY + 1.0;
      double svW = POPUP - 3.0;
      double svH = SV_H - 1.0;
      int rows = 44;
      for (int i = 0; i < rows; i++) {
         double t0 = (double)i / (double)rows;
         double rowY0 = this.svY + svH * t0;
         double rowY1 = this.svY + svH * ((double)(i + 1) / (double)rows);
         double t = t0 + 0.5 / (double)rows;
         int a = (int)Math.min(255.0, Math.max(0.0, t * 255.0));
         int c1 = NewGuiColors.withAlpha(
            ((int)((double)this.hueColor.getRed() * t) << 16)
               | ((int)((double)this.hueColor.getGreen() * t) << 8)
               | (int)((double)this.hueColor.getBlue() * t),
            a
         );
         int c2 = NewGuiColors.withAlpha(
            ((int)(255.0 * t) << 16) | ((int)(255.0 * t) << 8) | (int)(255.0 * t),
            a
         );
         NewGuiRender.gradientRect(
            (float)this.svX,
            (float)rowY1,
            (float)(this.svX + svW),
            (float)rowY0,
            c1,
            c2,
            false
         );
      }

      // SV cursor
      double cursorAbsX = this.svX + this.cursorX / POPUP * svW;
      double cursorAbsY = this.svY + this.cursorY / SV_H * svH;
      RenderUtil.drawRoundedRect(
         (float)(cursorAbsX - 3.5),
         (float)(cursorAbsY - 3.5),
         (float)(cursorAbsX + 3.5),
         (float)(cursorAbsY + 3.5),
         3.5F,
         1,
         Color.WHITE.getRGB()
      );
      RenderUtil.drawRoundedRect(
         (float)(cursorAbsX - 2.5),
         (float)(cursorAbsY - 2.5),
         (float)(cursorAbsX + 2.5),
         (float)(cursorAbsY + 2.5),
         2.5F,
         1,
         color.getRGB()
      );

      // ---- hue strip ----
      double d3 = 8.5;
      this.hueX = this.popupX + d3;
      this.hueY = this.popupY + d3 + SV_H - 5.0;
      this.hueW = POPUP - 17.0;
      NewGuiRender.rainbowRect((float)this.hueX, (float)(this.hueY + 2.5), (float)this.hueW, 7.0F, 4.0F);
      double huePos = this.hueDegrees / 360.0 * this.hueW;
      double knobSize = 11.0;
      RenderUtil.drawRoundedRect(
         (float)(this.hueX + huePos - knobSize / 2.0 + 0.5),
         (float)(this.hueY + 0.5),
         (float)(this.hueX + huePos + knobSize / 2.0 + 0.5),
         (float)(this.hueY + 0.5 + knobSize),
         4.5F,
         1,
         this.hueColor.getRGB()
      );
      RenderUtil.drawRoundedRectOutline(
         (float)(this.hueX + huePos - knobSize / 2.0 + 0.5),
         (float)(this.hueY + 0.5),
         (float)(this.hueX + huePos + knobSize / 2.0 + 0.5),
         (float)(this.hueY + 0.5 + knobSize),
         4.5F,
         1,
         1,
         Color.BLACK.getRGB()
      );

      // ---- preview + RGB + hex ----
      this.textX = this.popupX + 32.0;
      this.textY = this.popupY + SV_H + 8.5 + 8.5 + 1.0;
      RenderUtil.drawRoundedRect(
         (float)this.hueX,
         (float)this.textY,
         (float)(this.hueX + 15.0),
         (float)(this.textY + 15.5),
         3.5F,
         1,
         color.getRGB()
      );

      CustomFontUtil font17 = NewGuiFonts.font(17);
      int textRgb = NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), Math.min(alpha, 220));
      font17.drawString(String.valueOf(color.getRed()), this.textX + 8.5, this.textY, textRgb);
      font17.drawString(String.valueOf(color.getGreen()), this.textX + 30.0, this.textY, textRgb);
      font17.drawString(String.valueOf(color.getBlue()), this.textX + 51.0, this.textY, textRgb);

      NewGuiFonts.font(13).drawString(
         String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue()),
         this.textX,
         this.textY + 13.0,
         new Color(55, 59, 61).getRGB()
      );
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      boolean overRow = this.hover(NewGuiContext.hitWidth(this.x), 15.0);
      boolean overSv = this.expanded
         && NewGuiRender.hover(this.svX, this.svY, POPUP - 3.0, SV_H - 1.0, mouseX, mouseY);
      boolean overLower = this.expanded
         && NewGuiRender.hover(this.popupX, this.popupY + SV_H, POPUP, 52.0, mouseX, mouseY);

      if (overSv && button == 0) {
         this.dragSv = true;
         this.updateSv(mouseX, mouseY);
         return true;
      }

      if (this.expanded && NewGuiRender.hover(this.hueX, this.hueY, this.hueW, 20.0, mouseX, mouseY) && button == 0) {
         this.dragHue = true;
         this.updateHue(mouseX);
         return true;
      }

      // copy rows
      if (this.expanded && NewGuiRender.hover(this.textX, this.textY, 60.0, 10.0, mouseX, mouseY) && button == 0) {
         Color c = this.currentColor();
         net.minecraft.client.gui.GuiScreen.setClipboardString(c.getRed() + ", " + c.getBlue() + ", " + c.getGreen());
         return true;
      }

      if (this.expanded && NewGuiRender.hover(this.textX, this.textY + 13.0, 60.0, 10.0, mouseX, mouseY) && button == 0) {
         Color c = this.currentColor();
         net.minecraft.client.gui.GuiScreen.setClipboardString(String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue()));
         return true;
      }

      boolean wasExpanded = this.expanded;
      this.expanded = (overSv || overLower) || (!this.expanded && overRow);
      if (this.expanded && !wasExpanded) {
         this.syncFromColor();
      }
      return this.expanded != wasExpanded || overRow;
   }

   private void updateSv(double mouseX, double mouseY) {
      double svW = POPUP - 3.0;
      double svH = SV_H - 1.0;
      double sx = Math.min(svW, Math.max(0.0, mouseX - this.svX)) / svW * POPUP;
      double sy = Math.min(svH, Math.max(0.0, mouseY - this.svY)) / svH * SV_H;
      this.cursorX = sx;
      this.cursorY = sy;
      this.colorSetting.setPrimaryColor(this.pickSv(sx, sy));
   }

   private void updateHue(double mouseX) {
      double huePos = Math.min(this.hueW, Math.max(0.0, mouseX - this.hueX));
      this.hueDegrees = huePos / this.hueW * 360.0;
      this.hueColor = Color.getHSBColor((float)(this.hueDegrees / 360.0), 1.0F, 1.0F);
      this.colorSetting.setPrimaryColor(this.pickSv(this.cursorX, this.cursorY));
   }

   @Override
   public void release() {
      if (this.dragSv) {
         this.dragSv = false;
      }
      if (this.dragHue) {
         this.dragHue = false;
      }
   }

   @Override
   public void key(char typedChar, int keyCode) {
   }
}
