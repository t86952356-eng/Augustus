package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.RangeSetting;

/**
 * Two ended range slider, replica of Rise's BoundsNumberValueComponent:
 * 100px track with two 5px accent knobs (closest knob grabs the drag), the
 * filled middle drawn at alpha 70, and an editable "min max" text box.
 *
 * RangeSetting stores its values in two internal DoubleProperties ("F"/"S")
 * mirrored by the public min/max DoubleValues; writes go through
 * setMinValue/setMaxValue so both stay in sync.
 */
public final class NewGuiRange extends NewGuiValue {

   private static final double TRACK = 100.0;

   private final RangeSetting rangeSetting;
   private final NewGuiTextBox textBox;
   private double minFraction;
   private double maxFraction;
   private double smoothMin;
   private double smoothMax;
   private boolean dragMin;
   private boolean dragMax;
   private boolean hoverTrack;
   private double trackX;

   public NewGuiRange(RangeSetting setting) {
      super(setting);
      this.rangeSetting = setting;
      this.textBox = new NewGuiTextBox("", 70.0F);
      this.updateFractions();
      this.smoothMin = this.minFraction;
      this.smoothMax = this.maxFraction;
   }

   private double absMin() {
      return this.rangeSetting.min.getMinValue();
   }

   private double absMax() {
      return this.rangeSetting.min.getMaxValue();
   }

   private void updateFractions() {
      double absMin = this.absMin();
      double absMax = this.absMax();
      double range = absMax - absMin;
      if (range == 0.0) {
         this.minFraction = 0.0;
         this.maxFraction = 0.0;
         return;
      }
      this.minFraction = Math.min(1.0, Math.max(0.0, (this.rangeSetting.getMinValue() - absMin) / range));
      this.maxFraction = Math.min(1.0, Math.max(0.0, (this.rangeSetting.getMaxValue() - absMin) / range));
   }

   private int decimals() {
      DoubleValue min = this.rangeSetting.min;
      return min != null ? min.getDecimalPlaces() : 1;
   }

   private double round(double v) {
      int decimals = this.decimals();
      if (decimals <= 0) {
         return (double)Math.round(v);
      }
      double p = Math.pow(10.0, (double)decimals);
      return Math.round(v * p) / p;
   }

   private String formatValue(double v) {
      String s = String.valueOf(this.round(v));
      if (s.endsWith(".0")) {
         s = s.substring(0, s.length() - 2);
      }
      return s;
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      long elapsed = this.frameDelta();

      String label = this.setting.getDisplayName();
      CustomFontUtil font = NewGuiFonts.font(16);
      font.drawString(label, x, y, NewGuiColors.rgbWithAlpha(NewGuiColors.TRINARY_TEXT.getRgb(), alpha));

      double f = font.getStringWidth(label) + 7.0;
      this.trackX = x + f;
      this.hoverTrack = NewGuiRender.hover(this.trackX - 5.0, y - 3.5, 110.0, this.height, NewGuiContext.mouseX, NewGuiContext.mouseY);
      this.updateFractions();

      if (this.dragMin || this.dragMax) {
         double absMin = this.absMin();
         double absMax = this.absMax();
         double t = (NewGuiContext.mouseX - this.trackX) / TRACK;
         t = Math.min(1.0, Math.max(0.0, t));
         double value = this.round(absMin + (absMax - absMin) * t);
         if (this.dragMin) {
            value = Math.min(value, this.rangeSetting.getMaxValue());
            this.rangeSetting.setMinValue(value);
         } else {
            value = Math.max(value, this.rangeSetting.getMinValue());
            this.rangeSetting.setMaxValue(value);
         }
         this.updateFractions();
      }

      for (long i = 0; i < elapsed; i++) {
         this.smoothMin = (this.smoothMin * 29.0 + this.minFraction) / 30.0;
         this.smoothMax = (this.smoothMax * 29.0 + this.maxFraction) / 30.0;
      }

      String valueText = this.formatValue(this.rangeSetting.getMinValue()) + " " + this.formatValue(this.rangeSetting.getMaxValue());
      this.textBox.setPosition(this.trackX + TRACK + 5.0, y);
      this.textBox.setWidth(70.0F);
      this.textBox.setColor(NewGuiColors.withAlpha(NewGuiColors.TEXT.getRgb(), alpha));
      if (!this.textBox.isSelected()) {
         this.textBox.setText(valueText);
      }
      this.textBox.draw(alpha);

      // track
      RenderUtil.drawRoundedRect(
         (float)this.trackX,
         (float)(y + 1.5),
         (float)(this.trackX + TRACK),
         (float)(y + 3.5),
         1.0F,
         1,
         NewGuiColors.BACKGROUND.rgbWithAlpha(alpha)
      );

      double knobMinX = this.trackX + this.smoothMin * TRACK;
      double knobMaxX = this.trackX + this.smoothMax * TRACK;

      // filled middle segment
      if (Math.abs(this.smoothMin - this.smoothMax) > 0.001) {
         RenderUtil.drawRoundedRect(
            (float)knobMinX,
            (float)(y + 1.5),
            (float)knobMaxX,
            (float)(y + 3.5),
            1.0F,
            1,
            NewGuiColors.withAlpha(NewGuiContext.accent, Math.min(alpha, 70))
         );
      }

      RenderUtil.drawRoundedRect(
         (float)(knobMinX - 2.5),
         (float)y,
         (float)(knobMinX + 2.5),
         (float)(y + 5.0),
         2.5F,
         1,
         NewGuiColors.withAlpha(NewGuiContext.accent, alpha)
      );

      if (Math.abs(this.smoothMin - this.smoothMax) > 0.001) {
         RenderUtil.drawRoundedRect(
            (float)(knobMaxX - 2.5),
            (float)y,
            (float)(knobMaxX + 2.5),
            (float)(y + 5.0),
            2.5F,
            1,
            NewGuiColors.withAlpha(NewGuiContext.accent, alpha)
         );
      }
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (this.textBox.click(mouseX, mouseY)) {
         return true;
      }

      if (this.hoverTrack && button == 0) {
         double knobMinX = this.trackX + this.smoothMin * TRACK;
         double knobMaxX = this.trackX + this.smoothMax * TRACK;
         if (Math.abs(mouseX - knobMinX) < Math.abs(mouseX - knobMaxX)) {
            this.dragMin = true;
         } else {
            this.dragMax = true;
         }
         return true;
      }
      return false;
   }

   @Override
   public void release() {
      this.dragMin = false;
      this.dragMax = false;
   }

   @Override
   public void key(char typedChar, int keyCode) {
      if (this.textBox.key(typedChar, keyCode)) {
         if (keyCode == 28 || keyCode == 156) {
            try {
               String[] parts = this.textBox.getText().trim().split(" ");
               if (parts.length == 2) {
                  double minV = this.round(Double.parseDouble(parts[0]));
                  double maxV = this.round(Double.parseDouble(parts[1]));
                  minV = Math.min(Math.max(minV, this.absMin()), this.absMax());
                  maxV = Math.min(Math.max(maxV, this.absMin()), this.absMax());
                  if (minV <= maxV) {
                     this.rangeSetting.setMinValue(minV);
                     this.rangeSetting.setMaxValue(maxV);
                  }
               }
            } catch (NumberFormatException ignored) {
            }
            this.updateFractions();
         }
      }
   }
}
