package net.augustus.clickgui.newgui;

import net.augustus.font.CustomFontUtil;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DoubleValue;

/**
 * Number slider row, exact replica of Rise's NumberValueComponent:
 * 16px label, 100x2 track, 5px accent knob with geometric smoothing
 * (knob = (knob * 29 + target) / 30 per elapsed ms), editable value text
 * box on the right side of the track.
 */
public final class NewGuiNumber extends NewGuiValue {

   private static final double TRACK = 100.0;

   private final DoubleValue doubleValue;
   private final NewGuiTextBox textBox;
   private double fraction;
   private double smoothFraction;
   private boolean dragging;
   private boolean hoverTrack;
   private double trackX;

   public NewGuiNumber(DoubleValue setting) {
      super(setting);
      this.doubleValue = setting;
      this.textBox = new NewGuiTextBox("", 34.0F);
      this.updateFractions();
   }

   private void updateFractions() {
      double min = this.doubleValue.getMinValue();
      double max = this.doubleValue.getMaxValue();
      double range = max - min;
      double f = range == 0.0 ? 0.0 : (this.doubleValue.getValue() - min) / range;
      this.fraction = Math.min(1.0, Math.max(0.0, f));
      if (this.smoothFraction == 0.0) {
         this.smoothFraction = this.fraction;
      }
   }

   private String formatValue() {
      int decimals = this.doubleValue.getDecimalPlaces();
      double v = this.round(this.doubleValue.getValue(), decimals);
      String s = String.valueOf(v);
      if (s.endsWith(".0")) {
         s = s.substring(0, s.length() - 2);
      }
      return s;
   }

   private double round(double v, int decimals) {
      if (decimals <= 0) {
         return (double)Math.round(v);
      }
      double p = Math.pow(10.0, (double)decimals);
      return Math.round(v * p) / p;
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

      if (this.dragging) {
         double t = (NewGuiContext.mouseX - this.trackX) / TRACK;
         t = Math.min(1.0, Math.max(0.0, t));
         double min = this.doubleValue.getMinValue();
         double max = this.doubleValue.getMaxValue();
         double value = min + (max - min) * t;
         this.doubleValue.setValue(this.round(value, this.doubleValue.getDecimalPlaces()));
         this.updateFractions();
      }

      for (long i = 0; i < elapsed; i++) {
         this.smoothFraction = (this.smoothFraction * 29.0 + this.fraction) / 30.0;
      }

      // value text box right after the track
      this.textBox.setPosition(this.trackX + TRACK + 5.0, y);
      this.textBox.setWidth(40.0F);
      this.textBox.setColor(NewGuiColors.withAlpha(NewGuiColors.TEXT.getRgb(), alpha));
      if (!this.textBox.isSelected()) {
         this.textBox.setText(this.formatValue());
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

      // knob
      double knobX = this.trackX + this.smoothFraction * TRACK;
      RenderUtil.drawRoundedRect(
         (float)(knobX - 2.5),
         (float)y,
         (float)(knobX + 2.5),
         (float)(y + 5.0),
         2.5F,
         1,
         NewGuiColors.withAlpha(NewGuiContext.accent, alpha)
      );
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      if (this.textBox.click(mouseX, mouseY)) {
         this.textBox.setText(this.formatValue());
         return true;
      }

      if (this.hoverTrack && button == 0) {
         this.dragging = true;
         double t = (mouseX - this.trackX) / TRACK;
         t = Math.min(1.0, Math.max(0.0, t));
         double min = this.doubleValue.getMinValue();
         double max = this.doubleValue.getMaxValue();
         this.doubleValue.setValue(this.round(min + (max - min) * t, this.doubleValue.getDecimalPlaces()));
         this.updateFractions();
         return true;
      }
      return false;
   }

   @Override
   public void release() {
      this.dragging = false;
   }

   @Override
   public void key(char typedChar, int keyCode) {
      if (this.textBox.key(typedChar, keyCode)) {
         if (keyCode == 28 || keyCode == 156) {
            // Enter commits the typed value
            try {
               String text = this.textBox.getText().trim();
               if (!text.isEmpty()) {
                  double value = Double.parseDouble(text);
                  double min = this.doubleValue.getMinValue();
                  double max = this.doubleValue.getMaxValue();
                  value = Math.min(max, Math.max(min, value));
                  this.doubleValue.setValue(this.round(value, this.doubleValue.getDecimalPlaces()));
               }
            } catch (NumberFormatException ignored) {
            }
            this.updateFractions();
         }
         return;
      }

      // arrow key adjustments while not editing text
      if (keyCode == 200 || keyCode == 208) {
         double step = Math.pow(10.0, (double)(-this.doubleValue.getDecimalPlaces()));
         double value = this.doubleValue.getValue() + (keyCode == 200 ? step : -step);
         double min = this.doubleValue.getMinValue();
         double max = this.doubleValue.getMaxValue();
         this.doubleValue.setValue(this.round(Math.min(max, Math.max(min, value)), this.doubleValue.getDecimalPlaces()));
         this.updateFractions();
      }
   }
}
