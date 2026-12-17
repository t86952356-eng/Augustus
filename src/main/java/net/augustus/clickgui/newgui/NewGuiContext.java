package net.augustus.clickgui.newgui;

/**
 * Per frame context shared by every NewGUI component: mouse position in panel
 * space, panel bounds and the accent color. Set by NewGuiScreen before
 * rendering/handling input.
 */
public final class NewGuiContext {

   public static double mouseX;
   public static double mouseY;
   public static double panelX;
   public static double panelY;
   public static double panelW = 400.0;
   public static double panelH = 300.0;
   public static int accent;
   /** Right edge of the settings area, used as the click hit-box width. */
   public static double contentRight;
   /** Global opacity of the screen (0-255), driven by the open/close animation. */
   public static int opacity = 255;
   /** Secondary theme color (falls back to accent when no theme is applied). */
   public static int themeColor;
   /** True while the module settings area is being animated/clipped. */
   public static boolean inputEnabled = true;

   private NewGuiContext() {
   }

   public static double hitWidth(double fromX) {
      return Math.max(40.0, NewGuiContext.contentRight - fromX);
   }
}
