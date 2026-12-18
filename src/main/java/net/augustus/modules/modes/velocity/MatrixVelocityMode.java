package net.augustus.modules.modes.velocity;

import java.util.function.BiFunction;
import net.augustus.ClientManagers;
import net.augustus.events.EventMotion;
import net.augustus.events.EventPacket;
import net.augustus.events.listeners.MotionListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.modules.combat.Velocity;
import net.augustus.modules.movement.Speed;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.RisePortUtil;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

/**
 * Ported from Rise MatrixVelocity (module/impl/combat/velocity/MatrixVelocity.java).
 * Same logic: apply the vertical component of an incoming self-velocity
 * packet, cancel the packet when grounded-moving without Speed, strafe
 * corrections on the damage window (with the Speed/Flight cross-checks), and
 * the small grounded motionY nudge.
 * Mappings: tR -> RisePortUtil.getAirTicks(); ae -> hurtResistantTime;
 * Flight module absent in this project -> its checks evaluate as disabled;
 * the TeleportEvent listener only computed an unused value in Rise and was
 * dropped.
 */
public class MatrixVelocityMode extends VelocityMode implements PacketListener, MotionListener {

   public MatrixVelocityMode(Velocity velocity, SettingGroup group) {
      super(velocity, group, "Matrix");
   }

   public static BiFunction factory() {
      return (obj, obj2) -> new MatrixVelocityMode((Velocity) obj, (SettingGroup) obj2);
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(26);
      this.toggleEventSubscription(18);
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void onPacketReceive(EventPacket event) {
      if (mc.thePlayer == null) {
         return;
      }
      if (event.getPacket() instanceof S12PacketEntityVelocity) {
         S12PacketEntityVelocity s12 = (S12PacketEntityVelocity) event.getPacket();
         if (s12.getEntityID() == mc.thePlayer.getEntityId()) {
            mc.thePlayer.motionY = (double) s12.getMotionY() / 8000.0;
            boolean speedEnabled = ClientManagers.moduleManager.speed.isToggled();
            if (!speedEnabled && RisePortUtil.isMoving()) {
               event.cancel();
            }
         }
      }
   }

   @Override
   public void onPreMotion(EventMotion event) {
      int hurtResistantTime = mc.thePlayer.hurtResistantTime;
      boolean speedEnabled = ClientManagers.moduleManager.speed.isToggled();
      if (!RisePortUtil.isMoving() && hurtResistantTime == 1) {
         mc.thePlayer.motionX *= -0.1;
         mc.thePlayer.motionZ *= -0.1;
      } else if (hurtResistantTime == 1 && !speedEnabled) {
         RisePortUtil.strafe();
      }
      if (hurtResistantTime < 6 && speedEnabled) {
         RisePortUtil.strafe();
      } else if (hurtResistantTime > 1 && !speedEnabled && hurtResistantTime < 15) {
         // Rise also checks !Flight.isToggled(); the Flight module is absent
         // in this project, so that term is always true here.
         mc.thePlayer.motionY -= 0.00348;
      }
   }

   @Override
   public void onPostMotion() {
   }
}
