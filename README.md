# Hyperion (Fabric 26.1.2)

A Fabric mod for Minecraft **26.1.2** that adds the Hyperion sword from Hypixel SkyBlock, with its **Wither Impact** ability.

## Wither Impact (right click)

- **Teleport:** you teleport up to 10 blocks in the direction you're looking, and looking down at a block lands you in the middle of its top face.
- **No clipping:** you only go as far as your whole body could follow, so you can't slip through gaps in stairs, slabs, fences, walls or panes, or come up through a ceiling. Blocks taller than half a block count as solid; carpets, bottom slabs and snow layers can still be crossed and landed on, and doors, trapdoors and ladders keep their real shape so open doorways still work.
- **Staying grounded:** if you use it while standing on the ground and aren't looking above the horizon, you stay on the ground, as long as there is floor less than 2 blocks below where you land. It never pulls you down off a ledge, or through water or lava. In the air you just go 10 blocks the way you're looking. Each teleport cancels your momentum, so walking, sprinting or falling doesn't change how far you go.
- **Ender pearls:** while you hold the sword, your own thrown pearl can't hit you, so teleporting into its path doesn't pull you to it.
- **No false build-limit message:** using it quickly while looking at blocks no longer shows "Build limit is 319 blocks".
- **Implosion:** hits every mob within 8 blocks of where you land, and up to 8 blocks above or below you.
  - **Damage:** 7 base, with no knockback.
  - **Aggro:** hostile and neutral mobs that get hit target you.
- **Wither Shield:** gives you 8 absorption hearts and Regeneration I for 5 seconds. A purple ring appears in front of you and the zombie-villager cure sound plays. It can only be re-applied once the previous shield runs out.
- **Fall damage:** you take none after using the ability until you land on a block.
- **Cooldown:** 0.1 seconds, silent.
- **Sounds:** the ender pearl teleport sound and an explosion boom.

## The sword

- **Damage:** 9 melee damage.
- **Wither mobs:** deals +25% damage to Withers and Wither Skeletons.
- **Unbreakable:** it never breaks and has no durability bar.
- **Enchantments:** it only accepts vanilla sword enchantments. They also boost Wither Impact:
  - **Sharpness:** +6% Wither Impact damage per level.
  - **Smite and Bane of Arthropods:** +20% per level against their mob types.
- **Steady in your hand:** right-clicking doesn't swing your arm or make the sword dip, and when you switch to it, it comes up once, timed to its attack speed.

## Recipe

```
Eye of Ender      Dragon Head    Eye of Ender
Ender Pearl       Nether Star    Ender Pearl
Netherite Ingot   Breeze Rod     Netherite Ingot
```

The recipe unlocks, with the vanilla toast, as soon as you pick up any of its ingredients.

Getting the sword for the first time completes a purple challenge advancement, "But I haven't even beaten Floor 7 yet!"

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 26.1.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.1.2 and this mod's jar into your `mods` folder. The mod needs Java 25.

## Build

```
./gradlew build
```

The jar ends up in `build/libs/`.

## Testing

Two test-only switches (JVM system properties) for a test server:

- `-Dhyperion.mixinAudit=true` applies every mixin at server start, so one that no longer matches the game fails straight away.
- `-Dhyperion.selfTest=true` builds test rooms in the world (walls and ceilings of stairs, slabs, fences, panes, walls and more) and fires Wither Impact from a fake player at hundreds of thousands of angles and positions, checking you never end up through a wall or ceiling and that normal teleports still land where they should. The result is logged as `Hyperion self-test: N passed, M failed`. Add `-Dhyperion.oldRay=true` to run it against the old behaviour for comparison.

## Credits

The item texture is from Hypixel SkyBlock's resource pack. This project is a fan-made recreation and isn't affiliated with or endorsed by Hypixel.
