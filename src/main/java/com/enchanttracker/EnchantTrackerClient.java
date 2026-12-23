package com.enchanttracker;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public class EnchantTrackerClient implements ClientModInitializer {
    private static final int VERIFY_DELAY_TICKS = 3;
    private static final long DUPLICATE_BREAK_COOLDOWN_MS = 300L;

    private static KeyMapping moveHudKey;
    private static int ticksSinceSave = 0;
    private static boolean dirty = false;
    private static final Map<BlockPos, PendingBreak> pendingBreaks = new LinkedHashMap<>();
    private static final Map<BlockPos, Long> recentBreaks = new HashMap<>();

    private static class PendingBreak {
        final BlockState originalState;
        int ticksLeft;

        PendingBreak(BlockState originalState, int ticksLeft) {
            this.originalState = originalState;
            this.ticksLeft = ticksLeft;
        }
    }

    @Override
    public void onInitializeClient() {
        TrackerConfig.load();

        moveHudKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.enchanttracker.move_hud", InputConstants.KEY_H, KeyMapping.Category.MISC),
                KeyMappingContext.IN_GAME
        );

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("enchanttracker", "hud"),
                EnchantTrackerHud::render
        );

        // Auto-scan the enchantment menu whenever a screen is open
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            MenuScanner.scan(screen);
            ScreenEvents.afterTick(screen).register(MenuScanner::scan);
        });

        // Queue block break for 3-tick server verification (filters out ghost blocks)
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            TrackerConfig cfg = TrackerConfig.INSTANCE;
            if (!cfg.enabled || cfg.entries.isEmpty()) return;
            if (state.isAir()) return;

            BlockPos key = pos.immutable();
            long now = System.currentTimeMillis();
            Long lastCounted = recentBreaks.get(key);
            if (lastCounted != null && (now - lastCounted) < DUPLICATE_BREAK_COOLDOWN_MS) {
                return;
            }

            pendingBreaks.putIfAbsent(key, new PendingBreak(state, VERIFY_DELAY_TICKS));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (moveHudKey.consumeClick()) {
                client.gui.setScreen(new HudPositionScreen());
            }

            if (client.level == null || client.player == null) {
                pendingBreaks.clear();
            } else if (!pendingBreaks.isEmpty()) {
                TrackerConfig cfg = TrackerConfig.INSTANCE;
                long now = System.currentTimeMillis();
                var it = pendingBreaks.entrySet().iterator();

                while (it.hasNext()) {
                    Map.Entry<BlockPos, PendingBreak> mapEntry = it.next();
                    PendingBreak pending = mapEntry.getValue();
                    if (--pending.ticksLeft > 0) continue;

                    BlockPos pos = mapEntry.getKey();
                    it.remove();

                    // Only count if the block actually changed (not snapped back by the server)
                    BlockState currentState = client.level.getBlockState(pos);
                    if (currentState.equals(pending.originalState)) continue;

                    recentBreaks.put(pos, now);
                    if (recentBreaks.size() > 64) {
                        recentBreaks.entrySet().removeIf(e -> (now - e.getValue()) > 1000L);
                    }

                    if (!cfg.enabled || cfg.entries.isEmpty()) continue;

                    for (TrackerConfig.EnchantEntry entry : cfg.entries) {
                        int before = entry.current;
                        entry.current++;
                        dirty = true;

                        if (before < entry.target && entry.current >= entry.target) {
                            client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
                            client.player.sendSystemMessage(
                                    Component.literal("§a[Enchant Tracker] " + entry.name + " is ready to upgrade!")
                            );
                        }
                    }
                }
            }

            if (dirty && ++ticksSinceSave >= 100) {
                TrackerConfig.save();
                dirty = false;
                ticksSinceSave = 0;
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("etrack")
                        .then(ClientCommands.literal("move")
                                .executes(ctx -> {
                                    ctx.getSource().getClient().execute(() ->
                                            ctx.getSource().getClient().gui.setScreen(new HudPositionScreen()));
                                    return 1;
                                }))
                        .then(ClientCommands.literal("toggle")
                                .executes(ctx -> {
                                    TrackerConfig.INSTANCE.enabled = !TrackerConfig.INSTANCE.enabled;
                                    TrackerConfig.save();
                                    ctx.getSource().sendFeedback(Component.literal(
                                            "§b[Enchant Tracker] HUD " + (TrackerConfig.INSTANCE.enabled ? "enabled" : "hidden")));
                                    return 1;
                                }))
                        .then(ClientCommands.literal("clear")
                                .executes(ctx -> {
                                    TrackerConfig.INSTANCE.entries.clear();
                                    TrackerConfig.save();
                                    ctx.getSource().sendFeedback(Component.literal("§b[Enchant Tracker] Cleared all tracked enchantments."));
                                    return 1;
                                }))
                        .then(ClientCommands.literal("debug")
                                .executes(ctx -> {
                                    if (MenuScanner.lastSeenLines.isEmpty()) {
                                        ctx.getSource().sendFeedback(Component.literal("§7[Enchant Tracker] No menu text captured yet."));
                                        return 1;
                                    }
                                    ctx.getSource().sendFeedback(Component.literal("§b[Enchant Tracker] Last menu text:"));
                                    int limit = Math.min(MenuScanner.lastSeenLines.size(), 15);
                                    for (int i = 0; i < limit; i++) {
                                        ctx.getSource().sendFeedback(Component.literal("§7[" + i + "] §f" + MenuScanner.lastSeenLines.get(i)));
                                    }
                                    return 1;
                                }))
                        .then(ClientCommands.literal("list")
                                .executes(ctx -> {
                                    if (TrackerConfig.INSTANCE.entries.isEmpty()) {
                                        ctx.getSource().sendFeedback(Component.literal("§7[Enchant Tracker] No enchantments tracked."));
                                        return 1;
                                    }
                                    ctx.getSource().sendFeedback(Component.literal("§b[Enchant Tracker] Tracked:"));
                                    for (TrackerConfig.EnchantEntry e : TrackerConfig.INSTANCE.entries) {
                                        int left = Math.max(0, e.target - e.current);
                                        ctx.getSource().sendFeedback(Component.literal(
                                                "§e- " + e.name + ": §f" + e.current + "/" + e.target + " §7(" + left + " left)"));
                                    }
                                    return 1;
                                }))
                        .then(ClientCommands.literal("add")
                                .then(ClientCommands.argument("name", StringArgument.string())
                                        .then(ClientCommands.argument("current", IntegerArgument.integer(0))
                                                .then(ClientCommands.argument("target", IntegerArgument.integer(1))
                                                        .executes(ctx -> {
                                                            String name = StringArgument.getString(ctx, "name");
                                                            int current = IntegerArgument.getInteger(ctx, "current");
                                                            int target = IntegerArgument.getInteger(ctx, "target");
                                                            boolean added = TrackerConfig.INSTANCE.addOrUpdate(name, current, target);
                                                            int left = Math.max(0, target - current);
                                                            ctx.getSource().sendFeedback(Component.literal(
                                                                    "§a[Enchant Tracker] " + (added ? "Added " : "Updated ") +
                                                                            name + ": " + current + "/" + target + " (" + left + " left)"));
                                                            return 1;
                                                        })))))
                        .then(ClientCommands.literal("remove")
                                .then(ClientCommands.argument("name", StringArgument.string())
                                        .executes(ctx -> {
                                            String name = StringArgument.getString(ctx, "name");
                                            if (TrackerConfig.INSTANCE.remove(name)) {
                                                ctx.getSource().sendFeedback(Component.literal("§b[Enchant Tracker] Removed " + name + "."));
                                            } else {
                                                ctx.getSource().sendFeedback(Component.literal("§c[Enchant Tracker] Not found: " + name));
                                            }
                                            return 1;
                                        })))
                        .then(ClientCommands.literal("reset")
                                .then(ClientCommands.argument("name", StringArgument.string())
                                        .executes(ctx -> {
                                            String name = StringArgument.getString(ctx, "name");
                                            TrackerConfig.EnchantEntry entry = TrackerConfig.INSTANCE.find(name);
                                            if (entry != null) {
                                                entry.current = 0;
                                                TrackerConfig.save();
                                                ctx.getSource().sendFeedback(Component.literal("§b[Enchant Tracker] Reset " + entry.name + " to 0."));
                                            } else {
                                                ctx.getSource().sendFeedback(Component.literal("§c[Enchant Tracker] Not found: " + name));
                                            }
                                            return 1;
                                        })))
                )
        );
    }
}