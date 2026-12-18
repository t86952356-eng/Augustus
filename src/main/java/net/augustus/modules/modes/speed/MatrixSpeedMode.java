package net.augustus.modules.modes.speed;

import net.augustus.events.EventMotion;
import net.augustus.events.EventMoveInput;
import net.augustus.modules.movement.Speed;
import net.augustus.utils.RisePortUtil;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;

/**
 * Ported from Rise MatrixSpeed (module/impl/movement/speed/MatrixSpeed.java).
 * Same logic: strafe floor, partial strafes on the first air tick and on
 * collision, damage-window strafe, sneak timer boost plus the unsneak
 * C06/C04/C06 bypass, forced ground jump and forced jump input.
 * Mappings: tR -> RisePortUtil.getAirTicks(); ae -> hurtResistantTime;
 * PlayerUtil.ae -> RisePortUtil.collidesAt; PacketUtil.sendNoEvent ->
 * sendQueue.addToSendQueueUnchecked; timer.dzD -> mc.timer.timerSpeed.
 * The "Timer Boost (on sneak)" value lives on the Speed module (project
 * pattern for per-mode settings) and is read through this.speed.
 */
public class MatrixSpeedMode extends SpeedMode {

   private int ticksSinceSneak = 0;

   public MatrixSpeedMode(String name, Speed speed) {
      super(name, speed);
   }

   @Override
   public void onEnable() {
      this.ticksSinceSneak = 0;
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void onPreUpdate() {
   }

   @Override
   public void onPostUpdate() {
   }

   @Override
   public void onMotion(EventMotion event) {
      // Rise PreMotion listener: forced jump while grounded.
      if (mc.thePlayer.onGround && !mc.thePlayer.isUsingItem()) {
         mc.thePlayer.jump();
         this.ticksSinceSneak++;
      }

      // Rise Strafe listener.
      boolean alignedToGrid = mc.thePlayer.posY % 0.015625 == 0.0;
      double currentSpeed = RisePortUtil.speed();
      if (alignedToGrid || currentSpeed < 0.2) {
         RisePortUtil.strafe();
      }
      if (currentSpeed < 0.195 && !mc.thePlayer.isUsingItem()) {
         RisePortUtil.strafe(0.195);
      }
      if (mc.thePlayer.onGround) {
         mc.thePlayer.motionX *= 1.001;
         mc.thePlayer.motionZ *= 1.001;
         RisePortUtil.strafe();
      }
      if (mc.thePlayer.hurtResistantTime > 1) {
         mc.thePlayer.motionY -= 0.00348;
      }
      if (RisePortUtil.getAirTicks() == 1) {
         RisePortUtil.partialStrafePercent(65.0);
      }
      if (RisePortUtil.collidesAt(mc.thePlayer.motionY)) {
         RisePortUtil.partialStrafePercent(65.0);
      }
      if (mc.thePlayer.hurtResistantTime < 12) {
         RisePortUtil.strafe();
      }
      RisePortUtil.useDiagonalSpeed();

      // Sneak handling + timer boost / unsneak bypass.
      if (mc.gameSettings.keyBindSneak.isKeyDown()) {
         this.ticksSinceSneak = 0;
         RisePortUtil.strafe(0.07);
         mc.timer.timerSpeed = (float) this.speed.matrixTimerBoostOnSneak.getValue();
      } else {
         this.ticksSinceSneak++;
         if (this.ticksSinceSneak == 1) {
            float yaw = mc.thePlayer.rotationYaw;
            float pitch = mc.thePlayer.rotationPitch;
            double x = mc.thePlayer.posX;
            double y = mc.thePlayer.posY;
            double z = mc.thePlayer.posZ;
            mc.thePlayer.sendQueue.addToSendQueueUnchecked(new C06PacketPlayerPosLook(x, y, z, yaw, pitch, false));
            mc.thePlayer.sendQueue.addToSendQueueUnchecked(new C04PacketPlayerPosition(x, y, z, false));
            mc.thePlayer.sendQueue.addToSendQueueUnchecked(new C06PacketPlayerPosLook(x, y, z, yaw, pitch, false));
         }
      }
   }

   @Override
   public void onMoveEntity(net.augustus.events.EventMoveEntity event) {
   }

   @Override
   public void onPreMoveInput(EventMoveInput event) {
      // Rise MoveInputEvent listener.
      event.setSneak(false);
      event.setJump(true);
   }
}
