package net.augustus.modules.modes.velocity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import net.augustus.ClientManagers;
import net.augustus.events.EventMotion;
import net.augustus.events.EventPacket;
import net.augustus.events.listeners.MotionListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.events.listeners.UpdateListener;
import net.augustus.events.EventUpdate;
import net.augustus.modules.combat.Velocity;
import net.augustus.modules.modes.speed.WatchdogSpeedMode;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.RisePortUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S14PacketEntity.S15PacketEntityRelMove;
import net.minecraft.network.play.server.S14PacketEntity.S16PacketEntityLook;
import net.minecraft.network.play.server.S14PacketEntity.S17PacketEntityLookMove;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

/**
 * Ported from Rise WatchdogVelocity (module/impl/combat/velocity/WatchdogVelocity.java).
 * Same logic: stack-cancel the first airborne velocity, hold (ping spoof)
 * velocity + transactions while airborne and release on ground/jump/air-time,
 * the always-cancel-vertical handling with the offset-ground and setback
 * checks, and the optional backtrack that holds entity-move packets for the
 * nearest target within range with all of Rise's release conditions.
 * Mappings: cqL -> hurtTime; tR -> RisePortUtil.getAirTicks(); Zl ->
 * RisePortUtil.getSetbackTicks(); PlayerUtil.vk -> overlapsSolid;
 * MoveUtil.speed -> RisePortUtil.speed; BlinkComponent dispatch ->
 * local heldPackets replayed through vanilla handlers; Render3D backtrack
 * box render dropped (no render hook in velocity modes - documented);
 * obfuscated packets 'a', 'aa', 'z' (unknown types) not held; Jesus/Breaker/
 * Flight modules absent -> their gates evaluate as disabled; predictedMotion
 * approximated as v * 0.91 (one air-friction tick).
 */
public class WatchdogVelocityMode extends VelocityMode implements PacketListener, UpdateListener, MotionListener {

   private final SettingGroup options;
   private final BooleanValue stack;
   private final BooleanValue pingSpoof;
   private final BooleanValue alwaysCancelVertical;
   private final BooleanValue watchdogBacktrack;
   private final BooleanValue damageBoostNotForHypixel;
   private final DoubleValue damageBoostSpeed;

   public static boolean dj = false;
   public static boolean releasing = false;
   public static boolean velocityCancelled = false;

   private final List<Packet> heldPackets = new ArrayList<Packet>();
   private Entity target;
   private Vec3 backtrackPos = new Vec3(0.0, 0.0, 0.0);
   private long backtrackStart = -1L;
   private boolean inBacktrackRange = false;
   private boolean backtrackBlocked = false;
   private boolean onOffsetGround = false;
   private int stackCount = 0;

   public WatchdogVelocityMode(Velocity velocity, SettingGroup group) {
      super(velocity, group, "Watchdog");
      this.options = new SettingGroup(this.parentModule, "WatchdogVelocityOptions", true, this.modeSetting).visibleWhen(() -> this.isSelected());
      this.stack = new BooleanValue(this.parentModule, "Stack", true, this.options);
      this.pingSpoof = new BooleanValue(this.parentModule, "PingSpoof", true, this.options);
      this.alwaysCancelVertical = new BooleanValue(this.parentModule, "AlwaysCancelVertical", false, this.options);
      this.watchdogBacktrack = new BooleanValue(this.parentModule, "WatchdogBacktrack", false, this.options);
      this.damageBoostNotForHypixel = new BooleanValue(this.parentModule, "DamageBoostNotForHypixel", false, this.options);
      this.damageBoostSpeed = new DoubleValue(this.parentModule, "DamageBoostSpeed", 1.0, 1.0, 10.0, 2, this.options);
   }

   public static BiFunction factory() {
      return (obj, obj2) -> new WatchdogVelocityMode((Velocity) obj, (SettingGroup) obj2);
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(26);
      this.toggleEventSubscription(43);
      this.toggleEventSubscription(18);
   }

   @Override
   public void onEnable() {
      dj = false;
      releasing = false;
      this.heldPackets.clear();
      this.inBacktrackRange = false;
      this.backtrackBlocked = false;
      this.backtrackStart = -1L;
      this.stackCount = 0;
   }

   @Override
   public void onDisable() {
      // Safety: never leave packets held when the mode turns off.
      this.releaseHeld();
      dj = false;
      releasing = false;
      this.inBacktrackRange = false;
   }

   private boolean longJumpEnabled() {
      return ClientManagers.moduleManager.longJump.isToggled();
   }

