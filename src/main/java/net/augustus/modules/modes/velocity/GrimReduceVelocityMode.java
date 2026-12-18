package net.augustus.modules.modes.velocity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.augustus.ClientManagers;
import net.augustus.events.EventMotion;
import net.augustus.events.EventMoveInput;
import net.augustus.events.EventPacket;
import net.augustus.events.listeners.MotionListener;
import net.augustus.events.listeners.MoveInputListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.events.listeners.UpdateListener;
import net.augustus.events.EventUpdate;
import net.augustus.modules.combat.Velocity;
import net.augustus.modules.movement.Speed;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.RisePortUtil;
import net.augustus.viaversion.ViaAugustus;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.util.Vec3;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;

/**
 * Ported from Rise GrimReduceVelocity (module/impl/combat/velocity/GrimReduceVelocity.java).
 * Same logic: delay (blink) incoming self-velocity and its follow-up packets
 * while the damage-reduction window is active, release them on the ground /
 * timer / air-time conditions, the reduce-window rotation towards targets,
 * the forced forward input while rotating, jump-reset input, and the extra
 * hit (attack + swing order depends on the target protocol, like Rise).
 * Mappings: Zl -> RisePortUtil.getSetbackTicks(); ae -> hurtResistantTime;
 * tR -> RisePortUtil.getAirTicks(); BlinkComponent.dispatch + PacketUtil.receive
 * -> local heldPackets replayed through the vanilla NetHandlerPlayClient
 * handlers (bypasses the receive event, same as Rise's no-event receive);
 * BadPacketsComponent checks dropped (component absent - documented);
 * KillAura.jE -> ClientManagers.moduleManager.killAura.target;
 * TargetComponent.f(range) -> RisePortUtil.targetsInRange(range);
 * RotationComponent.setRotations -> direct yaw/pitch set; obfuscated Rise
 * packets 'ad'/'z' (unknown types) not held; ViaLoadingBase target version
 * -> ViaAugustus.targetProtocolVersion.
 */
public class GrimReduceVelocityMode extends VelocityMode implements PacketListener, UpdateListener, MotionListener, MoveInputListener {

   private final SettingGroup options;
   private final DoubleValue reduceTicks;
   private final DoubleValue teleportDisableTicks;
   private final DoubleValue range;
   private final BooleanValue onSwingDisableOnAura;
   private final BooleanValue rotations;
   private final BooleanValue delayPlus;
   private final BooleanValue extraHit;
   private final BooleanValue delayTillGround;
   private final BooleanValue jumpReset;

   private final List<Packet> delayedPackets = new ArrayList<Packet>();
   public static boolean dj = false;
   public static boolean flushingPackets = false;
   private boolean shouldReduce = false;
   private boolean pendingJumpReset = false;

   public GrimReduceVelocityMode(Velocity velocity, SettingGroup group) {
      super(velocity, group, "Grim Reduce");
      this.options = new SettingGroup(this.parentModule, "GrimReduceOptions", true, this.modeSetting).visibleWhen(() -> this.isSelected());
      this.reduceTicks = new DoubleValue(this.parentModule, "ReduceTicks", 14.0, 1.0, 20.0, 0, this.options);
      this.teleportDisableTicks = new DoubleValue(this.parentModule, "TeleportDisableTicks", 2.0, 1.0, 7.0, 0, this.options);
      this.range = new DoubleValue(this.parentModule, "Range", 8.0, 1.0, 100.0, 0, this.options);
      this.onSwingDisableOnAura = new BooleanValue(this.parentModule, "OnSwingDisableOnAura", true, this.options);
      this.rotations = new BooleanValue(this.parentModule, "Rotate", false, this.options);
      this.delayPlus = new BooleanValue(this.parentModule, "DelayPlus", false, this.options);
      this.extraHit = new BooleanValue(this.parentModule, "ExtraHit", true, this.options);
      this.delayTillGround = new BooleanValue(this.parentModule, "DelayTillGround", true, this.options);
      this.jumpReset = new BooleanValue(this.parentModule, "JumpReset", true, this.options);
   }

   public static BiFunction factory() {
      return (obj, obj2) -> new GrimReduceVelocityMode((Velocity) obj, (SettingGroup) obj2);
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(26);
      this.toggleEventSubscription(43);
      this.toggleEventSubscription(18);
      this.toggleEventSubscription(21);
   }

   @Override
   public void onEnable() {
      this.delayedPackets.clear();
      dj = false;
      this.shouldReduce = false;
      this.pendingJumpReset = false;
   }

   @Override
   public void onDisable() {
      this.releasePackets();
      dj = false;
      this.shouldReduce = false;
      this.pendingJumpReset = false;
   }

