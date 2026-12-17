package net.augustus.clickgui.newgui;

import java.io.IOException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.render.NewGUI;
import net.augustus.render.RenderUtil;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Main screen of the NewGUI. The panel (400x300, radius 12), the open/close
 * animation (scale + opacity, 300ms EASE_OUT_EXPO opening / 100ms linear
 * closing), the drag by the top 15px, the 200ms category crossfade with the
 * 400ms background flash and the sidebar all follow Rise's standard ClickGUI
 * (RiseClickGUI) pixel dimensions and timings.
 *
 * Rendering happens in standard scaled GUI coordinates (like Rise); the size
 * setting scales the whole panel around its center and mouse coordinates are
 * inverse-mapped, so hit testing always matches what is drawn.
 */
public class NewGuiScreen extends GuiScreen {

   public static final double PANEL_W = 400.0;
   public static final double PANEL_H = 300.0;
   public static final double ROUND = 12.0;
   public static final double ROW_GAP = 7.0;

   private final NewGUI newGui;

   private double panelX = -1.0;
   private double panelY = -1.0;
   private boolean dragging;
   private double dragOffsetX;
   private double dragOffsetY;

   private final NewGuiAnim scaleAnim = new NewGuiAnim(NewGuiAnim.Easing.EASE_OUT_EXPO, 300L);
   private final NewGuiAnim opacityAnim = new NewGuiAnim(NewGuiAnim.Easing.EASE_OUT_EXPO, 300L);
   private boolean closing;

   private final NewGuiSidebar sidebar = new NewGuiSidebar();
   private final NewGuiScroll scroll = new NewGuiScroll();

   private final List allRows = new ArrayList();
   private List currentRows = new ArrayList();
   private List prevRows = new ArrayList();
   private Categorys currentCategory;
   private Categorys prevCategory;
   private long switchTimer;

   private boolean rowsBuilt;

   public NewGuiScreen(NewGUI newGui) {
      this.newGui = newGui;
   }

   // ------------------------------------------------------------------
   // lifecycle
   // ------------------------------------------------------------------

