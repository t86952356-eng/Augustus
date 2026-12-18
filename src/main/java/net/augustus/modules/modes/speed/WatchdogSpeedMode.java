package net.augustus.modules.modes.speed;

import net.augustus.ClientManagers;
import net.augustus.events.EventMotion;
import net.augustus.events.EventMoveInput;
import net.augustus.modules.movement.Speed;
import net.augustus.utils.RisePortUtil;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;

/**
 * Ported from Rise WatchdogSpeed (module/impl/movement/speed/WatchdogSpeed.java).
 * Same logic: the three strafe subtypes (Strafe / Low Strafe / NCP Strafe),
 * damage-strafe and damage-boost handling, ice, collision bookkeeping, web
 * handling, glide strafe phases, friction override and the friction full
 * disabler, jump suppression through move input, and the enable/disable
 * behavior.
 * Mappings: tR -> RisePortUtil.getAirTicks(); ae -> hurtResistantTime;
 * cqL -> hurtTime; Zl -> RisePortUtil.getSetbackTicks(); MoveUtil.* ->
 * RisePortUtil.*; crz-lastTickPosY -> prevPosY-lastTickPosY; bjQ writes
 * dropped (custom Rise field with no vanilla equivalent, reads elsewhere are
 * mapped to MoveUtil-style direction logic); InventoryMove / WatchdogBypass /
 * WatchdogTower / BadPacketsComponent / FallDistanceComponent cross-deps
 * dropped (not present in this project - the pendingToggle keyboard path and
 * debug ChatUtil lines are inert/removed); the chest-open block is inert
 * because pendingToggle is only set by the dropped keyboard listener.
 * Settings live on the Speed module (project pattern), read via this.speed.
 */
public class WatchdogSpeedMode extends SpeedMode {

   public static boolean damageBoostEnabled = false;
   public static boolean damageStrafeEnabled = false;
   public static boolean pendingToggle = false;

   private boolean onIce = false;
   private boolean onUnevenGround = false;
   private boolean scaffoldActive = false;
   private boolean appliedGlideBoost = false;
   private boolean liftBoosted = false;
   private double motionDelta;
   private int collisionExpireTick;
   private boolean suppressBoost;
   private boolean verticallyBlocked;
   private boolean recentlyCollided;

   public WatchdogSpeedMode(String name, Speed speed) {
      super(name, speed);
   }

   private boolean isScaffoldEnabled() {
      return ClientManagers.moduleManager.scaffold.isToggled();
   }

   private String getType() {
      return this.speed.watchdogType.getSelectedValue();
   }

   /** Rise JumpEvent listener: no jump in lava/web, alternate motion on Low Strafe. */
   private void doJump() {
      if (mc.thePlayer.isInLava() || mc.thePlayer.isInWeb()) {
         return;
      }
      mc.thePlayer.jump();
      if (!this.suppressBoost && "Low Strafe".equals(this.getType()) && this.speed.watchdogAlternateMotion.getValue()) {
         mc.thePlayer.motionY = 0.42001F;
      } else if ("Low Strafe".equals(this.getType()) && this.speed.watchdogAlternateMotion.getValue()) {
         mc.thePlayer.motionY = 0.42001F;
      }
   }

   @Override
   public void onEnable() {
      pendingToggle = false;
      this.onUnevenGround = false;
      this.liftBoosted = false;
      this.appliedGlideBoost = false;
      if (RisePortUtil.getAirTicks() > 2) {
         this.suppressBoost = true;
      }
      this.recentlyCollided = false;
      this.onIce = false;
      this.scaffoldActive = false;
      this.verticallyBlocked = false;
   }

   @Override
   public void onDisable() {
      if (this.isScaffoldEnabled()) {
         mc.thePlayer.motionX *= 0.85;
         mc.thePlayer.motionZ *= 0.85;
      }
      if (this.isScaffoldEnabled() && mc.gameSettings.keyBindJump.isKeyDown() && !mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
         RisePortUtil.strafe(0.355);
      }
      this.suppressBoost = false;
      this.onIce = false;
   }

   @Override
   public void onPreUpdate() {
   }

