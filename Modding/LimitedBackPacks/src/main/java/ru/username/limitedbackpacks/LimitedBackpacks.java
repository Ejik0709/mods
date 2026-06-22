package ru.username.limitedbackpacks;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientTickEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Sophisticated Backpacks
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;

@Mod(LimitedBackpacks.MODID)
public class LimitedBackpacks {
    public static final String MODID = "limitedbackpacks";

    public LimitedBackpacks() {
        MinecraftForge.EVENT_BUS.register(new CommonHandler());
        MinecraftForge.EVENT_BUS.register(new ClientHandler());
    }

    // =========================
    // ПОДСЧЁТ ВСЕХ РЮКЗАКОВ
    // =========================
    private static int countBackpacks(Player player) {
        int count = 0;

        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.getItem() instanceof BackpackItem) {
                count += stack.getCount();
            }
        }

        return count;
    }

    // =========================
    // СЕРВЕР (ЭФФЕКТЫ)
    // =========================
    public static class CommonHandler {

        @SubscribeEvent
        public void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;

            Player player = event.player;
            int backpacks = countBackpacks(player);

            if (backpacks > 1) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN,
                        40,
                        3,
                        false,
                        false,
                        true
                ));

                player.addEffect(new MobEffectInstance(
                        MobEffects.DIG_SLOWDOWN,
                        40,
                        0,
                        false,
                        false,
                        true
                ));
            } else {
                player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                player.removeEffect(MobEffects.DIG_SLOWDOWN);
            }
        }
    }

    // =========================
    // КЛИЕНТ (СООБЩЕНИЕ)
    // =========================
    public static class ClientHandler {

        private int messageTimer = 0;
        private boolean wasOverloaded = false;

        @SubscribeEvent
        public void onClientTick(ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;

            Player player = mc.player;
            int backpacks = countBackpacks(player);

            if (backpacks > 1) {
                if (!wasOverloaded) {
                    mc.gui.setOverlayMessage(
                            Component.translatable("message.limitedbackpacks.too_many_backpacks"),
                            false
                    );
                    messageTimer = 100; // 5 секунд
                    wasOverloaded = true;
                }
            } else {
                wasOverloaded = false;
            }

            if (messageTimer > 0) {
                messageTimer--;
            }
        }
    }
                }
