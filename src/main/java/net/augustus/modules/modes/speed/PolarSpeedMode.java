package net.augustus.modules.modes.speed;

import net.augustus.events.EventMotion;
import net.augustus.events.EventMoveInput;
import net.augustus.modules.movement.Speed;
import net.augustus.utils.RisePortUtil;

/**
 * Ported from Rise PolarSpeed (module/impl/movement/speed/PolarSpeed.java).
 * Same logic: timer 1.009, jump-alternating strafe with a small air drop on
 * the 5th air tick while an odd jump count is active, moveFlying nudge.
 * Mappings: tR -> RisePortUtil.getAirTicks(); RotationComponent.bd() is a
 * pure getter in Rise and is a no-op here; the odd-jump ChatUtil debug line
 * was dropped (debug output only).
 */
public class PolarSpeedMode extends SpeedMode {

   private int jumps = 0;

   public PolarSpeedMode(String name, Speed speed) {
      super(name, speed);
   }

   @Override
   public void onEnable() {
      this.jumps = 0;
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void onPreUpdate() {
      mc.timer.timerSpeed = 1.009F;
      if (!mc.thePlayer.onGround && mc.gameSettings.keyBindForward.isKeyDown()) {
         // Rise: RotationComponent.bd() - pure boolean getter, no rotation side effects.
      }
   }

   @Override
   public void onPostUpdate() {
   }

   @Override
   public void onMotion(EventMotion event) {
      int airTicks = RisePortUtil.getAirTicks();
      if (airTicks == 5 && this.jumps % 2 != 0) {
         mc.thePlayer.motionY -= 0.03;
      }
      if (mc.thePlayer.onGround) {
         mc.thePlayer.jump();
         this.jumps++;
      }
      RisePortUtil.moveFlying(0.002);
   }

   @Override
   public void onMoveEntity(net.augustus.events.EventMoveEntity event) {
   }

   @Override
   public void onPreMoveInput(EventMoveInput event) {
   }
}