   private boolean speedEnabled() {
      return ClientManagers.moduleManager.speed.isToggled();
   }

   private boolean scaffoldEnabled() {
      return ClientManagers.moduleManager.scaffold.isToggled();
   }

   /** Replay a held packet through the vanilla handler (Rise PacketUtil.receive). */
   private void receivePacket(Packet packet) {
      try {
         if (packet instanceof S12PacketEntityVelocity) {
            mc.getNetHandler().handleEntityVelocity((S12PacketEntityVelocity) packet);
         } else if (packet instanceof S32PacketConfirmTransaction) {
            mc.getNetHandler().handleConfirmTransaction((S32PacketConfirmTransaction) packet);
         } else if (packet instanceof S14PacketEntity) {
            mc.getNetHandler().handleEntityMovement((S14PacketEntity) packet);
         }
      } catch (Throwable ignored) {
      }
   }

   /** Release held packets (velocity + transaction + entity-move types). */
   private void releaseHeld() {
      if (this.heldPackets.isEmpty()) {
         return;
      }
      releasing = true;
      for (Packet packet : this.heldPackets) {
         if (packet instanceof S16PacketEntityLook
            || packet instanceof S15PacketEntityRelMove
            || packet instanceof S17PacketEntityLookMove
            || packet instanceof S12PacketEntityVelocity
            || packet instanceof S32PacketConfirmTransaction) {
            this.receivePacket(packet);
         }
      }
      this.heldPackets.clear();
      releasing = false;
   }

   @Override
   public void onPacketReceive(EventPacket event) {
      if (mc.thePlayer == null) {
         return;
      }
      if (releasing || this.longJumpEnabled()) {
         return;
      }
      // Rise also gates on Jesus "Watchdog Dolphin 1.18+"; the Jesus module
      // is absent here, so that term evaluates as disabled (gate passes).

      Packet packet = event.getPacket();
      if (packet instanceof S12PacketEntityVelocity) {
         this.handleVelocityPacket((S12PacketEntityVelocity) packet, event);
      } else if (packet instanceof S32PacketConfirmTransaction) {
         if (dj && this.pingSpoof.getValue()) {
            this.heldPackets.add(packet);
            event.cancel();
         }
      } else if (packet instanceof S15PacketEntityRelMove
         || packet instanceof S16PacketEntityLook
         || packet instanceof S17PacketEntityLookMove) {
         if ((this.inBacktrackRange || dj) && this.watchdogBacktrack.getValue() && !this.backtrackBlocked) {
            this.heldPackets.add(packet);
            event.cancel();
         }
         if (this.target != null && packet instanceof S14PacketEntity
            && ((S14PacketEntity) packet).entityId == this.target.getEntityId()) {
            this.backtrackPos = new Vec3(
               this.backtrackPos.xCoord + ((S14PacketEntity) packet).posX / 32.0,
               this.backtrackPos.yCoord + ((S14PacketEntity) packet).posY / 32.0,
               this.backtrackPos.zCoord + ((S14PacketEntity) packet).posZ / 32.0);
         }
      }
      // Rise also holds obfuscated packet types 'a', 'aa', 'z'; their
      // identities are unknown, so they pass through (documented).

      this.updateBacktrackTarget();
   }

