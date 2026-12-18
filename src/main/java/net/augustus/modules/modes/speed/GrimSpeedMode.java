package net.augustus.modules.modes.speed;

import net.augustus.events.EventMotion;
import net.augustus.events.EventMoveInput;
import net.augustus.events.EventPacket;
import net.augustus.modules.movement.Speed;
import net.augustus.utils.RisePortUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

/**
 * Ported from Rise GrimSpeed (module/impl/movement/speed/GrimSpeed.java).
 * Same logic: in-player push + moveFlying nudge, optional fast-fall with a
 * toggling on-ground spoof, mid-air rotation when fast fall is off, and the
 * conditional auto-jump gated on held velocity.
 * Mappings: RotationComponent.setRotations -> direct yaw/pitch set (our
 * rotation system has no MovementFix equivalent); GrimVelocity.dj -> local
 * heldVelocity flag (set when an airborne S12 is held, cleared on landing);
 * GrimVelocity.velocityTicks is never modified in Rise, so its
 * (velocityTicks == 0 || >= 6) term is always true and was dropped.
 * startFallFlying: Rise sends the ViaVersion 1.9 elytra PLAYER_COMMAND; our
 * project ships ViaVersion (build.gradle), so the same packet is sent when
 * the server version is 1.9+, otherwise it is a no-op like on 1.8.9 servers.
 * Settings (Bounding Box Size, in Player Speed, Move Flying Increase, Fast
 * Fall) live on the Speed module, read through this.speed.
 */
public class GrimSpeedMode extends SpeedMode {

   private int airTicks = 0;
   private int groundSpoof = 0;
   private boolean heldVelocity = false;
   private int velocityTicks = 0;

   public GrimSpeedMode(String name, Speed speed) {
      super(name, speed);
   }

   /** Used by GrimReduceVelocity's fast-fall gate (Rise GrimSpeed.fastFall). */
   public boolean isFastFallEnabled() {
      return this.speed.grimFastFall.getValue();
   }

   @Override
   public void onEnable() {
      this.airTicks = 0;
      this.groundSpoof = 0;
      this.heldVelocity = false;
      this.velocityTicks = 0;
   }

   @Override
   public void onDisable() {
      mc.gameSettings.keyBindSneak.setPressed(false);
      mc.gameSettings.keyBindJump.setPressed(false);
      this.airTicks = 0;
      this.groundSpoof = 0;
   }

   @Override
   public void onPreUpdate() {
      if (!mc.thePlayer.onGround) {
         this.airTicks++;
      } else {
         this.airTicks = 0;
         this.heldVelocity = false;
      }
      if (this.velocityTicks < 1000) {
         this.velocityTicks++;
      }

      boolean diagonalForward = (mc.gameSettings.keyBindForward.isKeyDown() && mc.gameSettings.keyBindRight.isKeyDown())
         || (mc.gameSettings.keyBindForward.isKeyDown() && mc.gameSettings.keyBindLeft.isKeyDown());
      if (!mc.thePlayer.isInWeb
         && !mc.thePlayer.onGround
         && !diagonalForward
         && !this.speed.grimFastFall.getValue()) {
         mc.thePlayer.rotationYaw = mc.thePlayer.rotationYaw + 45.0F + (float) Math.random();
      }
   }

   @Override
   public void onPostUpdate() {
      // Rise PostMotion listener: fast-fall elytra spoof sequence.
      if (this.speed.grimFastFall.getValue()) {
         if (!mc.thePlayer.onGround && this.groundSpoof >= 0) {
            if (this.airTicks < 1 || this.airTicks > 5) {
               return;
            }
            this.startFallFlying();
            mc.thePlayer.setSneaking(false);
            if (this.airTicks == 2) {
               mc.thePlayer.jump();
            }
         }
      }
   }

   @Override
   public void onMotion(EventMotion event) {
      // Rise PreMotion listener: toggling on-ground spoof for fast fall.
      if (this.speed.grimFastFall.getValue()) {
         if (this.groundSpoof == 0) {
            this.groundSpoof = event.isOnGround() ? 1 : 0;
         } else {
            this.groundSpoof = 0;
         }
         event.setOnGround(this.groundSpoof != 0);
         if (mc.thePlayer.onGround) {
            mc.thePlayer.jump();
         }
      }

      // Rise Strafe listener: entity push, moveFlying nudge, conditional jump.
      double box = this.speed.grimBoundingBoxSize.getValue();
      for (Object obj : mc.theWorld.loadedEntityList) {
         if (obj instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) obj;
            if (living != mc.thePlayer
               && mc.thePlayer.getEntityBoundingBox().expand(box, box, box).intersectsWith(living.getEntityBoundingBox())) {
               RisePortUtil.moveFlying(this.speed.grimInPlayerSpeed.getValue());
            }
         }
      }
      RisePortUtil.moveFlying(this.speed.grimMoveFlyingIncrease.getValue());

      if ((!this.heldVelocity || !mc.thePlayer.onGround)
         && mc.thePlayer.hurtTime == 0
         && mc.thePlayer.onGround
         && mc.gameSettings.keyBindJump.isKeyDown()) {
         mc.thePlayer.jump();
      }
   }

   @Override
   public void onMoveEntity(net.augustus.events.EventMoveEntity event) {
   }

   @Override
   public void onPreMoveInput(EventMoveInput event) {
   }

   @Override
   public void onReadPacket(EventPacket event) {
      // Rise GrimVelocity hold-tracking used by the jump gate: an airborne
      // velocity packet is held (cancelled), cleared when we land.
      if (mc.thePlayer == null) {
         return;
      }
      if (event.getPacket() instanceof S12PacketEntityVelocity) {
         S12PacketEntityVelocity s12 = (S12PacketEntityVelocity) event.getPacket();
         if (s12.getEntityID() == mc.thePlayer.getEntityId()) {
            this.velocityTicks = 0;
            if (!mc.thePlayer.onGround) {
               this.heldVelocity = true;
            }
         }
      }
   }

   /** Rise GrimSpeed.startFallFlying() - 1.9+ elytra start via ViaVersion (via-rewind present in build.gradle). */
   private void startFallFlying() {
      if (!net.augustus.viaversion.ViaAugustus.targetProtocolVersion.newerThanOrEqualTo(
         com.viaversion.viaversion.api.protocol.version.ProtocolVersion.v1_9)) {
         return;
      }
      try {
         io.netty.channel.Channel channel = mc.getNetHandler().getNetworkManager().getChannel();
         com.viaversion.viaversion.api.connection.UserConnection connection = null;
         for (com.viaversion.viaversion.api.connection.UserConnection candidate
            : com.viaversion.viaversion.api.Via.getManager().getConnectionManager().getConnections()) {
            if (candidate.getChannel() == channel) {
               connection = candidate;
               break;
            }
         }
         if (connection == null) {
            return;
         }
         com.viaversion.viaversion.api.protocol.packet.PacketWrapper wrapper =
            com.viaversion.viaversion.api.protocol.packet.PacketWrapper.create(
               com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_9.PLAYER_COMMAND, connection);
         wrapper.write(com.viaversion.viaversion.api.type.Types.VAR_INT, mc.thePlayer.getEntityId());
         wrapper.write(com.viaversion.viaversion.api.type.Types.VAR_INT, 8);
         wrapper.write(com.viaversion.viaversion.api.type.Types.VAR_INT, 0);
         wrapper.sendToServer(com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8.class);
      } catch (Throwable ignored) {
      }
   }
}
