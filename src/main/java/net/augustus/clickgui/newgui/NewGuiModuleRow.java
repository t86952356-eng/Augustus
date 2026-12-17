package net.augustus.clickgui.newgui;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import net.augustus.font.CustomFontUtil;
import net.augustus.modules.Module;
import net.augustus.render.RenderUtil;
import net.augustus.settings.Setting;

/**
 * Module row extracted from Rise's ModuleComponent:
 * 283x38 header (20px name, 15px description, black hover overlay animated
 * 0 -> 20/35 in 50ms), left click toggles the module, right click expands the
 * settings. The expanded height animates with EASE_OUT_EXPO over
 * min(height * 3, 450)ms while the settings fade in over half (expand) or a
 * third (collapse) of that duration.
 */
public final class NewGuiModuleRow {

   public static final double WIDTH = 283.0;
   public static final double HEADER = 38.0;

   private final Module module;
   private final List components = new ArrayList();
   private boolean built;
   private boolean expanded;
   private boolean mouseDown;

   private double height = HEADER;
   private double animHeight = HEADER;
   private long animStart;
   private double animFrom = HEADER;
   private double animTo = HEADER;
   private long animDuration;
   private boolean animRunning;

   private double valueAlpha;
   private long valueAnimStart;
   private double valueAnimFrom;
   private double valueAnimDuration;

   private double hoverAlpha;
   private long hoverStart;
   private double hoverFrom;
   private double hoverTo;
   private long hoverDuration;

   private double rowX;
   private double rowY;
   private boolean visible;

   public NewGuiModuleRow(Module module) {
      this.module = module;
   }

   private void build() {
      if (this.built) {
         return;
      }
      this.built = true;
      this.components.clear();
      List settings = moduleSettings();
      if (settings == null) {
         return;
      }

      for (Object object : settings) {
         if (!(object instanceof Setting)) {
            continue;
         }
         Setting setting = (Setting)object;
         NewGuiValue component = NewGuiValueFactory.create(setting);
         if (component != null) {
            this.components.add(component);
         }
      }
   }

   private List moduleSettings() {
      return this.module.getSettings();
   }

   public boolean hasSettings() {
      this.build();
      return !this.components.isEmpty();
   }

   private double computeTargetHeight() {
      this.build();
      double total = HEADER;
      boolean any = false;
      for (Object object : this.components) {
         NewGuiValue component = (NewGuiValue)object;
         if (!component.isVisible()) {
            continue;
         }
         total += component.getHeight();
         any = true;
      }
      if (any) {
         total -= 1.0;
      }
      return total;
   }

   /** Renders the row; (x, y) is its top-left inside the panel. */
   public void draw(double x, double y, double mouseX, double mouseY) {
      this.build();
      this.rowX = x;
      this.rowY = y;

      long now = System.currentTimeMillis();
      boolean panelVisible = y + this.height >= NewGuiContext.panelY + 1.0
         && y <= NewGuiContext.panelY + NewGuiContext.panelH - 1.0;
      this.visible = panelVisible;

      // ---- height animation ----
      double targetHeight = this.expanded ? this.computeTargetHeight() : HEADER;
      if (!this.animRunning || this.animTo != targetHeight) {
         this.animFrom = this.animHeight;
         this.animTo = targetHeight;
         this.animStart = now;
         this.animDuration = Math.min((long)(targetHeight * 3.0), 450L);
         if (this.animDuration < 1L) {
            this.animDuration = 1L;
         }
         this.animRunning = true;
      }
      long elapsed = now - this.animStart;
      double progress = Math.min(1.0, (double)elapsed / (double)this.animDuration);
      // EASE_OUT_EXPO
      double eased = progress >= 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * progress);
      this.animHeight = this.animFrom + (this.animTo - this.animFrom) * eased;
      if (progress >= 1.0) {
         this.animHeight = this.animTo;
         this.animRunning = false;
      }
      this.height = this.animHeight;

      // ---- settings fade animation ----
      double valueTarget = this.expanded ? 255.0 : 0.0;
      if (this.valueAnimDuration <= 0L || this.valueAnimTarget != valueTarget) {
         this.valueAnimFrom = this.valueAlpha;
         this.valueAnimStart = now;
         this.valueAnimDuration = this.expanded ? Math.max(1L, this.animDuration / 2L) : Math.max(1L, this.animDuration / 3L);
         this.valueAnimTarget = valueTarget;
      }
      double valueProgress = Math.min(1.0, (double)(now - this.valueAnimStart) / (double)Math.max(1L, this.valueAnimDuration));
      this.valueAlpha = this.valueAnimFrom + (this.valueAnimTarget - this.valueAnimFrom) * valueProgress;
      if (valueProgress >= 1.0) {
         this.valueAlpha = this.valueAnimTarget;
      }