   private void handleVelocityPacket(S12PacketEntityVelocity s12, EventPacket event) {
      if (s12.getEntityID() != mc.thePlayer.getEntityId()) {
         if (!event.isCancelled() && RisePortUtil.overlapsSolid()) {
            event.cancel();
         }
         return;
      }

      // Rise outer gate: !PlayerUtil.vk() required to enter the main body;
      // inside: cqL <= 0 || !alwaysCancelVertical || Speed || isJumping ||
      // onOffsetGround || !(motionY > 0.08) || Zl <= 11.
      boolean mainGate = mc.thePlayer.hurtTime <= 0
         || !this.alwaysCancelVertical.getValue()
         || this.speedEnabled()
         || mc.gameSettings.keyBindJump.isKeyDown()
         || this.onOffsetGround
         || !((double) s12.getMotionY() / 8000.0 > 0.08)
         || RisePortUtil.getSetbackTicks() <= 11;

      if (RisePortUtil.overlapsSolid()) {
         // Rise: !vk() is required for the body; with overlapping solid the
         // packet is cancelled instead (the else-if below the main gate).
         if (!event.isCancelled()) {
            event.cancel();
         }
         return;
      }

      if (!mainGate) {
         if (!event.isCancelled() && !this.longJumpEnabled()) {
            s12.setMotionY(0);
            mc.thePlayer.motionX *= 0.9;
            mc.thePlayer.motionZ *= 0.9;
            event.setPacket(s12);
         }
         return;
      }

      // stack-cancel branch
      boolean stackCancel = this.stack.getValue()
         && this.stackCount < 1
         && !mc.thePlayer.onGround
         && Math.random() < 0.73
         && RisePortUtil.getAirTicks() <= 13;
      stackCancel = stackCancel
         || mc.thePlayer.isInWater()
         || (this.scaffoldEnabled()
            && (RisePortUtil.getAirTicks() <= 3
               || !RisePortUtil.isMoving()
               || !WatchdogSpeedMode.damageBoostEnabled
               || !(Math.hypot(predictedMotion((double) s12.getMotionX() / 8000.0), predictedMotion((double) s12.getMotionZ() / 8000.0))
                  > RisePortUtil.speed())));
      if (stackCancel) {
         this.stackCount++;
         velocityCancelled = true;
         event.cancel();
         velocityCancelled = false;
      }

      boolean applyPath = event.isCancelled()
         || this.scaffoldEnabled()
         || RisePortUtil.getAirTicks() > 11
         || (mc.thePlayer.onGround && RisePortUtil.isMoving())
         || ((double) s12.getMotionY() / 8000.0 < 0.08 && !this.speedEnabled() && !this.longJumpEnabled())
         || (!this.scaffoldEnabled()
            && RisePortUtil.getAirTicks() > 3
            && RisePortUtil.isMoving()
            && this.speedEnabled()
            && WatchdogSpeedMode.damageBoostEnabled
            && Math.hypot((double) s12.getMotionX() / 8000.0, (double) s12.getMotionZ() / 8000.0) > RisePortUtil.speed());
      if (applyPath) {
         if (!event.isCancelled()) {
            if (!this.scaffoldEnabled()) {
               mc.thePlayer.motionY = (double) s12.getMotionY() / 8000.0;
            }
            if (!this.speedEnabled()) {
               event.cancel();
            }
         }
      } else {
         this.stackCount = 0;
         dj = true;
         this.heldPackets.add(s12);
         event.cancel();
      }
   }

   /** Rise MoveUtil.predictedMotion(value, 1) approximated with one air-friction tick. */
   private double predictedMotion(double value) {
      return value * 0.91;
   }

   /** Rise backtrack target selection + release conditions (runs after the switch). */
   private void updateBacktrackTarget() {
      if (!this.watchdogBacktrack.getValue()) {
         return;
      }
      List<EntityLivingBase> list = RisePortUtil.targetsInRange(12.0);
      list.sort(Comparator.comparingInt((EntityLivingBase living) -> living.hurtTime));
      if (list.isEmpty()) {
         this.target = null;
         this.releaseBacktrack();
         return;
      }
      EntityLivingBase closest = list.get(0);
      if (closest != this.target) {
         this.target = closest;
         this.backtrackPos = new Vec3(closest.posX, closest.posY, closest.posZ);
      }
      Vec3 eyes = mc.thePlayer.getPositionEyes(1.0F);
      double distance = eyes.distanceTo(this.backtrackPos);
      if ((!(distance > 4.5) || !dj) && (RisePortUtil.getAirTicks() <= 9 || !dj)) {
         if (dj) {
            this.backtrackBlocked = false;
         }
      } else {
         this.backtrackBlocked = true;
      }
      this.inBacktrackRange = distance < 4.5;

      if (this.inBacktrackRange) {
         if (this.backtrackStart == -1L) {
            this.backtrackStart = System.currentTimeMillis();
         }
         if (System.currentTimeMillis() - this.backtrackStart >= Math.round(Math.random() * 150.0) + 100L) {
            this.releaseBacktrack();
            this.inBacktrackRange = false;
            this.backtrackStart = -1L;
         }
      } else {
         this.backtrackStart = -1L;
      }

      if (this.backtrackBlocked && dj) {
         this.inBacktrackRange = false;
         this.releaseBacktrack();
      }
      if (mc.thePlayer.ticksExisted < 100) {
         this.inBacktrackRange = false;
         this.releaseBacktrack();
      }
      if (mc.thePlayer.hurtTime == 9) {
         this.inBacktrackRange = false;
         this.releaseBacktrack();
      }
      if (distance < 2.5) {
         this.inBacktrackRange = false;
         this.releaseBacktrack();
      }
      if (distance > 4.5) {
         this.inBacktrackRange = false;
         this.releaseBacktrack();
      }
   }

