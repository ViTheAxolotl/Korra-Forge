package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.net.Network;
import com.avatarawakens.korraforge.relic.RelicNetwork;
import com.avatarawakens.korraforge.relic.Relics;
import com.avatarawakens.korraforge.relic.SpecialRelic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The Sky Charm's double jump (movement is the client's job, so it happens here). */
@Mod.EventBusSubscriber(modid = KorraForge.MODID, value = Dist.CLIENT)
public final class RelicClient {
    private static boolean jumpWasDown, releasedInAir;
    /** Mid-air jumps used since leaving the ground (2.16.2: a Tier II/III Sky Charm gives 2/3). */
    private static int airJumps, airTicks;

    private RelicClient() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null) return;
        boolean down = mc.options.keyJump.isDown();
        if (p.onGround() || p.isInWater() || p.onClimbable()) {
            airJumps = 0;
            releasedInAir = false;
            airTicks = 0;
        } else {
            airTicks++;
            if (!down) releasedInAir = true;
        }
        // Only a fresh press in mid-air counts: let go of jump after leaving the ground, then press it again.
        // (Before, the normal jump's own press counted, so it felt like Jump Boost.)
        if (down && !jumpWasDown && releasedInAir && airTicks > 2 && airJumps < Relics.level(p, SpecialRelic.SKY_CHARM) && !p.getAbilities().flying && !p.isPassenger()
                && !p.isInWater() && !p.isFallFlying()) {
            airJumps++;
            releasedInAir = false;
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.62, v.z);
            p.fallDistance = 0;
            for (int i = 0; i < 10; i++) {
                p.level().addParticle(ParticleTypes.CLOUD, p.getX() + (p.getRandom().nextDouble() - 0.5), p.getY(),
                        p.getZ() + (p.getRandom().nextDouble() - 0.5), 0, -0.05, 0);
            }
            Network.CHANNEL.sendToServer(new RelicNetwork(0));
        }
        jumpWasDown = down;
    }
}