      boolean hovering = this.visible
         && NewGuiRender.hover(x, y, WIDTH, HEADER - 3.0, mouseX, mouseY);
      double hoverTarget = hovering ? (this.mouseDown ? 35.0 : 20.0) : 0.0;
      if (this.hoverTo != hoverTarget) {
         this.hoverFrom = this.hoverAlpha;
         this.hoverStart = now;
         this.hoverDuration = 50L;
         this.hoverTo = hoverTarget;
      }
      double hoverProgress = Math.min(1.0, (double)(now - this.hoverStart) / (double)this.hoverDuration);
      this.hoverAlpha = this.hoverFrom + (this.hoverTo - this.hoverFrom) * hoverProgress;
      if (hoverProgress >= 1.0) {
         this.hoverAlpha = this.hoverTo;
      }

      if (!this.visible) {
         return;
      }

      int parentAlpha = NewGuiContext.opacity;
      boolean settingsShown = this.expanded || this.animRunning && this.height > HEADER + 0.5;
      boolean settingsVisible = !this.expanded || this.animRunning || this.valueAlpha > 0.5;

      // ---- header ----
      RenderUtil.drawRoundedRect(
         (float)x,
         (float)y,
         (float)(x + WIDTH),
         (float)(y + this.height),
         6.0F,
         1,
         NewGuiColors.withAlpha(NewGuiColors.OVERLAY.getRgb(), NewGuiColors.scaleAlpha(50, parentAlpha))
      );

      if (this.hoverAlpha > 0.5) {
         RenderUtil.drawRoundedRect(
            (float)x,
            (float)y,
            (float)(x + WIDTH),
            (float)(y + this.height),
            6.0F,
            1,
            NewGuiColors.withAlpha(java.awt.Color.BLACK.getRGB(), NewGuiColors.scaleAlpha((int)this.hoverAlpha, parentAlpha))
         );
      }

      CustomFontUtil font20 = NewGuiFonts.font(20);
      CustomFontUtil font15 = NewGuiFonts.font(15);
      String name = this.module.getModuleName();
      String description = this.module.getDescription();

      int nameColor = this.module.isToggled()
         ? NewGuiColors.withAlpha(NewGuiContext.accent, parentAlpha)
         : NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), NewGuiColors.scaleAlpha(200, parentAlpha));
      font20.drawString(name, x + 6.0, y + 8.0, nameColor);

      if (description != null && !description.isEmpty()) {
         font15.drawString(
            description,
            x + 6.0,
            y + 25.0,
            NewGuiColors.withAlpha(NewGuiColors.TEXT.getRgb(), NewGuiColors.scaleAlpha(70, parentAlpha))
         );
      }

      // ---- settings ----
      if (settingsShown && settingsVisible) {
         double settingY = y + HEADER + 1.0;
         int alpha = NewGuiColors.scaleAlpha((int)Math.max(0.0, Math.min(255.0, this.valueAlpha)), parentAlpha);
         if (alpha > 0) {
            for (Object object : this.components) {
               NewGuiValue component = (NewGuiValue)object;
               if (!component.isVisible()) {
                  continue;
               }
               component.draw(x + 6.0, settingY, alpha);
               settingY += component.getHeight();
            }
         }
      }
   }

   private double valueAnimTarget;

   public boolean click(double mouseX, double mouseY, int button) {
      if (!this.visible) {
         return false;
      }

      this.build();
      boolean overHeader = NewGuiRender.hover(this.rowX, this.rowY, WIDTH, HEADER - 3.0, mouseX, mouseY);
      if (overHeader) {
         this.mouseDown = true;
         double settingsHeight = this.computeTargetHeight() - HEADER;

         if (button == 0) {
            this.module.toggle();
            return true;
         }

         if (button == 1 && !this.components.isEmpty() && settingsHeight > 0.0) {
            this.expanded = !this.expanded;
            return true;
         }
      }

      if (this.expanded) {
         double settingY = this.rowY + HEADER + 1.0;
         int alpha = (int)Math.max(0.0, Math.min(255.0, this.valueAlpha));
         if (alpha > 0) {
            for (Object object : this.components) {
               NewGuiValue component = (NewGuiValue)object;
               if (!component.isVisible()) {
                  continue;
               }
               if (component.click(mouseX, mouseY, button)) {
                  return true;
               }
               settingY += component.getHeight();
            }
         }
      }

      return false;
   }

   public void release() {
      this.mouseDown = false;
      this.build();
      for (Object object : this.components) {
         ((NewGuiValue)object).release();
      }
   }

   public void key(char typedChar, int keyCode) {
      if (!this.expanded) {
         return;
      }
      this.build();
      for (Object object : this.components) {
         ((NewGuiValue)object).key(typedChar, keyCode);
      }
   }

   public boolean isExpanded() {
      return this.expanded;
   }

   public double getHeight() {
      return this.height;
   }

   public Module getModule() {
      return this.module;
   }

   public boolean isOverAnySetting(double mouseX, double mouseY) {
      if (!this.visible || !this.expanded) {
         return false;
      }
      double bottom = this.rowY + this.height;
      return mouseX >= this.rowX && mouseX <= this.rowX + WIDTH && mouseY >= this.rowY && mouseY <= bottom;
   }

   /** Alphabetical comparator used when the category list is built (Rise behavior). */
   public static Collator nameComparator() {
      return Collator.getInstance();
   }
}
