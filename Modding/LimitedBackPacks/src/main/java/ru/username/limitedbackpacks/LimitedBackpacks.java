package ru.username.limitedbackpacks;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

@Mod(LimitedBackpacks.MODID)
public class LimitedBackpacks {
    public static final String MODID = "limitedbackpacks";

    public LimitedBackpacks() {
        MinecraftForge.EVENT_BUS.register(new ServerHandler());
        MinecraftForge.EVENT_BUS.register(new ClientHandler());
    }

    // Безопасное получение эффекта по его ID (2 - Замедление, 4 - Усталость)
    private static Object getEffectById(int id) {
        try {
            Method m = Class.forName("net.minecraft.world.effect.MobEffect").getMethod("m_19448_", int.class);
            return m.invoke(null, id);
        } catch (Exception e) {
            try {
                Method m = Class.forName("net.minecraft.world.effect.MobEffect").getMethod("byId", int.class);
                return m.invoke(null, id);
            } catch (Exception ignored) {}
        }
        return null;
    }

    // Полностью изолированный подсчет рюкзаков через глубокую рефлексию скрытых полей
    @SuppressWarnings("unchecked")
    private static int countBackpacks(Object playerObj) {
        if (playerObj == null) return 0;
        int count = 0;
        try {
            Object invObj = null;
            Class<?> playerClass = playerObj.getClass();
            
            // Ищем скрытое поле инвентаря по всей цепочке наследования класса игрока
            while (playerClass != null && invObj == null) {
                try {
                    Field f = playerClass.getDeclaredField("inventory");
                    f.setAccessible(true);
                    invObj = f.get(playerObj);
                } catch (Exception e) {
                    try {
                        Field f = playerClass.getDeclaredField("f_36093_"); // Точное SRG-имя для inventory
                        f.setAccessible(true);
                        invObj = f.get(playerObj);
                    } catch (Exception ignored) {}
                }
                playerClass = playerClass.getSuperclass();
            }
            
            if (invObj == null) return 0;

            // Ищем список предметов внутри класса инвентаря
            List<Object> itemsList = null;
            try {
                Field f = invObj.getClass().getDeclaredField("items");
                f.setAccessible(true);
                itemsList = (List<Object>) f.get(invObj);
            } catch (Exception e) {
                try {
                    Field f = invObj.getClass().getDeclaredField("f_35974_"); // Точное SRG-имя для списка items
                    f.setAccessible(true);
                    itemsList = (List<Object>) f.get(invObj);
                } catch (Exception ignored) {}
            }
            
            if (itemsList == null) return 0;

            // Перебираем стаки предметов в инвентаре
            for (Object itemStack : itemsList) {
                if (itemStack == null) continue;
                
                Object itemObj = null;
                try {
                    Field f = itemStack.getClass().getDeclaredField("item");
                    f.setAccessible(true);
                    itemObj = f.get(itemStack);
                } catch (Exception e) {
                    try {
                        Field f = itemStack.getClass().getDeclaredField("f_41582_"); // Точное SRG-имя для item
                        f.setAccessible(true);
                        itemObj = f.get(itemStack);
                    } catch (Exception ignored) {}
                }
                if (itemObj == null) continue;

                // Защищенная текстовая проверка класса предмета
                String className = itemObj.getClass().getName().toLowerCase();
                if (className.contains("backpack")) {
                    int stackCount = 1;
                    try {
                        Field f = itemStack.getClass().getDeclaredField("count");
                        f.setAccessible(true);
                        stackCount = f.getInt(itemStack);
                    } catch (Exception e) {
                        try {
                            Field f = itemStack.getClass().getDeclaredField("f_41581_"); // Точное SRG-имя для count
                            f.setAccessible(true);
                            stackCount = f.getInt(itemStack);
                        } catch (Exception ignored) {}
                    }
                    count += stackCount;
                }
            }
        } catch (Exception ignored) {}
        return count;
    }

    public static class ServerHandler {
        @SubscribeEvent
        public void onPlayerTick(PlayerTickEvent event) {
            if (event.phase == TickEvent.Phase.END && event.side.isServer()) {
                Object player = event.player;
                if (player == null) return;

                int backpackCount = countBackpacks(player);

                Object slowEffect = getEffectById(2);
                Object digEffect = getEffectById(4);
                if (slowEffect == null || digEffect == null) return;

                if (backpackCount >= 5) {
                    try {
                        Class<?> instanceClass = Class.forName("net.minecraft.world.effect.MobEffectInstance");
                        Class<?> effectClass = Class.forName("net.minecraft.world.effect.MobEffect");
                        Object instance1 = instanceClass.getConstructor(effectClass, int.class, int.class, boolean.class, boolean.class, boolean.class)
                                .newInstance(slowEffect, 39, 3, false, false, true);
                        Object instance2 = instanceClass.getConstructor(effectClass, int.class, int.class, boolean.class, boolean.class, boolean.class)
                                .newInstance(digEffect, 39, 0, false, false, true);

                        Method addEff = player.getClass().getMethod("m_7292_", instanceClass);
                        addEff.invoke(player, instance1);
                        addEff.invoke(player, instance2);
                    } catch (Exception ignored) {}
                } else {
                    try {
                        Class<?> effectClass = Class.forName("net.minecraft.world.effect.MobEffect");
                        Method hasEff = player.getClass().getMethod("m_21051_", effectClass);
                        Method remEff = player.getClass().getMethod("m_21195_", effectClass);

                        if ((boolean) hasEff.invoke(player, slowEffect)) {
                            remEff.invoke(player, slowEffect);
                            remEff.invoke(player, digEffect);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
    }

    public static class ClientHandler {
        private int checkCooldown = 0;
        private boolean hasSentMessage = false;

        @SubscribeEvent
        public void onClientPlayerTick(PlayerTickEvent event) {
            if (event.phase == TickEvent.Phase.END && event.side.isClient()) {
                Object player = event.player;
                if (player == null) return;

                checkCooldown++;
                if (checkCooldown >= 10) {
                    checkCooldown = 0;
                    int backpackCount = countBackpacks(player);

                    if (backpackCount >= 5) {
                        if (!hasSentMessage) {
                            try {
                                Method m = player.getClass().getMethod("m_213846_", net.minecraft.network.chat.Component.class);
                                m.invoke(player, net.minecraft.network.chat.Component.literal("Вы несете слишком много рюкзаков! Тяжело идти..."));
                                hasSentMessage = true;
                            } catch (Exception e) {
                                try {
                                    Method m = player.getClass().getMethod("sendSystemMessage", net.minecraft.network.chat.Component.class);
                                    m.invoke(player, net.minecraft.network.chat.Component.literal("Вы несете слишком много рюкзаков! Тяжело идти..."));
                                    hasSentMessage = true;
                                } catch (Exception ignored) {}
                            }
                        }
                    } else {
                        hasSentMessage = false;
                    }
                }
            }
        }
    }
}