   private void releaseBacktrack() {
      if (this.heldPackets.isEmpty()) {
         this.backtrackBlocked = false;
         return;
      }
      releasing = true;
      for (Packet packet : this.heldPackets) {
         if (packet instanceof S16PacketEntityLook
            || packet instanceof S15PacketEntityRelMove
            || packet instanceof S17PacketEntityLookMove
            || packet instanceof S12PacketEntityVelocity
            || packet instanceof S32PacketConfirmTransaction) {
            this.receivePacket(packet);
         }
      }
      this.heldPackets.clear();
      releasing = false;
      this.backtrackBlocked = false;
   }

   @Override
   public void onPreMotion(EventMotion event) {
      // Track offset-ground state.
      if (Math.abs(mc.thePlayer.posY - Math.round(mc.thePlayer.posY)) > 0.01 && mc.thePlayer.onGround) {
         this.onOffsetGround = true;
      } else {
         this.onOffsetGround = false;
      }

      int hurtResistantTime = mc.thePlayer.hurtResistantTime;
      boolean flatOrFalling = Math.abs(mc.thePlayer.posY - Math.floor(mc.thePlayer.posY)) < 0.03 || mc.thePlayer.motionY < 0.0;
      if (hurtResistantTime == 1 && RisePortUtil.isMoving() && flatOrFalling && this.alwaysCancelVertical.getValue()) {
         RisePortUtil.strafe();
      } else if (hurtResistantTime == 1 && flatOrFalling && this.alwaysCancelVertical.getValue()) {
         mc.thePlayer.motionX *= -1.0;
         mc.thePlayer.motionZ *= -1.0;
      }
      // Rise also sets a custom player flag (crd) here; no vanilla equivalent
      // exists, so that write is dropped (documented).

      // Rise JumpEvent release: land while holding velocity with Speed on.
      if (mc.thePlayer.onGround && dj && this.speedEnabled() && mc.gameSettings.keyBindJump.isKeyDown()) {
         dj = false;
         double savedMotionX = mc.thePlayer.motionX;
         double savedMotionZ = mc.thePlayer.motionZ;
         this.releaseHeld();
         mc.thePlayer.motionX = savedMotionX;
         mc.thePlayer.motionZ = savedMotionZ;
      }
   }

   @Override
   public void onPostMotion() {
      // Rise PostStrafe release: air-time limit.
      if (RisePortUtil.getAirTicks() > 12 && dj) {
         dj = false;
         double savedMotionX = mc.thePlayer.motionX;
         double savedMotionZ = mc.thePlayer.motionZ;
         this.releaseHeld();
         if (!this.speedEnabled()) {
            mc.thePlayer.motionX = savedMotionX;
            mc.thePlayer.motionZ = savedMotionZ;
         }
      }
   }

   @Override
   public void onPreUpdate(EventUpdate event) {
      if (mc.thePlayer == null) {
         return;
      }
      // Rise PreUpdate release on landing (with the jump boost when holding
      // the jump key), matching the BlinkComponent.dispatch release path.
      if (mc.thePlayer.onGround && dj && !this.speedEnabled()) {
         dj = false;
         double savedMotionX = mc.thePlayer.motionX;
         double savedMotionZ = mc.thePlayer.motionZ;
         double savedMotionY = mc.thePlayer.motionY;
         this.releaseHeld();
         mc.thePlayer.jump();
         mc.thePlayer.motionX = savedMotionX;
         mc.thePlayer.motionZ = savedMotionZ;
         if (mc.gameSettings.keyBindJump.isKeyDown()) {
            float yawRadians;
            if (RisePortUtil.isMoving()) {
               yawRadians = (float) RisePortUtil.directionRadians();
            } else {
               yawRadians = (float) Math.toRadians(mc.thePlayer.rotationYaw);
            }
            mc.thePlayer.motionX = mc.thePlayer.motionX - MathHelper.sin(yawRadians) * 0.2F;
            mc.thePlayer.motionZ = mc.thePlayer.motionZ + MathHelper.cos(yawRadians) * 0.2F;
         }
         mc.thePlayer.motionY = savedMotionY;
      }
      // Rise BlinkComponent.a(50, ...) outbound blink while backtracking and
      // the Breaker.bedBroken release are dropped: no blink/bed-breaker
      // components exist in this project (documented).
   }

   @Override
   public void onPostUpdate() {
   }
}
