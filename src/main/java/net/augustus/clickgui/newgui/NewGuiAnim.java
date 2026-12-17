package net.augustus.clickgui.newgui;

/**
 * Time based value animation matching the behavior of Rise's
 * com.alan.clients.util.animation.Animation (target based, restarts from the
 * current value whenever the target or the duration changes).
 */
public final class NewGuiAnim {

   public enum Easing {
      LINEAR,
      EASE_OUT_EXPO,
      EASE_IN_EXPO
   }

   private Easing easing = Easing.LINEAR;
   private long duration = 300L;
   private double value;
   private double startValue;
   private double target;
   private long startTime;
   private boolean running;

   public NewGuiAnim(Easing easing, long duration) {
      this.easing = easing;
      this.duration = duration;
   }

   public NewGuiAnim() {
   }

   public void setEasing(Easing easing) {
      this.easing = easing;
   }

   public void setDuration(long duration) {
      if (this.duration != duration) {
         this.duration = Math.max(1L, duration);
         if (this.running) {
            this.startTime = System.currentTimeMillis();
            this.startValue = this.value;
         }
      }
   }

   /** Animates towards the given target (Rise's Animation.Q). */
   public void animateTo(double target) {
      if (!this.running || this.target != target) {
         this.target = target;
         this.startValue = this.value;
         this.startTime = System.currentTimeMillis();
         this.running = true;
      }
   }

   /** Instantly sets the value and the current target (Rise's Animation.setValue). */
   public void setValue(double value) {
      this.value = value;
      this.startValue = value;
      this.target = value;
      this.startTime = System.currentTimeMillis();
      this.running = false;
   }

   public double getValue() {
      if (this.running) {
         long elapsed = System.currentTimeMillis() - this.startTime;
         double progress = this.duration <= 0L ? 1.0 : Math.min(1.0, (double)elapsed / (double)this.duration);
         double eased = this.applyEasing(progress);
         this.value = this.startValue + (this.target - this.startValue) * eased;
         if (progress >= 1.0) {
            this.value = this.target;
            this.running = false;
         }
      }
      return this.value;
   }

   public boolean isFinished() {
      return !this.running;
   }

   public void reset() {
      this.running = false;
      this.value = 0.0;
      this.startValue = 0.0;
      this.target = 0.0;
      this.startTime = 0L;
   }

   private double applyEasing(double p) {
      switch (this.easing) {
         case EASE_OUT_EXPO:
            return p >= 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * p);
         case EASE_IN_EXPO:
            return p <= 0.0 ? 0.0 : Math.pow(2.0, 10.0 * (p - 1.0));
         case LINEAR:
         default:
            return p;
      }
   }
}