   @Override
   public void initGui() {
      ScaledResolution sr = new ScaledResolution(this.mc);
      if (this.panelX < 0.0 || this.panelY < 0.0
         || this.panelX + PANEL_W > (double)sr.getScaledWidth()
         || this.panelY + PANEL_H > (double)sr.getScaledHeight()) {
         this.panelX = (double)sr.getScaledWidth() / 2.0 - PANEL_W / 2.0;
         this.panelY = (double)sr.getScaledHeight() / 2.0 - PANEL_H / 2.0;
      }

      this.closing = false;
      this.scaleAnim.setEasing(NewGuiAnim.Easing.EASE_OUT_EXPO);
      this.scaleAnim.setDuration(300L);
      this.scaleAnim.setValue(0.0);
      this.scaleAnim.animateTo(1.0);
      this.opacityAnim.setEasing(NewGuiAnim.Easing.EASE_OUT_EXPO);
      this.opacityAnim.setDuration(300L);
      this.opacityAnim.setValue(0.0);
      this.opacityAnim.animateTo(1.0);

      // Rise starts its switch timer 150ms in so the opening shows the flash
      this.switchTimer = System.currentTimeMillis() - 150L;

      this.buildRows();
      if (this.currentCategory == null) {
         for (Categorys category : Categorys.values()) {
            if (!category.hidden) {
               this.switchCategory(category);
               break;
            }
         }
      }

      Keyboard.enableRepeatEvents(true);
      net.minecraft.client.gui.GuiScreen.NO_TOGGLE_SCREENS.add(this);
   }

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
      this.dragging = false;
      this.releaseRows();
   }

   @Override
   public boolean doesGuiPauseGame() {
      return false;
   }

   private void buildRows() {
      if (this.rowsBuilt) {
         return;
      }
      this.rowsBuilt = true;
      this.allRows.clear();

      List modules = ClientManagers.moduleManager.getModules();
      List sorted = new ArrayList(modules);
      Collator collator = Collator.getInstance();
      sorted.sort((a, b) -> collator.compare(((Module)a).getModuleName(), ((Module)b).getModuleName()));

      for (Object object : sorted) {
         Module module = (Module)object;
         if (module.getCategorys() == null || module.getCategorys().hidden) {
            continue;
         }
         this.allRows.add(new NewGuiModuleRow(module));
      }
   }

   private void switchCategory(Categorys category) {
      if (category == this.currentCategory) {
         return;
      }
      this.prevCategory = this.currentCategory;
      this.prevRows = this.currentRows;
      this.currentCategory = category;
      this.currentRows = new ArrayList();
      for (Object object : this.allRows) {
         NewGuiModuleRow row = (NewGuiModuleRow)object;
         if (row.getModule().getCategorys() == category) {
            this.currentRows.add(row);
         }
      }
      this.sidebar.setSelected(category);
      this.switchTimer = System.currentTimeMillis();
      this.scroll.reset();
   }

   public void beginClosing() {
      if (this.closing) {
         return;
      }
      this.closing = true;
      this.dragging = false;
      this.scaleAnim.setEasing(NewGuiAnim.Easing.LINEAR);
      this.scaleAnim.setDuration(100L);
      this.scaleAnim.animateTo(0.0);
      this.opacityAnim.setEasing(NewGuiAnim.Easing.LINEAR);
      this.opacityAnim.setDuration(100L);
      this.opacityAnim.animateTo(0.0);
   }

   @Override
   public void updateScreen() {
      super.updateScreen();
      if (this.closing && this.scaleAnim.getValue() <= 0.005) {
         this.mc.displayGuiScreen(null);
      }
   }

   // ------------------------------------------------------------------
   // transform helpers
   // ------------------------------------------------------------------

   private double totalScale() {
      double size = this.newGui.getSize().getValue();
      return this.scaleAnim.getValue() * size;
   }

   private double translateX() {
      return (this.panelX + PANEL_W / 2.0) * (1.0 - this.totalScale());
   }

   private double translateY() {
      return (this.panelY + PANEL_H / 2.0) * (1.0 - this.totalScale());
   }

   /** Maps a screen (GUI unit) mouse position into base panel coordinates. */
   private double[] toBase(double mouseX, double mouseY) {
      double s = this.totalScale();
      if (s <= 0.0) {
         return new double[]{mouseX, mouseY};
      }
      return new double[]{(mouseX - this.translateX()) / s, (mouseY - this.translateY()) / s};
   }

   // ------------------------------------------------------------------
   // rendering
   // ------------------------------------------------------------------

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      double[] base = this.toBase((double)mouseX, (double)mouseY);
      double bx = base[0];
      double by = base[1];

      if (this.dragging) {
         this.panelX = bx + this.dragOffsetX;
         this.panelY = by + this.dragOffsetY;
      }

      double s = this.totalScale();
      double tx = this.translateX();
      double ty = this.translateY();
      int opacity = (int)(this.opacityAnim.getValue() * 255.0);

      // shared context
      NewGuiContext.mouseX = bx;
      NewGuiContext.mouseY = by;
      NewGuiContext.panelX = this.panelX;
      NewGuiContext.panelY = this.panelY;
      NewGuiContext.panelW = PANEL_W;
      NewGuiContext.panelH = PANEL_H;
      NewGuiContext.contentRight = this.panelX + PANEL_W - 4.0;
      NewGuiContext.accent = net.augustus.Augustus.getInstance().getClientColor();
      NewGuiContext.inputEnabled = !this.closing;
      NewGuiContext.opacity = Math.max(0, Math.min(255, opacity));

      this.scroll.update();

      GlStateManager.pushMatrix();
      GlStateManager.translate(tx, ty, 0.0);
      if (s != 1.0) {
         GlStateManager.scale(s, s, 1.0);
      }

      // ---- shadow / glow (shader free, GL4ES safe) ----
      float px = (float)this.panelX;
      float py = (float)this.panelY;
      if (this.newGui.getShadow().getValue() && opacity > 0) {
         NewGuiRender.dropShadow(px, py, (float)PANEL_W, (float)PANEL_H, (float)ROUND, 10, 6.0F, (int)(26.0 * this.opacityAnim.getValue()));
      }
      if (this.newGui.getGlow().getValue() && opacity > 0) {
         NewGuiRender.glow(px, py, (float)PANEL_W, (float)PANEL_H, (float)ROUND, NewGuiContext.accent, 8, 7.0F);
      }

      // ---- panel background ----
      RenderUtil.drawRoundedRect(
         px,
         py,
         (float)(this.panelX + PANEL_W),
         (float)(this.panelY + PANEL_H),
         (float)ROUND,
         1,
         NewGuiColors.BACKGROUND.rgbWithAlpha(Math.max(1, opacity))
      );

      // ---- clip everything to the panel ----
      double scX = this.panelX * s + tx + 1.0;
      double scY = this.panelY * s + ty + 1.0;
      double scX2 = (this.panelX + PANEL_W) * s + tx - 1.0;
      double scY2 = (this.panelY + PANEL_H) * s + ty - 1.0;
      GL_SCISSOR(true);
      RenderUtil.scissorRect((float)scX, (float)scY, (float)scX2, (float)scY2);

      // ---- category content (200ms crossfade) ----
      long switchElapsed = System.currentTimeMillis() - this.switchTimer;
      List rowsToDraw = switchElapsed < 200L && this.prevRows != null ? this.prevRows : this.currentRows;
      this.drawRows(rowsToDraw, bx, by, opacity);

      // ---- flash overlay covering the switch ----
      if (switchElapsed <= 400L) {
         double inner;
         if (switchElapsed < 200L) {
            inner = 255.0 - (double)switchElapsed * (255.0 / 200.0);
         } else {
            inner = (double)(switchElapsed - 200L) * (255.0 / 200.0);
         }
         int k = 255 - (int)Math.max(0.0, Math.min(255.0, inner));
         if (k > 0) {
            RenderUtil.drawRoundedRect(
               px,
               py,
               (float)(this.panelX + PANEL_W),
               (float)(this.panelY + PANEL_H),
               (float)ROUND,
               1,
               NewGuiColors.BACKGROUND.rgbWithAlpha(NewGuiColors.scaleAlpha(k, Math.max(1, opacity)))
            );
         }
      }

      // ---- sidebar on top ----
      this.sidebar.render(this.panelX, this.panelY, PANEL_H, bx, by);

      GL_SCISSOR(false);
      GlStateManager.popMatrix();

      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void drawRows(List rows, double bx, double by, int opacity) {
      if (rows == null || rows.isEmpty()) {
         return;
      }

      double rowsX = this.panelX + NewGuiSidebar.WIDTH + 8.0;
      double y = this.panelY + 7.0 + this.scroll.getScroll();
      double total = 0.0;
      for (Object object : rows) {
         NewGuiModuleRow row = (NewGuiModuleRow)object;
         row.draw(rowsX, y, bx, by);
         y += row.getHeight() + ROW_GAP;
         total += row.getHeight() + ROW_GAP;
      }

      this.scroll.setContentExtent(-total + PANEL_H - 7.0);
      if (rows == this.currentRows) {
         this.scroll.drawIndicator(this.panelX + PANEL_W - 4.0, this.panelY + 7.0, PANEL_H - 14.0);
      }
   }

   private static void GL_SCISSOR(boolean enable) {
      if (enable) {
         org.lwjgl.opengl.GL11.glEnable(3089);
      } else {
         org.lwjgl.opengl.GL11.glDisable(3089);
      }
   }

   // ------------------------------------------------------------------
   // input
   // ------------------------------------------------------------------

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.closing) {
         return;
      }

      double[] base = this.toBase((double)mouseX, (double)mouseY);
      double bx = base[0];
      double by = base[1];

      boolean overPanel = NewGuiRender.hover(this.panelX, this.panelY, PANEL_W, PANEL_H, bx, by);

      if (overPanel && NewGuiRender.hover(this.panelX, this.panelY, PANEL_W, 15.0, bx, by)) {
         this.dragging = true;
         this.dragOffsetX = this.panelX - bx;
         this.dragOffsetY = this.panelY - by;
         return;
      }

      if (overPanel) {
         if (this.sidebar.click(bx, by, mouseButton)) {
            return;
         }

         for (Object object : this.currentRows) {
            NewGuiModuleRow row = (NewGuiModuleRow)object;
            if (row.click(bx, by, mouseButton)) {
               return;
            }
         }
      } else {
         // clicks outside the panel still release any active drags
         this.releaseRows();
      }
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      this.dragging = false;
      this.releaseRows();
      super.mouseReleased(mouseX, mouseY, state);
   }

   private void releaseRows() {
      for (Object object : this.allRows) {
         ((NewGuiModuleRow)object).release();
      }
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.closing) {
         return;
      }

      if (keyCode == 1) {
         // Escape starts the close animation instead of vanishing instantly
         this.beginClosing();
         return;
      }

      for (Object object : this.currentRows) {
         ((NewGuiModuleRow)object).key(typedChar, keyCode);
      }
   }

   @Override
   public void handleKeyboardInput() throws IOException {
      super.handleKeyboardInput();
   }

   public boolean isClosing() {
      return this.closing;
   }

   public NewGUI getNewGuiModule() {
      return this.newGui;
   }
}
