package net.augustus.clickgui.newgui;

import java.util.ArrayList;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.font.CustomFontUtil;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.render.RenderUtil;

/**
 * Left sidebar extracted from Rise's SidebarCategory + CategoryComponent:
 * a 100px wide SECONDARY panel (rounded on the left corners only), the client
 * name in 32px Product Sans with the version next to it in the accent color,
 * and one category pill per category (15px tall, radius 5, accent background
 * while selected, label fading 200 -> 255). The whole sidebar fades in at
 * 2 alpha units per millisecond exactly like Rise.
 */
public final class NewGuiSidebar {

   public static final double WIDTH = 100.0;

   private final List pills = new ArrayList();
   private double alpha;
   private long lastTime;
   private Categorys selected;
   private boolean themeSelected;

   public NewGuiSidebar() {
   }

   private static final class Pill {
      Categorys category;
      boolean theme;
      double x;
      double y;
      double w;
      boolean selected;
      long animStart;
      boolean animPrev;
      double animValue;
   }

   public void render(double panelX, double panelY, double panelH, double mouseX, double mouseY) {
      long now = System.currentTimeMillis();
      if (this.lastTime == 0L) {
         this.lastTime = now;
      }
      long dt = Math.min(now - this.lastTime, 100L);
      this.lastTime = now;

      // sidebar background (Rise: SECONDARY with animated alpha)
      this.alpha = Math.min(255.0, this.alpha + (double)dt * 2.0);
      int bgAlpha = (int)Math.min(this.alpha, (double)NewGuiContext.opacity);
      RenderUtil.drawRoundedRect(
         (float)panelX,
         (float)panelY,
         (float)(panelX + WIDTH),
         (float)(panelY + panelH),
         12.0F,
         1,
         true,
         false,
         true,
         false,
         NewGuiColors.SECONDARY.rgbWithAlpha(bgAlpha)
      );

      // ---- title ----
      CustomFontUtil font32 = NewGuiFonts.font(32);
      CustomFontUtil font16 = NewGuiFonts.font(16);
      String title = Augustus.getInstance().getName();
      String version = Augustus.getInstance().getVersion();
      double titleX = panelX + 14.0;
      double titleY = panelY + 24.75 - (double)font32.getFontHeight() / 2.0 + 2.0;
      font32.drawString(title, titleX, titleY, NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), bgAlpha));
      font16.drawString(
         version,
         titleX + (double)font32.getStringWidth(title),
         titleY,
         NewGuiColors.withAlpha(NewGuiContext.accent, (int)Math.min(this.alpha, 200.0))
      );

      // ---- category pills ----
      this.buildPills();
      double offset = 10.0;
      for (Object object : this.pills) {
         Pill pill = (Pill)object;
         offset += 19.5;
         pill.x = panelX + 10.0;
         pill.y = panelY + offset + 16.0;

         if (pill.selected != pill.animPrev) {
            pill.animStart = now;
            pill.animPrev = pill.selected;
         }
         double progress = Math.min(1.0, (double)(now - pill.animStart) / 200.0);
         pill.animValue = pill.selected ? 255.0 * progress : 255.0 * (1.0 - progress);

         CustomFontUtil font = NewGuiFonts.font(16);
         String pillLabel = pill.theme ? "Theme" : pill.category.name();
         double labelW = (double)font.getStringWidth(pillLabel);
         pill.w = labelW + 16.0;

         int pillAlpha = (int)Math.min(pill.animValue, this.alpha);
         if (pillAlpha > 0) {
            if (pill.selected && NewGuiContext.themeColor != NewGuiContext.accent) {
               // active Theme preset: the selected pill fades from color A to B
               NewGuiRender.gradientRect(
                  (float)pill.x,
                  (float)(pill.y - 5.5),
                  (float)(pill.x + pill.w),
                  (float)(pill.y - 5.5 + 15.0),
                  NewGuiColors.withAlpha(NewGuiContext.accent, pillAlpha),
                  NewGuiColors.withAlpha(NewGuiContext.themeColor, pillAlpha),
                  true
               );
            } else {
               java.awt.Color accent = new java.awt.Color(NewGuiContext.accent, true);
               java.awt.Color pillColor = new java.awt.Color(
                  (int)(accent.getRed() * 0.75),
                  (int)(accent.getGreen() * 0.75),
                  (int)(accent.getBlue() * 0.75),
                  pillAlpha
               );
               RenderUtil.drawRoundedRect(
                  (float)pill.x,
                  (float)(pill.y - 5.5),
                  (float)(pill.x + pill.w),
                  (float)(pill.y - 5.5 + 15.0),
                  5.0F,
                  1,
                  pillColor.getRGB()
               );
            }
         }

         int labelAlpha = (int)Math.min(pill.selected ? 255.0 : 200.0, (double)bgAlpha);
         double labelX = pill.x + pill.animValue / 80.0 + 3.0;
         double labelY = pill.y - 5.5 + 7.5 - (double)font.getFontHeight() / 2.0;
         font.drawString(pillLabel, labelX, labelY, NewGuiColors.rgbWithAlpha(NewGuiColors.TEXT.getRgb(), labelAlpha));
      }
   }

   private void buildPills() {
      int expected = 0;
      for (Categorys category : Categorys.values()) {
         if (!category.hidden) {
            expected++;
         }
      }
      expected++; // the Theme entry at the end
      if (this.pills.size() == expected) {
         return;
      }
      this.pills.clear();
      for (Categorys category : Categorys.values()) {
         if (category.hidden) {
            continue;
         }
         Pill pill = new Pill();
         pill.category = category;
         pill.selected = category == this.selected && !this.themeSelected;
         this.pills.add(pill);
      }
      Pill themePill = new Pill();
      themePill.theme = true;
      themePill.selected = this.themeSelected;
      this.pills.add(themePill);
   }

   public boolean click(double mouseX, double mouseY, int button) {
      if (button != 0 || this.alpha <= 0.0) {
         return false;
      }

      this.buildPills();
      for (Object object : this.pills) {
         Pill pill = (Pill)object;
         if (NewGuiRender.hover(pill.x - 4.0, pill.y - 5.0, pill.w + 8.0, 22.0, mouseX, mouseY)) {
            if (pill.theme) {
               this.setThemeSelected();
            } else {
               this.setSelected(pill.category);
            }
            return true;
         }
      }
      return false;
   }

   public void setSelected(Categorys category) {
      this.selected = category;
      this.themeSelected = false;
      this.buildPills();
      for (Object object : this.pills) {
         Pill pill = (Pill)object;
         pill.selected = !pill.theme && pill.category == category;
      }
   }

   public void setThemeSelected() {
      this.themeSelected = true;
      this.selected = null;
      this.buildPills();
      for (Object object : this.pills) {
         ((Pill)object).selected = ((Pill)object).theme;
      }
   }

   public boolean isThemeSelected() {
      return this.themeSelected;
   }

   public Categorys getSelected() {
      return this.selected;
   }

   /** Returns true when the given point is inside the sidebar strip. */
   public boolean contains(double mouseX, double mouseY, double panelX, double panelY, double panelH) {
      return NewGuiRender.hover(panelX, panelY, WIDTH, panelH, mouseX, mouseY);
   }

   public List getPills() {
      return this.pills;
   }
}
