package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.clickgui.newgui.NewGuiScreen;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;

/**
 * NewGUI module: opens the Rise style ClickGUI extracted from the Rise client
 * (see net.augustus.clickgui.newgui). While the module is enabled the screen
 * stays open; closing the screen (Escape or window close) toggles the module
 * off on the next tick, mirroring how the classic ClickGui module behaves.
 *
 * Settings:
 *  - Size:   scales the whole panel (0.70 - 1.40)
 *  - Shadow: soft drop shadow behind the panel (shader free, GL4ES safe)
 *  - Glow:   accent colored glow behind the panel (shader free, GL4ES safe)
 */
public class NewGUI extends Module implements TickListener {

   public final DoubleValue size;
   public final BooleanValue shadow;
   public final BooleanValue glow;
   /** Hidden preset index for the Theme category (-1 = client color, 0-9 = presets). */
   public final DoubleValue themePreset;
   private NewGuiScreen screen;

   public NewGUI() {
      super("NewGUI", "NewGUI", Color.BLACK, Categorys.RENDER);
      this.size = new DoubleValue(this, "Size", 1.0, 0.7, 1.4, 2);
      this.shadow = new BooleanValue(this, "Shadow", true);
      this.glow = new BooleanValue(this, "Glow", false);
      this.themePreset = new DoubleValue(this, "Theme", -1.0, -1.0, 9.0, 0).visibleWhen(() -> false);
      this.setToggleSoundEnabled(false);
   }

   public NewGuiScreen getScreen() {
      if (this.screen == null) {
         this.screen = new NewGuiScreen(this);
      }
      return this.screen;
   }

   public DoubleValue getSize() {
      return this.size;
   }

   public BooleanValue getShadow() {
      return this.shadow;
   }

   public BooleanValue getGlow() {
      return this.glow;
   }

   public DoubleValue getThemePreset() {
      return this.themePreset;
   }

   @Override
   public void onEnable() {
      if (mc.currentScreen instanceof NewGuiScreen) {
         return;
      }

      if (mc.thePlayer != null && mc.theWorld != null) {
         if (mc.currentScreen != null) {
            mc.thePlayer.closeScreen();
         }
         mc.displayGuiScreen(this.getScreen());
      }
   }

   @Override
   public void onDisable() {
      if (mc.currentScreen instanceof NewGuiScreen) {
         ((NewGuiScreen)mc.currentScreen).beginClosing();
      }
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(40);
   }

   @Override
   public void onTick() {
      if (!(mc.currentScreen instanceof NewGuiScreen) && this.isToggled()) {
         this.toggle();
      }
   }
}
