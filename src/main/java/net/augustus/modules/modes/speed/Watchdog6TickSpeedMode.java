package net.augustus.modules.modes.speed;

import net.augustus.events.EventMotion;
import net.augustus.events.EventMoveInput;
import net.augustus.events.EventPacket;
import net.augustus.modules.movement.Speed;
import net.augustus.utils.RisePortUtil;
import net.minecraft.block.BlockStairs;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

/**
 * Ported from Rise Watchdog6TickSpeed (module/impl/movement/speed/Watchdog6TickSpeed.java).
 * Same logic: the damage-anchored tickCounter phase machine (hurtTime == 9
 * arms it at 23), main post-damage strafe phases keyed off air ticks 0-5,
 * the grounded fallback strafe, jump-motion override (0.4 vs 0.42), the
 * horizontal freeze window (ticks 8-22), jump-input suppression in that
 * window, stair detection, and the 0.2/0.6 step-height cycle.
 * Mappings: tR -> RisePortUtil.getAirTicks(); csk -> hurtResistantTime
 * (post-damage window > 5); MoveEvent.setPosX/PosZ(0) -> horizontal motion
 * frozen around move processing (saved and zeroed before the move, restored
 * after, so the position does not change but velocity is preserved);
 * PreMotion setPosY/setOnGround -> EventMotion position/onGround adjust;
 * JumpEvent.setJumpMotion -> motionY override right after jump();
 * PlayerUtil.p/vk/a -> RisePortUtil helpers; debug ChatUtil lines dropped.
 */
public class Watchdog6TickSpeedMode extends SpeedMode {

   public static int tickCounter;
   private boolean onStairs = false;
   private double startPosX;
   private double startPosY;
   private double startPosZ;
   private double startYaw;
   private double startPitch;
   private double enableY;
   private double frozenMotionX;
   private double frozenMotionZ;
   private boolean freezeActive = false;

   public Watchdog6TickSpeedMode(String name, Speed speed) {
      super(name, speed);
   }