   private void releasePackets() {
      if (this.delayedPackets.isEmpty()) {
         return;
      }
      flushingPackets = true;
      for (Packet packet : this.delayedPackets) {
         this.receivePacket(packet);
      }
      this.delayedPackets.clear();
      flushingPackets = false;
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

   private boolean grimFastFallEnabled() {
      net.augustus.modules.movement.Speed speed = ClientManagers.moduleManager.speed;
      if (speed.isToggled() && speed.getActiveMode() instanceof net.augustus.modules.modes.speed.GrimSpeedMode) {
         return ((net.augustus.modules.modes.speed.GrimSpeedMode) speed.getActiveMode()).isFastFallEnabled();
      }
      return false;
   }

   @Override
   public void onPacketReceive(EventPacket event) {
      if (mc.thePlayer == null) {
         return;
      }
      if (flushingPackets
         || RisePortUtil.getSetbackTicks() < 3
         || mc.thePlayer.isInWeb()
         || (!this.delayTillGround.getValue() && !this.delayPlus.getValue())
         || this.grimFastFallEnabled()) {
         return;
      }
      Packet packet = event.getPacket();
      if (packet instanceof S12PacketEntityVelocity) {
         S12PacketEntityVelocity s12 = (S12PacketEntityVelocity) packet;
         if (s12.getEntityID() == mc.thePlayer.getEntityId()) {
            this.pendingJumpReset = true;
            this.delayedPackets.add(s12);
            dj = true;
            event.cancel();
         }
      } else if (packet instanceof S32PacketConfirmTransaction) {
         if (dj) {
            this.delayedPackets.add(packet);
            event.cancel();
         }
      } else if (packet instanceof S14PacketEntity) {
         if (dj) {
            this.delayedPackets.add(packet);
            event.cancel();
         }
      }
      // Rise also holds two obfuscated packet types ('ad', 'z'); their
      // identities are unknown, so they pass through (documented).
   }

   @Override
   public void onPreUpdate(EventUpdate event) {
      // Rise PreUpdate (very low priority) block: compute shouldReduce.
      this.shouldReduce = false;
      if (mc.thePlayer.ticksExisted <= 20) {
         return;
      }
      if (this.grimFastFallEnabled()) {
         return;
      }
      EntityLivingBase target = this.resolveTarget();
      if (target == null) {
         return;
      }
      boolean scaffoldEnabled = ClientManagers.moduleManager.scaffold.isToggled();
      if (mc.thePlayer.hurtResistantTime < 7 && this.rotations.getValue() && !scaffoldEnabled) {
         this.lookAt(target);
      }
      if (mc.thePlayer.hurtResistantTime <= this.reduceTicks.getValue()
         && !scaffoldEnabled
         && RisePortUtil.getSetbackTicks() > this.teleportDisableTicks.getValue()) {
         this.shouldReduce = true;
      }

      // Rise extra hit: attack the closest target inside the reduce window.
      if (target != null
         && this.extraHit.getValue()
         && mc.thePlayer.hurtResistantTime <= this.reduceTicks.getValue() + 1
         && !scaffoldEnabled
         && RisePortUtil.getSetbackTicks() > this.teleportDisableTicks.getValue()) {
         if (ViaAugustus.targetProtocolVersion.newerThan(ProtocolVersion.v1_8)) {
            mc.playerController.attackEntity(mc.thePlayer, target);
            mc.thePlayer.sendQueue.addToSendQueue(new C0APacketAnimation());
         } else {
            mc.thePlayer.sendQueue.addToSendQueue(new C0APacketAnimation());
            mc.playerController.attackEntity(mc.thePlayer, target);
         }
      }
   }

   /** Rise PreUpdate (normal priority) block: release conditions. */
   public void onPreUpdate() {
      if (mc.thePlayer == null) {
         return;
      }
      EntityLivingBase killAuraTarget = ClientManagers.moduleManager.killAura.target;
      boolean release;
      if (mc.thePlayer.onGround && dj && !this.delayPlus.getValue()) {
         release = true;
      } else if (RisePortUtil.getSetbackTicks() < 3 && dj) {
         release = true;
      } else if (this.delayPlus.getValue()
         && (mc.thePlayer.onGround || !this.delayTillGround.getValue())
         && dj
         && (killAuraTarget == null || RisePortUtil.distanceTo(killAuraTarget) < 2.7)) {
         release = true;
      } else {
         release = RisePortUtil.getAirTicks() > 25 && dj;
      }
      if (release) {
         dj = false;
         this.releasePackets();
      }
   }

   @Override
   public void onPreMotion(EventMotion event) {
      this.pendingJumpReset = false;
   }

   @Override
   public void onPostMotion() {
   }

   @Override
   public void onPreMoveInput(EventMoveInput event) {
      if (this.pendingJumpReset && this.jumpReset.getValue()) {
         event.setJump(true);
      }
      if (mc.thePlayer.hurtResistantTime < 7 && this.rotations.getValue() && !ClientManagers.moduleManager.scaffold.isToggled()) {
         event.setMoveForward(1.0F);
         event.setMoveStrafe(0.0F);
      }
   }

   @Override
   public void onPostMoveInput(EventMoveInput event) {
   }

   private EntityLivingBase resolveTarget() {
      EntityLivingBase killAuraTarget = ClientManagers.moduleManager.killAura.target;
      if (killAuraTarget != null && killAuraTarget.isEntityAlive()) {
         return killAuraTarget;
      }
      List<EntityLivingBase> list = RisePortUtil.targetsInRange(this.range.getValue());
      return list.isEmpty() ? null : list.get(0);
   }

   /** Rise lookAt(): rotate down onto the target with a small random pitch. */
   private void lookAt(Entity entity) {
      if (entity == null || mc.thePlayer == null) {
         return;
      }
      float[] rotations = RisePortUtil.rotationTo(
         entity.posX + (entity.posX - entity.prevPosX) * 0.0,
         entity.posY + entity.height * 0.85,
         entity.posZ + (entity.posZ - entity.prevPosZ) * 0.0);
      mc.thePlayer.rotationYaw = rotations[0];
      mc.thePlayer.rotationPitch = (float) (90.0 - Math.random() * 0.1);
   }
}
