package net.augustus.utils;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.world.World;
import net.augustus.utils.interfaces.MC;

/**
 * Shared helpers ported from Rise (MoveUtil / PlayerUtil / MathUtil) for the
 * Rise-based Speed and Velocity modes added in b4.23.8. Kept separate from the
 * existing MoveUtil so shared project code stays untouched.
 *
 * Rise -> local mappings used by these helpers:
 *   aEg                     -> mc
 *   PlayerUtil.p(dx,dy,dz)  -> blockAt
 *   PlayerUtil.ae(y)        -> collidesAt
 *   PlayerUtil.b(y,bool)    -> collidesExpanded
 *   PlayerUtil.vk()         -> overlapsSolid
 *   MoveUtil.vd()           -> baseGroundSpeed
 *   MoveUtil.speed()        -> speed
 *   MoveUtil.direction()    -> directionRadians
 *   MathUtil.n(a,b)         -> angleDifference
 */
public final class RisePortUtil implements MC {

   private static final double[] MOD_DEPTH_STRIDER = new double[]{1.0, 1.4304347400741908, 1.7347825295420372, 1.9217390955733897};

   private RisePortUtil() {
   }

   // ---------------------------------------------------------------------
   // Tick-guarded counters (Rise keeps these as entity fields; tR = ticks in
   // air, Zl = ticks since last position setback/teleport).
   // ---------------------------------------------------------------------
   private static int airTicks = 0;
   private static int setbackTicks = 9999;
   private static int lastCounterTick = -1;

   /** Rise: thePlayer.tR - number of ticks spent off the ground. */
   public static int getAirTicks() {
      EntityPlayerSP player = mc.thePlayer;
      if (player == null) {
         return 0;
      }
      if (player.ticksExisted != lastCounterTick) {
         lastCounterTick = player.ticksExisted;
         airTicks = player.onGround ? 0 : airTicks + 1;
         if (setbackTicks < 1000000) {
            setbackTicks++;
         }
      }
      return airTicks;
   }

   /** Rise: thePlayer.Zl - reset whenever the server teleports us (S08). */
   public static int getSetbackTicks() {
      getAirTicks();
      return setbackTicks;
   }

   /** Called from packet hooks when S08PacketPlayerPosLook arrives. */
   public static void onSetback() {
      setbackTicks = 0;
   }

   public static void resetCounters() {
      airTicks = 0;
      setbackTicks = 9999;
      lastCounterTick = -1;
   }

   // ---------------------------------------------------------------------
   // MoveUtil ports
   // ---------------------------------------------------------------------

   /** Rise MoveUtil.speed(). */
   public static double speed() {
      return mc.thePlayer == null ? 0.0 : Math.hypot(mc.thePlayer.motionX, mc.thePlayer.motionZ);
   }

