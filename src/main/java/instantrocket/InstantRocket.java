package instantrocket;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class InstantRocket implements ClientModInitializer {
    private static final int MAX_TICKS = 6; // 300ms
    private int ticksLeft = 0;
    private final Set<Integer> oldRockets = new HashSet<>();

    @Override
    public void onInitializeClient() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            Minecraft client = Minecraft.getInstance();
            if (world.isClientSide && player == client.player && player.isFallFlying()
                    && player.getItemInHand(hand).is(Items.FIREWORK_ROCKET)) {
                PlayerInfo entry = client.getConnection().getPlayerInfo(player.getUUID());
                int ping = entry == null ? 0 : entry.getLatency();
                ticksLeft = Math.min(MAX_TICKS, ping / 50);
                oldRockets.clear();
                for (FireworkRocketEntity r : rocketsNear(client.player)) oldRockets.add(r.getId());
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            if (ticksLeft <= 0) return;
            if (player == null || client.level == null || !player.isFallFlying()) {
                ticksLeft = 0;
                return;
            }
            // stop as soon as the real rocket arrives from the server
            for (FireworkRocketEntity r : rocketsNear(player)) {
                if (!oldRockets.contains(r.getId())) {
                    ticksLeft = 0;
                    return;
                }
            }
            Vec3 look = player.getLookAngle();
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.add(look.scale(0.1).add(look.scale(1.5).subtract(v).scale(0.5))));
            ticksLeft--;
        });
    }

    private static List<FireworkRocketEntity> rocketsNear(LocalPlayer player) {
        return player.level().getEntitiesOfClass(FireworkRocketEntity.class,
                player.getBoundingBox().inflate(8));
    }
}
