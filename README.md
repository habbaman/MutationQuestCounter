# Mutation Quest Counter

A client-side Fabric mod for **Minecraft 26.4.1**, built specifically for the **Minebounds** server to track mutation enchantment quest progress on a customizable HUD.

> **Note:** This mod is designed for Minebounds' enchantment menus and is not intended for other servers.

## Features
- **Minebounds Auto-Sync:** Automatically scans Minebounds enchantment menus and syncs your exact quest progress (`current/target`) to the HUD.
- **Live Block Tracking:** Increments tracked quests as you mine, with ghost-block verification and completion alerts.
- **Customizable HUD:** Press **`H`** (or run `/etrack move`) to drag the HUD anywhere and resize it using the bottom-right corner handle.
- **Dynamic Scaling:** Automatically scales and stays anchored when switching between fullscreen and windowed mode.

## Commands
- `/etrack move` — Open the HUD position & resize screen
- `/etrack toggle` — Show or hide the HUD
- `/etrack list` — List all tracked quests
- `/etrack add <name> <current> <target>` — Manually add or update a quest
- `/etrack remove <name>` — Remove a tracked quest
- `/etrack reset <name>` — Reset a quest's counter to 0
- `/etrack clear` — Clear all tracked quests

## Installation
1. Install **Fabric Loader** and **Fabric API** for Minecraft **26.4.1**.
2. Download `mutation-quest-counter-1.0.0.jar` from [Releases](https://github.com/habbaman/MutationQuestCounter/releases/latest).
3. Drop the `.jar` into your `.minecraft/mods` folder and join Minebounds.