   /** Rise MoveUtil.vd() - base ground speed with speed-potion scaling. */
   public static double baseGroundSpeed() {
      double speed = 0.2873;
      if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
         speed *= 1.0 + 0.2 * (mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1);
      }
      return speed;
   }

   /** Rise MoveUtil.direction() - movement yaw in radians. */
   public static double directionRadians() {
      float yaw = mc.thePlayer.rotationYaw;
      if (mc.thePlayer.moveForward < 0.0F) {
         yaw += 180.0F;
      }
      float forwardScale = 1.0F;
      if (mc.thePlayer.moveForward < 0.0F) {
         forwardScale = -0.5F;
      } else if (mc.thePlayer.moveForward > 0.0F) {
         forwardScale = 0.5F;
      }
      if (mc.thePlayer.moveStrafing > 0.0F) {
         yaw -= 90.0F * forwardScale;
      }
      if (mc.thePlayer.moveStrafing < 0.0F) {
         yaw += 90.0F * forwardScale;
      }
      return Math.toRadians(yaw);
   }

   /** Rise MoveUtil.strafe(). */
   public static void strafe() {
      strafe(speed());
   }

   /** Rise MoveUtil.strafe(double). */
   public static void strafe(double value) {
      if (isMoving()) {
         double direction = directionRadians();
         mc.thePlayer.motionX = -MathHelper.sin((float) direction) * value;
         mc.thePlayer.motionZ = MathHelper.cos((float) direction) * value;
      }
   }

   /** Rise MoveUtil.a(speed, angleDegrees). */
   public static void strafeAtAngle(double value, float angleDegrees) {
      if (isMoving()) {
         float radians = (float) Math.toRadians(angleDegrees);
         mc.thePlayer.motionX = -MathHelper.sin(radians) * (float) value;
         mc.thePlayer.motionZ = MathHelper.cos(radians) * (float) value;
      }
   }

   /** Rise MoveUtil.isMoving(). */
   public static boolean isMoving() {
      return mc.thePlayer.moveForward != 0.0F || mc.thePlayer.moveStrafing != 0.0F;
   }

   /** Rise MoveUtil.stop(). */
   public static void stop() {
      mc.thePlayer.motionX = 0.0;
      mc.thePlayer.motionZ = 0.0;
   }

   /** Rise MoveUtil.moveFlying(double). */
   public static void moveFlying(double motion) {
      if (isMoving()) {
         double direction = directionRadians();
         mc.thePlayer.motionX = mc.thePlayer.motionX + -MathHelper.sin((float) direction) * motion;
         mc.thePlayer.motionZ = mc.thePlayer.motionZ + MathHelper.cos((float) direction) * motion;
      }
   }

   /** Rise MoveUtil.partialStrafePercent(double). */
   public static void partialStrafePercent(double percent) {
      percent /= 100.0;
      percent = Math.min(1.0, Math.max(0.0, percent));
      double oldX = mc.thePlayer.motionX;
      double oldZ = mc.thePlayer.motionZ;
      strafe();
      mc.thePlayer.motionX = oldX + (mc.thePlayer.motionX - oldX) * percent;
      mc.thePlayer.motionZ = oldZ + (mc.thePlayer.motionZ - oldZ) * percent;
   }

   private static int countMovementKeys() {
      KeyBinding[] keys = new KeyBinding[]{mc.gameSettings.keyBindForward, mc.gameSettings.keyBindRight, mc.gameSettings.keyBindBack, mc.gameSettings.keyBindLeft};
      int count = 0;
      for (KeyBinding key : keys) {
         if (key.isKeyDown()) {
            count++;
         }
      }
      return count;
   }

   /** Rise MoveUtil.useDiagonalSpeed(). */
   public static void useDiagonalSpeed() {
      if (countMovementKeys() == 1) {
         double ground = 0.0026000750109401644;
         double air = 5.199896488849598E-4;
         moveFlying(mc.thePlayer.onGround ? ground : air);
      }
   }

   /** Rise MoveUtil.preventDiagonalSpeed(). */
   public static void preventDiagonalSpeed() {
      if (countMovementKeys() != 1) {
         double ground = 0.0026000750109401644;
         double air = 5.199896488849598E-4;
         moveFlying(-(mc.thePlayer.onGround ? ground : air));
      }
   }

   /** Rise MoveUtil.enoughMovementForSprinting() (canSprint(false)). */
   public static boolean enoughMovementForSprinting() {
      return Math.abs(mc.thePlayer.moveForward) >= 0.8F || Math.abs(mc.thePlayer.moveStrafing) >= 0.8F;
   }

   /** Rise MoveUtil.getAllowedHorizontalDistance() - Scaffold poti check dropped (no cross-module dep). */
   public static double getAllowedHorizontalDistance() {
      boolean sprintAllowed = false;
      double base;
      if (mc.thePlayer.isInWeb) {
         base = 0.105;
      } else if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) {
         base = 0.11500000208616258;
         int level = EnchantmentHelper.getDepthStriderModifier(mc.thePlayer);
         if (level > 0) {
            base *= MOD_DEPTH_STRIDER[Math.min(level, 3)];
            sprintAllowed = true;
         }
      } else if (mc.thePlayer.isSneaking()) {
         base = 0.0663000026345253;
      } else {
         base = 0.221;
         sprintAllowed = true;
      }
      if (sprintAllowed) {
         if (enoughMovementForSprinting()) {
            base *= 1.3F;
         }
         if (mc.thePlayer.isPotionActive(Potion.moveSpeed) && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getDuration() > 0) {
            base *= 1.0 + 0.2 * (mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1);
         }
         if (mc.thePlayer.isPotionActive(Potion.moveSlowdown)) {
            base = 0.29;
         }
      }
      return base;
   }

   /** Rise MoveUtil.movementDelta() (also replaces the obfuscated lastTickPos/cry deltas). */
   public static double movementDelta() {
      return Math.hypot(mc.thePlayer.posX - mc.thePlayer.prevPosX, mc.thePlayer.posZ - mc.thePlayer.prevPosZ);
   }

   // ---------------------------------------------------------------------
   // PlayerUtil ports
   // ---------------------------------------------------------------------

   /** Rise PlayerUtil.p(dx, dy, dz) - block under an offset from the player. */
   public static Block blockAt(double dx, double dy, double dz) {
      World world = mc.theWorld;
      if (world == null) {
         return Blocks.air;
      }
      BlockPos pos = new BlockPos(mc.thePlayer.posX + dx, mc.thePlayer.posY + dy, mc.thePlayer.posZ + dz);
      IBlockState state = world.getBlockState(pos);
      return state == null ? Blocks.air : state.getBlock();
   }

   /** Rise PlayerUtil.ae(offsetY) - collision boxes at a Y offset from the player. */
   public static boolean collidesAt(double offsetY) {
      AxisAlignedBB bb = mc.thePlayer.getEntityBoundingBox().offset(0.0, offsetY, 0.0);
      return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, bb).isEmpty();
   }

   /** Rise PlayerUtil.b(size, centered) - expanded collision check around the player. */
   public static boolean collidesExpanded(double size, boolean centered) {
      AxisAlignedBB bb = mc.thePlayer.getEntityBoundingBox().offset(0.0, size / 2.0, 0.0).expand(0.0, size - mc.thePlayer.height, 0.0);
      return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, bb).isEmpty();
   }

   /** Rise PlayerUtil.vk() - any solid collision box intersecting the player's cells. */
   public static boolean overlapsSolid() {
      if (mc.thePlayer.ticksExisted < 5) {
         return false;
      }
      World world = mc.theWorld;
      AxisAlignedBB bb = mc.thePlayer.getEntityBoundingBox();
      for (int x = MathHelper.floor_double(bb.minX); x < MathHelper.floor_double(bb.maxX) + 1; ++x) {
         for (int y = MathHelper.floor_double(bb.minY); y < MathHelper.floor_double(bb.maxY) + 1; ++y) {
            for (int z = MathHelper.floor_double(bb.minZ); z < MathHelper.floor_double(bb.maxZ) + 1; ++z) {
               BlockPos pos = new BlockPos(x, y, z);
               IBlockState state = world.getBlockState(pos);
               Block block = state == null ? Blocks.air : state.getBlock();
               if (block != null && block != Blocks.air) {
                  AxisAlignedBB collision = block.getCollisionBoundingBox(world, state, pos.getX(), pos.getY(), pos.getZ());
                  if (collision != null && bb.intersectsWith(collision)) {
                     return true;
                  }
               }
            }
         }
      }
      return false;
   }

   // ---------------------------------------------------------------------
   // MathUtil port
   // ---------------------------------------------------------------------

   /** Rise MathUtil.n(a, b) - absolute difference between two angles in degrees. */
   public static double angleDifference(double a, double b) {
      return Math.min(Math.abs(a - b), Math.min(Math.abs(a - 360.0) - Math.abs(b - 0.0), Math.abs(b - 360.0) - Math.abs(a - 0.0)));
   }

   /** Rotation to a point, in degrees (used by the Rise rotation ports). */
   public static float[] rotationTo(double targetX, double targetY, double targetZ) {
      double deltaX = targetX - mc.thePlayer.posX;
      double deltaY = targetY - (mc.thePlayer.posY + (double) mc.thePlayer.getEyeHeight());
      double deltaZ = targetZ - mc.thePlayer.posZ;
      double horizontal = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float) (Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float) (-Math.toDegrees(Math.atan2(deltaY, horizontal)));
      return new float[]{yaw, pitch};
   }

   /** Rise Vec3 helpers used by GrimReduce's closest-point math. */
   public static double clamp(double value, double min, double max) {
      if (value < min) {
         return min;
      }
      return Math.min(value, max);
   }

   public static Vec3 closestPointOnBox(Vec3 vec, AxisAlignedBB bb) {
      return new Vec3(clamp(vec.xCoord, bb.minX, bb.maxX), clamp(vec.yCoord, bb.minY, bb.maxY), clamp(vec.zCoord, bb.minZ, bb.maxZ));
   }

   /** Simple distance helper (Rise PlayerUtil.v approximated without its ray-trace fallback chain). */
   public static double distanceTo(net.minecraft.entity.Entity entity) {
      return entity == null ? Double.MAX_VALUE : mc.thePlayer.getDistanceToEntity(entity);
   }

   /** All loaded players sorted by distance (TargetComponent.f(range) approximation). */
   public static java.util.List<net.minecraft.entity.EntityLivingBase> targetsInRange(double range) {
      java.util.List<net.minecraft.entity.EntityLivingBase> list = new java.util.ArrayList<net.minecraft.entity.EntityLivingBase>();
      for (Object obj : mc.theWorld.loadedEntityList) {
         if (obj instanceof net.minecraft.entity.EntityLivingBase) {
            net.minecraft.entity.EntityLivingBase living = (net.minecraft.entity.EntityLivingBase) obj;
            if (living != mc.thePlayer && living.isEntityAlive() && mc.thePlayer.getDistanceToEntity(living) <= range) {
               list.add(living);
            }
         }
      }
      java.util.Collections.sort(list, new java.util.Comparator<net.minecraft.entity.EntityLivingBase>() {
         @Override
         public int compare(net.minecraft.entity.EntityLivingBase a, net.minecraft.entity.EntityLivingBase b) {
            return Double.compare(mc.thePlayer.getDistanceToEntity(a), mc.thePlayer.getDistanceToEntity(b));
         }
      });
      return list;
   }

   /** Angle difference helper used with direction/motion comparisons. */
   public static double motionDirectionDegrees() {
      return MathHelper.wrapAngleTo180_double(Math.toDegrees(Math.atan2(mc.thePlayer.motionZ, mc.thePlayer.motionX)) - 90.0);
   }

   public static double movementDirectionDegrees() {
      return MathHelper.wrapAngleTo180_double(Math.toDegrees(directionRadians()));
   }
}
