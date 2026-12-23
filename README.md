# Mutation Quest Counter

A client-side Fabric mod for *Minecraft 26.4.1* that tracks enchantment / mutation quest progress on a customizable HUD.

## Features
*Auto-sync* Automatically scans enchantment menus and syncs exact progress
*Live Block Tracking* Increments tracked quests as you mine, with ghost-block verifcation and completion alerts.
*Customizable HUD* Press *H* or run */etrack move* to drag the HUD anywhere and resize it using bottom right corner handle.

*Commands*
"/etrack move" Open the HUD position and resize screen
"/etrack toggle" Show or hide the HUD
"/etrack list" List all tracked quests
"/etrack add <name> <current> <target>" Manually add or update a quest
"/etrack remove <name>" Remove a tracked quest
"/etrack reset <name>" Reset a quest's counter to 0
"/etrack clear" clear all tracked quests

##Installation
1. Install *Fabric Loader* and *Fabric API* for *Minecraft 26.4.1*
2. Download 'mutation-quest-counter-1.0.0.jar' from [Release](https://github.com/habbaman/MutationQuestCounter/releases).
3. Drop the '.jar' into your '.minecraft/mods' folder.