   @Override
   public void onPostUpdate() {
      // Rise PostStrafe listener: reverse-strafe correction + damage strafe blend.
      if (mc.thePlayer.hurtResistantTime > 1 || !this.speed.watchdogDamageBoost.getValue() && RisePortUtil.getAirTicks() < 12) {
         double moveDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(RisePortUtil.directionRadians()));
         double motionDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);
         boolean airStrafe = this.speed.watchdogAirStrafe.getValue();
         boolean isStrafeType = "Strafe".equals(this.getType());
         if (airStrafe && isStrafeType) {
            if (RisePortUtil.angleDifference(moveDir, motionDir) > 90.0) {
               RisePortUtil.strafeAtAngle(RisePortUtil.speed(), (float) motionDir - 180.0F);
            } else if (this.speed.watchdogDamageStrafe.getValue() && mc.thePlayer.hurtResistantTime > 20) {
               double oldX = mc.thePlayer.motionX;
               double oldZ = mc.thePlayer.motionZ;
               RisePortUtil.strafe();
               mc.thePlayer.motionZ = (mc.thePlayer.motionZ * 3.0 + oldZ * 1.0) / 4.0;
               mc.thePlayer.motionX = (mc.thePlayer.motionX * 3.0 + oldX * 1.0) / 4.0;
            }
         } else if (airStrafe) {
            if (RisePortUtil.angleDifference(moveDir, motionDir) > 90.0) {
               RisePortUtil.strafeAtAngle(RisePortUtil.speed(), (float) motionDir - 180.0F);
            } else if (this.speed.watchdogDamageStrafe.getValue() && mc.thePlayer.hurtResistantTime > 20) {
               double oldX = mc.thePlayer.motionX;
               double oldZ = mc.thePlayer.motionZ;
               RisePortUtil.strafe();
               mc.thePlayer.motionZ = (mc.thePlayer.motionZ * 3.0 + oldZ * 1.0) / 4.0;
               mc.thePlayer.motionX = (mc.thePlayer.motionX * 3.0 + oldX * 1.0) / 4.0;
            }
         }
      }
   }

   @Override
   public void onMotion(EventMotion event) {
      damageBoostEnabled = this.speed.watchdogDamageBoost.getValue();
      damageStrafeEnabled = this.speed.watchdogDamageStrafe.getValue();

      // Rise PreMotion block: strafe on damage, collision/ice/uneven/web state.
      if (RisePortUtil.isMoving()) {
         if (mc.thePlayer.hurtResistantTime < 10 && this.speed.watchdogDamageStrafe.getValue()) {
            RisePortUtil.strafe();
         } else if (mc.thePlayer.hurtResistantTime == 1) {
            RisePortUtil.strafe();
         }
      } else if (mc.thePlayer.hurtResistantTime == 1) {
         mc.thePlayer.motionX *= -1.0;
         mc.thePlayer.motionZ *= -1.0;
      }

      if (mc.thePlayer.isInWater() && mc.thePlayer.isInWeb() && mc.thePlayer.isInLava()) {
         this.suppressBoost = true;
      } else {
         if (this.isScaffoldEnabled()) {
            this.scaffoldActive = true;
         }
         if (mc.thePlayer.isCollidedHorizontally || RisePortUtil.getSetbackTicks() < 2) {
            this.recentlyCollided = true;
            this.collisionExpireTick = mc.thePlayer.ticksExisted + 9;
         }
         if (!mc.thePlayer.isCollidedHorizontally && mc.thePlayer.ticksExisted > this.collisionExpireTick) {
            this.recentlyCollided = false;
            this.verticallyBlocked = false;
         }
         net.minecraft.block.Block underBlock = RisePortUtil.blockAt(0.0, -1.0, 0.0);
         if (underBlock == Blocks.packed_ice || underBlock == Blocks.ice) {
            this.onIce = true;
         } else if (RisePortUtil.getAirTicks() > 1) {
            this.onIce = false;
         }
         if (mc.thePlayer.onGround) {
            this.appliedGlideBoost = false;
         }
         if (RisePortUtil.blockAt(0.0, mc.thePlayer.motionY, 0.0) != Blocks.air) {
            this.suppressBoost = false;
         }
         if (mc.thePlayer.isCollidedVertically
            && !mc.thePlayer.onGround
            && "Low Strafe".equals(this.getType())
            && RisePortUtil.collidesExpanded(2.0, true)) {
            this.suppressBoost = true;
         }

         double posY = event.getY();
         if (Math.abs(posY - Math.round(posY)) > 0.0325 && mc.thePlayer.onGround) {
            this.onUnevenGround = true;
         } else if (mc.thePlayer.onGround) {
            this.onUnevenGround = false;
         }

         if (mc.thePlayer.isInWeb()) {
            mc.thePlayer.motionY = -0.0784000015258789;
            RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() * 3.1);
         }
         if (mc.thePlayer.isInWeb()
            && mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 1
            && !mc.thePlayer.onGround) {
            RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() * 3.8);
         }
         if (mc.thePlayer.isInWeb()
            && mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2
            && !mc.thePlayer.onGround) {
            RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance() * 4.0);
         }
      }

      // Rise Strafe listener.
      if (mc.thePlayer.hurtTime > 1 && this.isScaffoldEnabled() && mc.thePlayer.ticksExisted % 3 == 1) {
         RisePortUtil.stop();
      } else {
         String type = this.getType();
         if (mc.thePlayer.hurtResistantTime < 2 && this.speed.watchdogDamageStrafe.getValue() && !"Strafe".equals(type)) {
            this.suppressBoost = true;
         }
         if (mc.thePlayer.hurtResistantTime < 20 && this.speed.watchdogDamageStrafe.getValue()) {
            RisePortUtil.partialStrafePercent(100.0);
         }
         if (mc.thePlayer.isInWater() && mc.thePlayer.isInWeb() && mc.thePlayer.isInLava()) {
            this.suppressBoost = true;
         } else {
            if (this.isScaffoldEnabled() && mc.thePlayer.isPotionActive(Potion.moveSpeed) && mc.gameSettings.keyBindJump.isKeyDown()) {
               this.recentlyCollided = true;
               this.collisionExpireTick = mc.thePlayer.ticksExisted + 8;
            }

            // Rise chest-open / InventoryMove / WatchdogBypass block dropped:
            // those modules are absent and pendingToggle is only set by the
            // dropped keyboard listener, so it stays false here.

            int airTicks = RisePortUtil.getAirTicks();
            if ("Strafe".equals(type)) {
               this.strafeSubtype(airTicks);
            } else if ("NCP Strafe".equals(type)) {
               this.ncpSubtype(airTicks);
            } else {
               this.lowStrafeSubtype(airTicks);
            }
         }
      }
   }

   /** Rise case "Strafe". */
   private void strafeSubtype(int airTicks) {
      if (mc.thePlayer.onGround && this.suppressBoost) {
         mc.thePlayer.motionY = 0.42;
      }
      if (mc.thePlayer.onGround && !mc.thePlayer.isPotionActive(Potion.moveSpeed) && RisePortUtil.isMoving() && !this.recentlyCollided) {
         RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
         this.doJump();
      } else if (mc.thePlayer.onGround && RisePortUtil.isMoving() && !this.recentlyCollided) {
         RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
         this.doJump();
      } else if (mc.thePlayer.onGround && RisePortUtil.isMoving()) {
         RisePortUtil.strafe(RisePortUtil.baseGroundSpeed());
         this.doJump();
      }

      if (airTicks == 1
         && mc.thePlayer.prevPosY - mc.thePlayer.lastTickPosY > -0.43
         && !this.suppressBoost
         && !this.recentlyCollided) {
         if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
            RisePortUtil.strafe(0.48);
         } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 == 1) {
            RisePortUtil.strafe(0.4);
         } else {
            RisePortUtil.strafe(0.33);
         }
         RisePortUtil.strafe();
      }

      if (airTicks == 2 && this.speed.watchdogAirStrafe.getValue() && !this.suppressBoost) {
         double oldX = mc.thePlayer.motionX;
         double oldZ = mc.thePlayer.motionZ;
         mc.thePlayer.motionZ = (mc.thePlayer.motionZ * 1.0 + oldZ * 2.0) / 3.0;
         mc.thePlayer.motionX = (mc.thePlayer.motionX * 1.0 + oldX * 2.0) / 3.0;
         double combined = Math.sqrt(mc.thePlayer.motionX * mc.thePlayer.motionX + mc.thePlayer.motionZ * mc.thePlayer.motionZ);
         if (combined < RisePortUtil.getAllowedHorizontalDistance() - 0.05 || mc.thePlayer.motionX == 0.0 || mc.thePlayer.motionZ == 0.0) {
            // No-op in Rise (empty body kept for parity).
         }
      }

      if (!this.recentlyCollided
         && (airTicks == 2 || airTicks == 3 || airTicks == 4 || airTicks == 5 || airTicks == 6 || airTicks == 7 || airTicks == 8)
         && this.speed.watchdogAirStrafe.getValue()) {
         // No-op in Rise (empty body kept for parity).
      }

      if (airTicks == 8 && RisePortUtil.blockAt(0.0, mc.thePlayer.motionY * 4.7, 0.0) != Blocks.air) {
         mc.thePlayer.motionZ *= 1.001;
         mc.thePlayer.motionX *= 1.001;
      }

      double moveDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(RisePortUtil.directionRadians()));
      double motionDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);
      double angleDelta = Math.abs(moveDir - motionDir);
      double delta = Math.hypot(
         mc.thePlayer.motionX - (mc.thePlayer.posX - mc.thePlayer.prevPosX),
         mc.thePlayer.motionZ - (mc.thePlayer.posZ - mc.thePlayer.prevPosZ));
      boolean flag1;
      if (!(angleDelta < 2.0)
         && !(RisePortUtil.angleDifference(moveDir, motionDir) > 90.0)
         && !pendingToggle
         && !(delta < 0.0125)) {
         flag1 = true;
      } else {
         flag1 = false;
      }

      if (airTicks == 9 && RisePortUtil.blockAt(0.0, mc.thePlayer.motionY * 3.5, 0.0) != Blocks.air) {
         if (!this.suppressBoost) {
            mc.thePlayer.motionZ *= 1.003;
            mc.thePlayer.motionX *= 1.003;
            if (this.speed.watchdogAlwaysGlideStrafe.getValue() || flag1) {
               mc.thePlayer.motionY += 0.075;
               RisePortUtil.strafe();
            }
         }
         if (this.speed.watchdogAlwaysGlideStrafe.getValue()
            && !this.recentlyCollided
            && (Math.sqrt(mc.thePlayer.motionX * mc.thePlayer.motionX + mc.thePlayer.motionZ * mc.thePlayer.motionZ)
               < RisePortUtil.getAllowedHorizontalDistance() - 0.02
               || mc.thePlayer.motionX == 0.0
               || mc.thePlayer.motionZ == 0.0)
            && !this.suppressBoost) {
            // No-op in Rise (empty body kept for parity).
         }
      }

      if (airTicks == 10 && RisePortUtil.blockAt(0.0, mc.thePlayer.motionY * 2.0, 0.0) != Blocks.air) {
         if (!this.suppressBoost && !this.recentlyCollided) {
            mc.thePlayer.motionZ *= 1.005;
            mc.thePlayer.motionX *= 1.005;
         }
         if (this.speed.watchdogAlwaysGlideStrafe.getValue() && !this.recentlyCollided) {
            if ((Math.sqrt(mc.thePlayer.motionX * mc.thePlayer.motionX + mc.thePlayer.motionZ * mc.thePlayer.motionZ)
               < RisePortUtil.getAllowedHorizontalDistance()
               || mc.thePlayer.motionX == 0.0
               || mc.thePlayer.motionZ == 0.0)
               && !this.suppressBoost
               && !this.recentlyCollided) {
               RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
            }
            RisePortUtil.strafe();
         }
      }

      if (RisePortUtil.blockAt(0.0, mc.thePlayer.motionY, 0.0) != Blocks.air) {
         RisePortUtil.strafe();
         if (airTicks == 11) {
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
               && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
               RisePortUtil.strafe(0.45);
            } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
               && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 == 1) {
               RisePortUtil.strafe(0.375);
            } else {
               RisePortUtil.strafe(0.31);
            }
         }
      }

      this.motionDelta = Math.hypot(
         mc.thePlayer.motionX - (mc.thePlayer.posX - mc.thePlayer.prevPosX),
         mc.thePlayer.motionZ - (mc.thePlayer.posZ - mc.thePlayer.prevPosZ));
      if (this.motionDelta < 0.0125 && this.speed.watchdogFrictionOverride.getValue()) {
         RisePortUtil.strafe();
      }
      if (this.motionDelta > 0.0125 && this.motionDelta < RisePortUtil.baseGroundSpeed()) {
         this.speed.watchdogFrictionOverride.getValue();
      }

      RisePortUtil.useDiagonalSpeed();
      if (RisePortUtil.speed() < 0.125) {
         RisePortUtil.strafe(0.125);
      }
   }

   /** Rise NCP Strafe fall-through block (after the switch). */
   private void ncpSubtype(int airTicks) {
      if (mc.thePlayer.onGround && RisePortUtil.isMoving()) {
         RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
         this.doJump();
      }

      if (airTicks == 1 && !this.suppressBoost) {
         if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
            RisePortUtil.strafe(0.48);
         } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 == 1) {
            RisePortUtil.strafe(0.4);
         } else {
            RisePortUtil.strafe(0.334);
         }
         mc.thePlayer.motionY += 0.03F;
         RisePortUtil.preventDiagonalSpeed();
      }

      if (airTicks == 2 && !this.suppressBoost) {
         double oldX = mc.thePlayer.motionX;
         double oldZ = mc.thePlayer.motionZ;
         RisePortUtil.strafe();
         mc.thePlayer.motionZ = (mc.thePlayer.motionZ * 1.0 + oldZ * 3.0) / 4.0;
         mc.thePlayer.motionX = (mc.thePlayer.motionX * 1.0 + oldX * 3.0) / 4.0;
         RisePortUtil.useDiagonalSpeed();
         mc.thePlayer.motionY -= 0.005F;
      }
      if (airTicks == 3 && !this.suppressBoost) {
         RisePortUtil.useDiagonalSpeed();
         mc.thePlayer.motionY -= 0.04F;
      }
      if (airTicks == 4 && (mc.thePlayer.hurtResistantTime > 1 || this.speed.watchdogDamageBoost.getValue()) && !this.suppressBoost) {
         RisePortUtil.useDiagonalSpeed();
         mc.thePlayer.motionY -= 0.05F;
      }
      if (airTicks == 5 && !this.suppressBoost) {
         RisePortUtil.useDiagonalSpeed();
      }
      if (airTicks == 6 && !this.suppressBoost && mc.thePlayer.hurtResistantTime > 10 && this.speed.watchdogDamageStrafe.getValue()) {
         RisePortUtil.useDiagonalSpeed();
         mc.thePlayer.motionZ *= 1.01;
         mc.thePlayer.motionX *= 1.01;
      }
      if (airTicks == 7 && !this.suppressBoost && mc.thePlayer.hurtResistantTime > 10 && this.speed.watchdogDamageStrafe.getValue()) {
         RisePortUtil.useDiagonalSpeed();
         if (!mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            mc.thePlayer.motionZ *= 1.01;
            mc.thePlayer.motionX *= 1.01;
         } else {
            mc.thePlayer.motionZ *= 1.008;
            mc.thePlayer.motionX *= 1.008;
         }
      }
      if (airTicks == 8 && RisePortUtil.blockAt(0.0, mc.thePlayer.motionY * 3.0, 0.0) != Blocks.air) {
         RisePortUtil.useDiagonalSpeed();
         if (this.speed.watchdogAlwaysGlideStrafe.getValue()) {
            mc.thePlayer.motionY += 0.075F;
            RisePortUtil.strafe();
         }
      }
      if (airTicks == 9 && RisePortUtil.blockAt(0.0, mc.thePlayer.motionY * 3.0, 0.0) != Blocks.air) {
         RisePortUtil.useDiagonalSpeed();
         if (this.speed.watchdogAlwaysGlideStrafe.getValue()) {
            RisePortUtil.strafe();
         }
      }
      if (RisePortUtil.blockAt(0.0, mc.thePlayer.motionY, 0.0) != Blocks.air) {
         if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
            RisePortUtil.strafe(0.45);
         } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 == 1) {
            RisePortUtil.strafe(0.375);
         } else {
            RisePortUtil.strafe(0.31);
         }
      }

      // pendingToggle blocks are inert (keyboard listener dropped).
      if (RisePortUtil.speed() <= 0.125) {
         RisePortUtil.strafe(0.125);
      }
      double delta = Math.hypot(
         mc.thePlayer.motionX - (mc.thePlayer.posX - mc.thePlayer.prevPosX),
         mc.thePlayer.motionZ - (mc.thePlayer.posZ - mc.thePlayer.prevPosZ));
      if (delta <= 0.0125) {
         RisePortUtil.strafe();
      }
   }

   /** Rise Low Strafe shared tail (label1224 block + label1264 tail). */
   private void lowStrafeSubtype(int airTicks) {
      RisePortUtil.useDiagonalSpeed();

      if (mc.thePlayer.isPotionActive(Potion.moveSpeed) && mc.thePlayer.onGround) {
         if ((this.isScaffoldEnabled() && mc.gameSettings.keyBindJump.isKeyDown())
            || this.recentlyCollided
            || !(RisePortUtil.speed() < RisePortUtil.getAllowedHorizontalDistance()) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
            if (!this.isScaffoldEnabled() || this.recentlyCollided
               || !(RisePortUtil.speed() < 0.29) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
               if (RisePortUtil.speed() < 0.29
                  && mc.thePlayer.hurtResistantTime < 5
                  && this.speed.watchdogDamageBoost.getValue()
                  && !this.recentlyCollided) {
                  this.doJump();
                  if (mc.thePlayer.hurtResistantTime > 1) {
                     RisePortUtil.strafe();
                  }
               } else {
                  RisePortUtil.strafe(0.29);
                  this.doJump();
               }
            } else {
               RisePortUtil.strafe(0.29);
               this.doJump();
            }
         } else {
            RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
            this.doJump();
         }
      } else if (mc.thePlayer.onGround) {
         if (this.recentlyCollided
            || !(RisePortUtil.speed() < RisePortUtil.getAllowedHorizontalDistance()) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
            if (this.isScaffoldEnabled()) {
               RisePortUtil.strafe(0.23);
               this.doJump();
            } else if (!(RisePortUtil.speed() < RisePortUtil.baseGroundSpeed())
               && mc.thePlayer.hurtResistantTime <= 5
               && this.speed.watchdogDamageBoost.getValue()) {
               this.doJump();
               if (mc.thePlayer.hurtResistantTime > 1) {
                  RisePortUtil.strafe();
               }
            } else {
               RisePortUtil.strafe(RisePortUtil.baseGroundSpeed());
               this.doJump();
            }
         } else {
            RisePortUtil.strafe(RisePortUtil.getAllowedHorizontalDistance());
            this.doJump();
         }
      }

      if (airTicks == 1 && !this.suppressBoost) {
         this.liftBoosted = true;
         mc.thePlayer.motionY += 0.057F;
         if (!mc.thePlayer.isPotionActive(Potion.moveSpeed)
            || this.isScaffoldEnabled() && mc.gameSettings.keyBindJump.isKeyDown()
            || mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 < 2
            || this.suppressBoost
            || this.recentlyCollided
            || !(RisePortUtil.speed() < 0.48) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
            if (!mc.thePlayer.isPotionActive(Potion.moveSpeed)
               || mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 < 2
               || !(RisePortUtil.speed() < 0.4) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
               if (this.recentlyCollided
                  || !mc.thePlayer.isPotionActive(Potion.moveSpeed)
                  || mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 != 1
                  || !(RisePortUtil.speed() < 0.41) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
                  if (!this.recentlyCollided
                     || !mc.thePlayer.isPotionActive(Potion.moveSpeed)
                     || mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 != 1
                     || !(RisePortUtil.speed() < 0.41) && mc.thePlayer.hurtResistantTime <= 5 && this.speed.watchdogDamageBoost.getValue()) {
                     if (!(RisePortUtil.speed() < 0.33)
                        && mc.thePlayer.hurtResistantTime <= 3
                        && this.speed.watchdogDamageBoost.getValue()) {
                        RisePortUtil.strafe();
                     } else {
                        RisePortUtil.strafe(0.3325);
                     }
                  } else {
                     RisePortUtil.strafe(0.35);
                  }
               } else {
                  RisePortUtil.strafe(0.41);
               }
            } else {
               RisePortUtil.strafe(0.4);
            }
         } else {
            RisePortUtil.strafe(0.4875);
         }
      }

      if (airTicks == 2 && this.speed.watchdogAirStrafe.getValue()) {
         double oldX = mc.thePlayer.motionX;
         double oldZ = mc.thePlayer.motionZ;
         mc.thePlayer.motionZ = (mc.thePlayer.motionZ * 1.0 + oldZ * 2.0) / 3.0;
         mc.thePlayer.motionX = (mc.thePlayer.motionX * 1.0 + oldX * 2.0) / 3.0;
         if (mc.thePlayer.hurtResistantTime < 3) {
            // No-op in Rise (empty body kept for parity).
         }
      }
      if (airTicks == 3 && !this.suppressBoost) {
         mc.thePlayer.motionY -= 0.1309F;
      }
      if (airTicks == 4 && !this.suppressBoost) {
         mc.thePlayer.motionY -= 0.2;
      }

      double moveDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(RisePortUtil.directionRadians()));
      double motionDir = MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);
      double angleDelta = Math.abs(moveDir - motionDir);
      double delta = Math.hypot(
         mc.thePlayer.motionX - (mc.thePlayer.posX - mc.thePlayer.prevPosX),
         mc.thePlayer.motionZ - (mc.thePlayer.posZ - mc.thePlayer.prevPosZ));
      boolean flag2;
      if (!(angleDelta < 5.0)
         && !(RisePortUtil.angleDifference(moveDir, motionDir) > 90.0)
         && !pendingToggle
         && !(delta < 0.0125)) {
         flag2 = true;
      } else {
         flag2 = false;
      }

      boolean alwaysGlide = this.speed.watchdogAlwaysGlideStrafe.getValue();
      boolean damageBoost = this.speed.watchdogDamageBoost.getValue();
      double allowed = RisePortUtil.getAllowedHorizontalDistance();

      if (airTicks == 6
         && !this.suppressBoost
         && RisePortUtil.collidesAt(mc.thePlayer.motionY * 3.0)
         && (alwaysGlide || flag2)
         && (RisePortUtil.speed() < allowed * 0.994 || !damageBoost || mc.thePlayer.hurtResistantTime > 5)
         && (!this.suppressBoost || !this.speed.watchdogDamageStrafe.getValue())
         && mc.thePlayer.hurtResistantTime > 1) {
         mc.thePlayer.motionY += 0.075;
         RisePortUtil.strafe(RisePortUtil.speed());
         double d15 = Math.sqrt(mc.thePlayer.motionX * mc.thePlayer.motionX + mc.thePlayer.motionZ * mc.thePlayer.motionZ);
         if ((d15 < allowed || mc.thePlayer.motionX == 0.0 || mc.thePlayer.motionZ == 0.0)
            && !this.suppressBoost
            && !this.recentlyCollided
            && mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && !this.isScaffoldEnabled()) {
            RisePortUtil.strafe(allowed * 0.994);
         } else if (!this.suppressBoost
            && !this.isScaffoldEnabled()
            && (d15 < allowed || mc.thePlayer.motionX == 0.0 || mc.thePlayer.motionZ == 0.0)) {
            RisePortUtil.strafe(allowed - 0.05);
         }
      }

      if (airTicks < 7
         && RisePortUtil.blockAt(0.0, mc.thePlayer.motionY, 0.0) != Blocks.air
         && mc.thePlayer.isPotionActive(Potion.moveSpeed)
         && !this.onUnevenGround) {
         this.verticallyBlocked = true;
         this.collisionExpireTick = mc.thePlayer.ticksExisted + 9;
         this.recentlyCollided = true;
      }

      if (airTicks == 7
         && !this.suppressBoost
         && RisePortUtil.collidesAt(mc.thePlayer.motionY * 2.0)
         && !this.isScaffoldEnabled()
         && (RisePortUtil.speed() < allowed * 1.1 || !damageBoost || mc.thePlayer.hurtResistantTime > 1)
         && mc.thePlayer.hurtResistantTime > 1) {
         RisePortUtil.strafe(alwaysGlide ? RisePortUtil.speed() : allowed * 1.1);
      }

      // Rise appliedGlideBoost ladder (uHCMode term included).
      boolean collidesAbove = RisePortUtil.collidesAt(mc.thePlayer.motionY);
      boolean uHCMode = this.speed.watchdogUHCMode.getValue();
      if (!collidesAbove
         || mc.thePlayer.hurtResistantTime <= 1
         || this.suppressBoost
         || uHCMode
         || (airTicks <= 6 || !alwaysGlide) && (airTicks <= 6 || alwaysGlide)
         || this.appliedGlideBoost
         || !(RisePortUtil.speed() < allowed * 1.095) && damageBoost && mc.thePlayer.hurtResistantTime <= 5) {
         if ((!collidesAbove || this.suppressBoost || mc.thePlayer.hurtResistantTime <= 1 || uHCMode || airTicks <= 6 || !alwaysGlide)
            && (airTicks <= 6
               || alwaysGlide
               || this.appliedGlideBoost
               || !(RisePortUtil.speed() < allowed) && damageBoost && mc.thePlayer.hurtResistantTime <= 5)) {
            if (!collidesAbove
               || airTicks <= 5
               || this.appliedGlideBoost
               || mc.thePlayer.hurtResistantTime <= 1
               || !(RisePortUtil.speed() < allowed) && damageBoost && mc.thePlayer.hurtResistantTime <= 5) {
               if (collidesAbove && airTicks > 5 && !this.appliedGlideBoost && mc.thePlayer.hurtResistantTime > 1 && damageBoost) {
                  RisePortUtil.strafe();
               }
            } else {
               RisePortUtil.strafe(allowed);
               this.appliedGlideBoost = true;
            }
         } else {
            RisePortUtil.strafe(allowed);
            this.appliedGlideBoost = true;
         }
      } else {
         if (alwaysGlide) {
            if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
               && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
               RisePortUtil.strafe(allowed * 1.093);
            } else {
               RisePortUtil.strafe(allowed * 1.095);
            }
         } else if (mc.thePlayer.isPotionActive(Potion.moveSpeed)
            && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 >= 2) {
            RisePortUtil.strafe(allowed * 1.093);
         } else {
            RisePortUtil.strafe(allowed * 1.095);
         }
         this.appliedGlideBoost = true;
      }

      // pendingToggle toggle blocks are inert (keyboard listener dropped).

      double delta2 = Math.hypot(
         mc.thePlayer.motionX - (mc.thePlayer.posX - mc.thePlayer.prevPosX),
         mc.thePlayer.motionZ - (mc.thePlayer.posZ - mc.thePlayer.prevPosZ));
      if (delta2 < 0.0125) {
         RisePortUtil.strafe();
      }

      if (RisePortUtil.speed() < 0.1245 && this.speed.watchdogFrictionOverride.getValue()) {
         RisePortUtil.strafe(0.1245);
      }

      if (RisePortUtil.getAirTicks() > 1 && !mc.thePlayer.isCollidedHorizontally) {
         RisePortUtil.moveFlying(9.0E-4);
      }

      // Rise ice section (shared tail).
      boolean potionFast = mc.thePlayer.isPotionActive(Potion.moveSpeed);
      if (RisePortUtil.speed() < 0.45 || potionFast && RisePortUtil.speed() < 0.55) {
         if (this.onIce && mc.thePlayer.onGround && !this.suppressBoost) {
            mc.thePlayer.motionX *= 1.45;
            mc.thePlayer.motionZ *= 1.45;
         }
         net.minecraft.block.Block ahead = RisePortUtil.blockAt(0.0, mc.thePlayer.motionY, 0.0);
         if (this.onIce && (ahead == Blocks.ice || ahead == Blocks.packed_ice) && !this.suppressBoost) {
            mc.thePlayer.motionX *= 1.01;
            mc.thePlayer.motionZ *= 1.01;
         }
         if (this.onIce && airTicks == 1 && !this.suppressBoost) {
            mc.thePlayer.motionX *= 1.15;
            mc.thePlayer.motionZ *= 1.15;
         }
         if (this.onIce && airTicks > 1 && !this.suppressBoost && "Low Strafe".equals(this.getType())) {
            mc.thePlayer.motionX *= 1.015;
            mc.thePlayer.motionZ *= 1.015;
         }
      }

      // Rise friction full disabler.
      double moveDir2 = MathHelper.wrapAngleTo180_double(Math.toDegrees(RisePortUtil.directionRadians()));
      double motionDir2 = MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);
      if (RisePortUtil.angleDifference(moveDir2, motionDir2) < 5.0
         && "Low Strafe".equals(this.getType())
         && this.speed.watchdogFrictionFullDisabler.getValue()
         && (!this.verticallyBlocked || airTicks > 2 && airTicks < 6)
         && (!mc.gameSettings.keyBindJump.isKeyDown() || !this.isScaffoldEnabled())
         && RisePortUtil.getSetbackTicks() > 10
         && !this.suppressBoost
         && mc.thePlayer.hurtResistantTime > 1
         && RisePortUtil.speed() < RisePortUtil.baseGroundSpeed() - 0.0323
         && airTicks < 18) {
         if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            RisePortUtil.strafe(RisePortUtil.baseGroundSpeed() - 0.003);
         } else {
            RisePortUtil.strafe(RisePortUtil.baseGroundSpeed() - 0.001);
         }
      }
   }

   @Override
   public void onMoveEntity(net.augustus.events.EventMoveEntity event) {
   }

   @Override
   public void onPreMoveInput(EventMoveInput event) {
      // Rise MoveInputEvent listener: never jump through input (all jumps are
      // explicit jump() calls in the phases).
      event.setJump(false);
   }
}
