# Bedrock HUDs

A Geyser extension that shows Bedrock players their coordinates like Java, their real FPS, and the armour they are wearing with durability and the enchantment glint. It is one extension made from the Fabric mods Bedrock Cords HUD, Bedrock FPS HUD and Bedrock Armor HUD, and is meant to run on every platform Geyser has.

**Not tested in a game yet.**

These pictures were taken with the Fabric mods. The extension uses the same resource packs.

![The FPS line, with average and lows](screenshots/fps-hud.png)

![The coordinates line](screenshots/cords-hud.png)

![Four pieces of armour beside the hotbar, with enchanted boots](screenshots/armor-hud.png)

The armour moves over when something is in the offhand:

![The armour beside a shield in the offhand slot](screenshots/armor-hud-shield.png)

## Install

1. Needs Geyser 2.13.0 or newer with its integrated pack turned on, which it is unless you changed it.
2. Put the jar into the `extensions` folder inside Geyser's own folder, for example `config/Geyser-Fabric/extensions`.
3. Restart the server. The three resource packs are inside the extension and don't need to be installed.

Don't use it together with the Fabric mods Bedrock Minimap, AppleSkin for Geyser, Bedrock Cords HUD, Bedrock FPS HUD or Bedrock Armor HUD. If it finds one of them it stays off and says so in the log.

To keep the settings of the Fabric mods, copy `bedrock-cordshud.txt`, `bedrock-fpshud.txt`, `bedrock-armorhud-off.txt` and `bedrock-turnall.txt` from the world folder into `extensions/bedrockhuds`.

## Commands

- `/huds cords` turns the coordinates on or off, `/huds cords cus` opens their settings
- `/huds fps` turns the FPS line on or off, `/huds fps cus` picks what is in it
- `/huds armor` turns the armour on or off
- `/huds all` turns everything off, or back on

The commands of the Fabric mods work too: `/cordshud`, `/fpshud`, `/armorhud` and `/turnall`. If the server has a command with one of those names itself, that one stays the server's.

The FPS line only works with "Enable Client Diagnostics" turned on in the game's Creator settings.

## Build

Needs Java 25. Put a Geyser-Fabric jar into `libs`, then run `./gradlew build`. The extension ends up in `build/libs` and is the same for every platform.

It uses some of Geyser's inner classes besides its public API, so a Geyser update can break it. If that happens it turns itself off and says so in the log.

## License

[GPL 3.0](LICENSE). See [NOTICE](NOTICE) for what it doesn't cover.
