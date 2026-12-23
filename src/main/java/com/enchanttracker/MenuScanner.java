package com.enchanttracker;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MenuScanner {
    private static final Pattern STANDALONE_PROGRESS = Pattern.compile("^(\\d[\\d,]*)/(\\d[\\d,]*)$");
    private static final Pattern LEVEL_PATTERN = Pattern.compile("(?i)LEVEL\\s+\\d+\\s*/\\s*\\d+");
    private static final Pattern PROGRESS_PATTERN = Pattern.compile("(\\d[\\d,]*)\\s*/\\s*(\\d[\\d,]*)");

    public static List<String> lastSeenLines = new ArrayList<>();
    private static String lastSyncedSignature = "";

    public static void scan(Screen screen) {
        if (screen == null
                || screen instanceof HudPositionScreen
                || screen instanceof ChatScreen
                || screen instanceof PauseScreen) {
            return;
        }

        List<String> lines = collectText(screen);
        if (lines.isEmpty()) return;

        List<String> debugLines = new ArrayList<>();
        debugLines.add("SCREEN: " + screen.getClass().getSimpleName());
        debugLines.addAll(lines);
        lastSeenLines = debugLines;

        parseAndSync(screen, lines);
    }

    private static List<String> collectText(Screen screen) {
        List<String> lines = new ArrayList<>();
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());

        addSplitLines(lines, screen.getTitle().getString());
        collectFromContainer(screen, lines, visited);

        if (screen instanceof AbstractContainerScreen<?> container) {
            for (Slot slot : container.getMenu().slots) {
                ItemStack stack = slot.getItem();
                if (stack.isEmpty()) continue;

                addSplitLines(lines, stack.getHoverName().getString());

                ItemLore lore = stack.get(DataComponents.LORE);
                if (lore != null) {
                    for (Component line : lore.lines()) {
                        addSplitLines(lines, line.getString());
                    }
                }
            }
        }
        return lines;
    }

    private static void collectFromContainer(ContainerEventHandler container, List<String> lines, Set<Object> visited) {
        if (!visited.add(container)) return;

        for (GuiEventListener child : container.children()) {
            if (child instanceof AbstractWidget widget) {
                addSplitLines(lines, widget.getMessage().getString());
            }
            if (child instanceof ContainerEventHandler nested) {
                collectFromContainer(nested, lines, visited);
            }
        }
    }

    private static void addSplitLines(List<String> lines, String raw) {
        if (raw == null || raw.isEmpty()) return;
        for (String part : raw.split("\\r?\\n")) {
            String cleaned = clean(part);
            if (!cleaned.isEmpty()) {
                lines.add(cleaned);
            }
        }
    }

    private static void parseAndSync(Screen screen, List<String> lines) {
        // 1. Custom DialogListDialogScreen format (e.g. "WEIGHT 130/130" + standalone "135/200")
        boolean isEnchantDialog = screen.getClass().getSimpleName().contains("Dialog");
        if (isEnchantDialog) {
            boolean hasWeightHeader = false;
            for (String line : lines) {
                if (line.toUpperCase().contains("WEIGHT")) {
                    hasWeightHeader = true;
                    break;
                }
            }

            if (hasWeightHeader) {
                // Scan from bottom up so we grab the mutation quest line (e.g. "135/200")
                for (int i = lines.size() - 1; i >= 0; i--) {
                    Matcher m = STANDALONE_PROGRESS.matcher(lines.get(i));
                    if (m.matches()) {
                        try {
                            int current = Integer.parseInt(m.group(1).replace(",", ""));
                            int target = Integer.parseInt(m.group(2).replace(",", ""));
                            if (target > 0) {
                                syncActiveEntry(current, target);
                                return;
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
        }

        // 2. Fallback for plain-text menus
        boolean isMutationMenu = false;
        String enchantName = null;
        int current = -1;
        int target = -1;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String upper = line.toUpperCase();

            if (upper.contains("REQUIRED MUTATION QUEST") || upper.contains("BLOCKS MINED")) {
                isMutationMenu = true;
            }

            if (enchantName == null && LEVEL_PATTERN.matcher(line).find() && i > 0) {
                String candidate = lines.get(i - 1).trim();
                if (candidate.length() >= 2 && candidate.length() <= 24 && !candidate.contains("/")) {
                    enchantName = candidate;
                }
            }

            if (upper.contains("BLOCKS MINED")) {
                int[] nums = extractProgress(line);
                if (nums == null && i + 1 < lines.size()) {
                    nums = extractProgress(lines.get(i + 1));
                }
                if (nums != null) {
                    current = nums[0];
                    target = nums[1];
                }
            }
        }

        if (!isMutationMenu || enchantName == null || current < 0 || target <= 0) return;

        String sig = enchantName + ":" + current + "/" + target;
        if (!sig.equals(lastSyncedSignature)) {
            lastSyncedSignature = sig;
            TrackerConfig.INSTANCE.addOrUpdate(enchantName, current, target);
        }
    }

    private static void syncActiveEntry(int current, int target) {
        String sig = "DIALOG:" + current + "/" + target;
        if (sig.equals(lastSyncedSignature)) return;
        lastSyncedSignature = sig;

        TrackerConfig cfg = TrackerConfig.INSTANCE;
        if (cfg.entries.isEmpty()) {
            cfg.addOrUpdate("Mutation Quest", current, target);
        } else {
            TrackerConfig.EnchantEntry active = cfg.entries.get(0);
            if (active.current != current || active.target != target) {
                active.current = current;
                active.target = target;
                TrackerConfig.save();
            }
        }
    }

    private static int[] extractProgress(String text) {
        Matcher m = PROGRESS_PATTERN.matcher(text);
        if (m.find()) {
            try {
                int cur = Integer.parseInt(m.group(1).replace(",", ""));
                int tgt = Integer.parseInt(m.group(2).replace(",", ""));
                return new int[]{cur, tgt};
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    private static String clean(String raw) {
        if (raw == null) return "";
        String stripped = raw.replaceAll("§[0-9a-fk-orA-FK-OR]", "")
                .replaceAll("[^\\x20-\\x7E]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return stripped.matches(".*[A-Za-z0-9].*") ? stripped : "";
    }
}