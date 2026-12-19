# Hyperion (Fabric 26.1.2)

A Fabric mod for Minecraft **26.1.2** that adds the Hyperion sword from Hypixel SkyBlock, with its **Wither Impact** ability.

## Wither Impact (right click)

- **Teleport:** you teleport up to 10 blocks in the direction you're looking. You never clip into blocks, and looking down at a block lands you in the middle of its top face.
- **Staying grounded:** unless you're looking above the horizon, you stay on the ground and don't float in the air. Each teleport resets your falling speed.
- **Implosion:** hits every mob within 8 blocks of where you land, if it's no more than 4 blocks above or below you.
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
- **No arm swing:** right-clicking doesn't swing your arm or make the sword dip.

## Recipe

```
Eye of Ender      Dragon Egg     Eye of Ender
Ender Pearl       Nether Star    Ender Pearl
Netherite Ingot   Breeze Rod     Netherite Ingot
```

The recipe unlocks, with the vanilla toast, as soon as you pick up any of its ingredients.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 26.1.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.1.2 and this mod's jar into your `mods` folder. The mod needs Java 25.

## Build

```
./gradlew build
```

The jar ends up in `build/libs/`.

## Credits

The item texture is from Hypixel SkyBlock's resource pack. This project is a fan-made recreation and isn't affiliated with or endorsed by Hypixel.