   @Override
   public void onEnable() {
      this.startYaw = mc.thePlayer.rotationYaw;
      this.startPitch = mc.thePlayer.rotationPitch;
      tickCounter = 0;
      mc.thePlayer.rotationYaw = (float) this.startYaw;
      if (mc.thePlayer.onGround) {
         mc.thePlayer.jump();
         this.applyJumpMotion();
      } else {
         mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("start on the ground"));
         this.speed.toggle();
         return;
      }
      this.startPosX = mc.thePlayer.posX;
      this.startPosY = mc.thePlayer.posY;
      this.startPosZ = mc.thePlayer.posZ;
      this.enableY = mc.thePlayer.posY;
      this.onStairs = false;
      this.freezeActive = false;
   }

   @Override
   public void onDisable() {
      double deltaX = mc.thePlayer.posX - this.startPosX;
      double deltaY = mc.thePlayer.posY - this.startPosY;
      double deltaZ = mc.thePlayer.posZ - this.startPosZ;
      // Rise prints the distance to chat here; debug output dropped.
      double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
      if (mc.thePlayer.onGround) {
         RisePortUtil.stop();
      }
      mc.thePlayer.stepHeight = 0.6F;
      if (this.freezeActive) {
         mc.thePlayer.motionX = this.frozenMotionX;
         mc.thePlayer.motionZ = this.frozenMotionZ;
         this.freezeActive = false;
      }
   }

   @Override
   public void onPreUpdate() {
   }

   @Override
   public void onPostUpdate() {
      // Rise PostStrafe listener: reverse-strafe correction.
      double moveDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(RisePortUtil.directionRadians()));
      double motionDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);
      if (RisePortUtil.angleDifference(moveDir, motionDir) > 90.0) {
         RisePortUtil.strafeAtAngle(RisePortUtil.speed(), (float) motionDir - 180.0F);
      }
   }

   @Override
   public void onMotion(EventMotion event) {
      // Restore the previous tick's frozen horizontal motion before phases run.
      if (this.freezeActive) {
         mc.thePlayer.motionX = this.frozenMotionX;
         mc.thePlayer.motionZ = this.frozenMotionZ;
         this.freezeActive = false;
      }

      // Rise PreMotion listener: tick counter + ground-position injection.
      tickCounter++;
      if (tickCounter < 23) {
         if (mc.thePlayer.onGround && tickCounter > 3) {
            double injected = tickCounter % 2 != 0 ? 0.296875 : 0.001;
            event.setY(event.getY() + injected);
            event.setOnGround(false);
         }
      } else if (mc.thePlayer.onGround) {
         event.setY(event.getY() + 0.001);
      }

      // Rise Strafe listener: stair scan + the two phase branches.
      if (mc.thePlayer.onGround) {
         this.onStairs = false;
      }
      AxisAlignedBB bb = mc.thePlayer.getEntityBoundingBox();
      for (double x = bb.minX; x < bb.maxX && !this.onStairs; x += 0.3) {
         for (double z = bb.minZ; z < bb.maxZ; z += 0.3) {
            BlockPos pos = new BlockPos(x, bb.minY - 0.05, z);
            if (mc.theWorld.getBlockState(pos).getBlock() instanceof BlockStairs) {
               this.onStairs = true;
               break;
            }
         }
      }

      double moveDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(RisePortUtil.directionRadians()));
      double motionDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);

      if (mc.thePlayer.hurtTime == 9 && tickCounter < 23) {
         tickCounter = 23;
      }

      int airTicks = RisePortUtil.getAirTicks();
      boolean recentDamage = mc.thePlayer.hurtResistantTime > 5;

      if (tickCounter > 24 && !this.onStairs && recentDamage) {
         if (airTicks == 0) {
            if (tickCounter <= 48 && (mc.thePlayer.isPotionActive(Potion.moveSpeed) || tickCounter <= 66)) {
               RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() - 0.01);
            } else {
               RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
            }
            if (mc.thePlayer.onGround) {
               mc.thePlayer.jump();
               this.applyJumpMotion();
            }
         }
         if (airTicks == 1) {
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
               && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
               RisePortUtil.strafe(0.48);
            } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
               && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
               // Unreachable in Rise as well (duplicate condition, kept verbatim).
               RisePortUtil.strafe(0.4);
            } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
               && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 == 1) {
               RisePortUtil.strafe(0.405);
            } else {
               RisePortUtil.strafe(0.33);
            }
            mc.thePlayer.motionY = 0.31;
         }
         if (airTicks == 2) {
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
               mc.thePlayer.motionX *= 1.005;
               mc.thePlayer.motionZ *= 1.005;
            }
            mc.thePlayer.motionY -= 0.11;
         }
         if (airTicks == 3) {
            mc.thePlayer.motionY -= 0.22;
         }
         if (airTicks == 4) {
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
               if (tickCounter > 66) {
                  mc.thePlayer.motionX *= 1.01;
                  mc.thePlayer.motionZ *= 1.01;
               }
            } else {
               mc.thePlayer.motionX *= 1.005;
               mc.thePlayer.motionZ *= 1.005;
            }
         }
         if (airTicks == 5 && RisePortUtil.collidesAt(mc.thePlayer.motionY * 2.0)) {
            mc.thePlayer.motionY += 0.085;
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
               if (tickCounter > 66) {
                  RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() * 1.069);
               }
            } else {
               RisePortUtil.strafe();
            }
         }
         if (RisePortUtil.blockAt(0.0, mc.thePlayer.motionY, 0.0) != Blocks.air) {
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
               if (tickCounter > 66) {
                  RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() * 1.059);
               }
            } else {
               RisePortUtil.strafe();
            }
         }
         mc.thePlayer.stepHeight = 0.2F;
         if (RisePortUtil.speed() < 0.125) {
            RisePortUtil.strafe(0.125);
         }
         if (RisePortUtil.angleDifference(moveDir, motionDir) > 40.0 && mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            mc.thePlayer.motionX *= 0.74;
            mc.thePlayer.motionZ *= 0.74;
         }
      }

      if (tickCounter < 8 || this.onStairs || mc.thePlayer.hurtResistantTime < 6) {
         if (mc.thePlayer.onGround) {
            mc.thePlayer.jump();
            this.applyJumpMotion();
         }
         if (mc.thePlayer.onGround && !mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() - 0.01);
         } else if (mc.thePlayer.onGround) {
            RisePortUtil.strafe(0.26);
         }
         if (RisePortUtil.speed() < 0.125) {
            RisePortUtil.strafe(0.125);
         }
         if (airTicks == 1) {
            RisePortUtil.strafe();
            mc.thePlayer.motionY += 0.057F;
         }
         if (airTicks == 3) {
            mc.thePlayer.motionY -= 0.1309F;
         }
         if (airTicks == 4) {
            mc.thePlayer.motionY -= 0.2F;
         }
      }

      if (tickCounter == 24) {
         RisePortUtil.strafe(0.125);
      }

      // Rise MoveEvent listener: freeze horizontal movement for ticks 8-22.
      // Save the post-phase motion, zero it so the move run produces no
      // horizontal displacement; the next tick restores it before phases.
      if (tickCounter < 23 && tickCounter > 7) {
         this.frozenMotionX = mc.thePlayer.motionX;
         this.frozenMotionZ = mc.thePlayer.motionZ;
         mc.thePlayer.motionX = 0.0;
         mc.thePlayer.motionZ = 0.0;
         this.freezeActive = true;
      }
   }

   @Override
   public void onMoveEntity(net.augustus.events.EventMoveEntity event) {
   }

   @Override
   public void onPreMoveInput(EventMoveInput event) {
   }

   @Override
   public void onPostMoveInput(EventMoveInput event) {
      // Rise MoveInputEvent listener: suppress jump during the freeze window.
      if (tickCounter < 23 && tickCounter > 7) {
         event.setJump(false);
      }
   }

   @Override
   public void onReadPacket(EventPacket event) {
      // Rise's packet listener for this mode is an empty switch (no-op).
   }

   /** Rise JumpEvent listener: post-damage jump uses 0.4 instead of 0.42. */
   private void applyJumpMotion() {
      if (tickCounter >= 23 && tickCounter >= 8 && !this.onStairs && mc.thePlayer.hurtResistantTime >= 6) {
         mc.thePlayer.motionY = 0.4F;
      } else {
         mc.thePlayer.motionY = 0.42F;
      }
   }
}
