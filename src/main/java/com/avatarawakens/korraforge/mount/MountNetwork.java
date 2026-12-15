package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.net.Network;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Mount messages: the menu's ability button, the ability key (R), and which mount's menu is opening. */
public final class MountNetwork {
    private MountNetwork() {}

    /** Server -> client: the mount whose menu is about to open (so the client can add its ability button). */
    public static void screenOpening(ServerPlayer player, BendingMount mount) {
        Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MountScreen(mount.getId()));
    }

    public record MountScreen(int entityId) {
        public void encode(FriendlyByteBuf buf) { buf.writeVarInt(entityId); }

        public static MountScreen decode(FriendlyByteBuf buf) { return new MountScreen(buf.readVarInt()); }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.avatarawakens.korraforge.client.MountClient.openingMount = entityId);
        }
    }

    /** Client -> server: TOGGLE its ability (from the menu button), or MOVE (the ability key while riding). */
    public record MountAction(int action, int entityId) {
        public static final int TOGGLE = 0, MOVE = 1, ADD_CHEST = 2;

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(action);
            buf.writeVarInt(entityId);
        }

        public static MountAction decode(FriendlyByteBuf buf) { return new MountAction(buf.readVarInt(), buf.readVarInt()); }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (action == TOGGLE) {
                Entity e = player.level().getEntity(entityId);
                if (e instanceof BendingMount m && m.isOwnedBy(player) && m.distanceTo(player) < 8) {
                    m.setAbilityOn(!m.abilityOn());
                    player.displayClientMessage(Component.literal(m.abilityName() + ": " + (m.abilityOn() ? "ON" : "OFF"))
                            .withStyle(m.abilityOn() ? ChatFormatting.GREEN : ChatFormatting.RED), true);
                }
            } else if (action == ADD_CHEST) {
                // 2.14.2: from the menu button, because you can't right-click your own mount while riding it
                Entity e = player.level().getEntity(entityId);
                if (!(e instanceof BendingMount m) || !m.isOwnedBy(player) || m.distanceTo(player) > 8 || m.isBaby() || m.hasChest()) return;
                boolean creative = player.getAbilities().instabuild;
                int slot = -1;
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    if (player.getInventory().getItem(i).is(net.minecraft.world.item.Items.CHEST)) { slot = i; break; }
                }
                if (slot < 0 && !creative) {
                    player.displayClientMessage(Component.literal("You need a chest in your inventory").withStyle(ChatFormatting.RED), true);
                    return;
                }
                if (slot >= 0 && !creative) player.getInventory().getItem(slot).shrink(1);
                m.addChestFromMenu();
                player.displayClientMessage(Component.literal("Chest added: open the menu again to use it").withStyle(ChatFormatting.GREEN), true);
                player.closeContainer();
            } else if (action == MOVE) {
                if (player.getVehicle() instanceof BendingMount m && m.isOwnedBy(player)) {
                    if (m.isBaby()) return;
                    var hit = player.pick(24, 1.0f, false).getLocation();
                    if (!m.useMove(hit, null)) {
                        player.displayClientMessage(Component.literal("Not ready yet").withStyle(ChatFormatting.GRAY), true);
                    }
                }
            }
        }
    }
}
