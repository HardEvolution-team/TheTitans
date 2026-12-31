# Changelog

## 1.4.1
### Fixed
- Crash with other mods that bundle the same animation API: the network channel `AnimAPI` is now `TitansAnimAPI`. Server and clients must use the same version.
- ArchaicLib 3.25.67.10 or newer is now declared as required, so an older library is reported instead of crashing. Download: https://github.com/HardEvolution-team/ArchaicLib/releases

### Also new since 1.3.1
Dweller titans reworked (needs ArchaicLib 3.25.67.10):
- New bodies and skins from the new dweller designs (Cave Dweller, Assimilator, Frank Mimicker, Pale Hound, HybridVX, The Man From The Fog); every titan also grows horns, spikes, claws, tendrils and a burning core, and bone wings, halos or a door frame in the second phase.
- The Knocker Titan has a jointed model instead of the plain biped.
- All moves, death, roar, rise and sleep animated anew; tendrils and wings sway and trail behind the body.
- New last stand below 35% health: CATACLYSM, three blows with shock waves, falling rocks and a different curse for each titan.
- Heavy blows send a wave through the ground (jump over it) and throw up chunks of earth; landing spots are marked; stomps and swipes chain in the second phase.
- Grabbed victims stay in the Mimicker's hands; fog no longer hides the tallest titans.

## 1.4.0
Dweller titans reworked (needs ArchaicLib 3.25.67.10):
- New bodies and skins from the new dweller designs (Cave Dweller, Assimilator, Frank Mimicker, Pale Hound, HybridVX, The Man From The Fog); every titan also grows horns, spikes, claws, tendrils and a burning core, and bone wings, halos or a door frame in the second phase.
- The Knocker Titan has a jointed model instead of the plain biped.
- All moves, death, roar, rise and sleep animated anew; tendrils and wings sway and trail behind the body.
- New last stand below 35% health: CATACLYSM, three blows with shock waves, falling rocks and a different curse for each titan.
- Heavy blows send a wave through the ground (jump over it) and throw up chunks of earth; landing spots are marked; stomps and swipes chain in the second phase.
- Grabbed victims stay in the Mimicker's hands; fog no longer hides the tallest titans.

## 1.3.1
### Fixed
- Titan Spirit: sending the spirit to the Overworld (changeDimension) went through its death logic, so its death effects/drops could fire on transfer and it could be removed twice. The transfer is now a plain move; death logic runs once.

## 1.3.0
### Added - Dweller Titans (12 titans, each needs its creature's mod)
- Cave Dweller, Steve Dweller, Frank Mimicker, Assimilator, Hydra (The Dweller King) and Pale Hound titans, plus The Man From The Fog, Antlers, HybridVX, Anomaly, The Knocker and The Final Goatman titans. A titan is registered only when the mod of its creature is installed.
- Every move, the phase 2 roar and the death now play a keyframed animation (wind-up, impact, settle) on the server-synced animation clock, so the pose peaks exactly on the server's hit tick. New poses: dormant statue, rising from the statue, staring from afar, freezing when looked at, and a roar on first sight. The Knocker's biped model uses the same animations.
- Hidden phase 2 parts (Frank's second arms, the Hydra's extra heads) grow in during the phase 2 roar; the Steve Dweller's skin shards fall away.
- Natural spawn (config `dweller_titans` / `Natural Spawn`, off by default): below Y=40 in big caves, at a quarter of the Zombie Titan's chance.

### Credits
- Models, textures and sounds of the dwellers come from their mods: Cave Dweller and its forks (MIT), The Man From The Fog, Antlers, HybridVX, Anomaly Rephased, The Knocker and The Final Goatman, read from those mods at runtime.

## 1.2.21
### Added (dweller titans, work in progress, not released)
- Every dweller and horror titan now has its own three moves (two normal, one from phase 2 at half health), 36 in all: Cave Dweller Charge / Cave Scream / Ceiling Drop, Steve Dweller Block Throw / Mimic Mine / Shard Burst, Frank Mimicker Voice Lure / Grab & Slam / Belly Bite, Assimilator Tendril Lash / Assimilate / Spawnlings, Hydra Triple Bite / Head Breath / King's Call, Pale Hound Pounce / Maul / Darkness Howl, Man From The Fog Fog Rush / Long Reach / Blackout, Antlers Gore / Forest Leap / Mad Hunt, HybridVX Breach / Footfall / Void Maw, Anomaly Statue / Darkness / Hunt, Knocker Knock / Window Watch / Intruder, Final Goatman Flank / Lure / False Death. Moves are picked by distance; phase 2 moves only after the phase 2 roar.
- Each move has a wind-up, impact and settle pose on the titan model, sounds, and a cooldown (shorter in phase 2).
- Death: an 80-tick fall to the knees and onto the face, then the titanic loot of the Zombie Titan plus one material per dweller: Titanic Dweller Horn, Titanic Steve Shard, Mimic Voicebox, Assimilated Core, Dweller King Crown, Pale Fang.
- Creatures a titan calls in (Spawnlings, King's Call) drop no loot and no experience.
- Config section `dweller_titans`: enable each titan, `HP Multiplier`, `Natural Spawn` (off by default).

### Changed
- A dweller titan stalking a player farther than 24 blocks from its edge only creeps and freezes; it attacks once the player comes closer, hurts it, or it reaches phase 2. Before, the tallest titans swiped from 50+ blocks away while stalking.
- The stomp now reaches 8 blocks past the titan's edge. It used to reach 8 blocks from its centre, which was inside the body of every dweller titan.

## 1.2.20
### Fixed
- The real cause of the <1 FPS freeze when a titan (including dweller titans) is spawned: titans returned their giant scale multiplier (16-128x) as the render size modifier, which vanilla multiplies into the shadow radius, so a 4-block shadow became a 64+ block one walked every frame. The shadow multiplier is now capped at 2.

## 1.2.19
### Fixed
- Spawning or looking at a big titan could drop the client below 1 FPS: every titan hitbox part cast a shadow of radius 1 + width/2 (over 15 blocks on the largest titans), and The One Probe drew it a second time in its HUD preview. Part shadows are now capped at 4 blocks.

## 1.2.18
### Fixed
- 78 swords, axes, pickaxes, shovels and hoes (Adamantium, Adminium, Harcadium, Void, Titanus, metal tools and others) were held like flat items instead of like tools: their models now use the handheld pose.

## 1.2.17
### Fixed
- Spawning a dweller or horror titan (most visibly the Anomaly titan) froze the client: its shadow radius was half its width (up to 14 blocks), and vanilla shadow rendering walks every block in that cube each frame. Dweller titan shadows are now capped at 4 blocks, like the vanilla titans.

## 1.2.16
### Changed (dweller titans, work in progress, not released)
- Dweller and horror titans now have the same size ratio as the vanilla titans: a titan is 48 times the creature as it stands (the Zombie Titan is 48 times a zombie, 96 blocks). Before, every dweller titan was forced to 92-124 blocks, so the Man From The Fog titan was smaller than the Zombie Titan although the Man is taller than a zombie. New heights: Cave Dweller 93, Steve Dweller 117, Man From The Fog 119, Anomaly 131, Final Goatman 155, HybridVX 161, Pale Hound 175, Hydra 176, Assimilator 208, Antlers 228, Frank Mimicker 256, Knocker 96.
- New titan models for the six dwellers (tools/titan_geo.py). The added parts are no longer flat-coloured boxes painted on an extra texture strip: each new part is a copy of a part the creature already has, with its own texture. The models are scarier through proportions: longer limbs, claws and necks, wider jaws, an inner row of teeth (Cave Dweller), arms down to the knees and a longer maw (Steve Dweller), a second pair of arms (Frank Mimicker, phase 2), two more heads (Hydra, phase 2). The limbs are no longer inflated, which had broken their textures.
- Titan models stand on the ground in their idle pose, and the animation files include tracks for the copied bones.

## 1.2.15
### Changed
- Blocks destroyed by titan-made explosions (titan fireballs, Ghast Guard fireballs, smash blasts) no longer drop items by default, the same as blocks a titan stomps through. Titan fights produced about 150 block drops per second. New config option `general/Titan Explosion Block Drop Chance` (0 to 1, default 0); set it to 1 for the old behaviour. Chest and other container contents still drop.

### Performance
- Titan fights no longer flood the world with dropped items. Block drops from explosions (titan fireballs, smashes, TNT), from landed titan-thrown blocks and from titan smashes are collected during each server tick and dropped as merged full stacks: one per item kind per 16-block area. A stack is first added to items of the same kind already lying in that area. In the test world, a titan fight spawned about 25,000 single items in 2 minutes, and ticking them took 30-35% of every server tick. Nothing is lost: the same items drop, in far fewer entities.
- Dev option `-Dthetitans.itemtrace=true` logs where item entities are spawned from.

## 1.2.10
### Performance
- Ghast Guards and Ghast Minions no longer check their whole flight path to a waypoint that can be hundreds of blocks away (near the player or their master). Only the next 32 blocks are checked. In a world with a Ghast Titan and its 24 guards this check took about 21% of every server tick.

## 1.2.9
### Fixed
- Crash when a titan threw up a block from a mod that rejects some metadata values (e.g. MCreator facing blocks): the block's default state is used instead.

## 1.2.8
### Fixed
- Server got slower the longer it ran in worlds with villagers (TPS 20 → 10-16 within minutes): every villager collected another "flee from Zombie Titan" task (a 96-block entity scan) every 1.6 seconds. It is now added once, and the scan runs once a second.

## 1.2.7
### Fixed
- Crash (ArrayIndexOutOfBoundsException in WorldGenVein) when an ore vein reached below Y 0 or above Y 255, e.g. when entering the Void Island dimension.

## 1.2.6
### Performance
- Titan ore veins in chunks that are still being generated are written directly into the chunk instead of through the world (no lighting or neighbour updates). Combined with 1.2.5 this roughly halves the cost of titan ore generation.

## 1.2.5
### Performance
- Titan ore veins read blocks from a cached chunk instead of the world for every block, and no longer load neighbouring chunks during generation. Generating new terrain is noticeably cheaper.

## 1.2.4
### Fixed
- Naturally spawned titans no longer carve a pit at world 0,0 (near spawn): the spawn-clearing ran on the titan's box before it was moved to its spawn point, so every worldgen titan dug out a shaft/room at the origin.

## 1.2.3
### Changed
- The original mod file is now downloaded automatically on first start (needs ArchaicLib 1.42.0+): sources and mirrors are listed in `config/archaiclib/originals/` and can be edited there. If the download fails, a banner on the main menu links to the manual download.

## 1.2.2
### Changed
- Performance: uses ArchaicLib 1.40.0 FastRandom instead of java.util.Random, plus the 1.40.0 cached block-state / allocation-free legacy world calls. Requires ArchaicLib 1.40.0+.

## 1.2.1
### Performance
- Less worldgen lag: titan ore-vein generation no longer recomputes per-block data inside its inner loop.

## 1.2.0
### Fixed
- Dying titans revived themselves: after 800 death ticks the max health shrinks with the titan and the max-health sync healed it to full every tick ("has been defeated" again and again; the Mutant Zombie Titan never died). Health now keeps its fraction and dead titans are never healed.
- Titan loot (item bombs) rendered 4-8x smaller than in 1.7.10.
- Server stalls of seconds when a titan teleported or flew into unexplored terrain: titan chunk loading no longer generates new chunks and only (un)forces the chunks that changed.
- Creeper Titan death blast wrecked up to 1536x1536x256 blocks in one tick (minutes-long freeze); now a budgeted shock wave.
- Less cascading worldgen lag from titan structures.
- Giant bones and other big entities: resting ones skip collision scans.

Mutant Titans. Requires ArchaicLib 1.22.0+. Optional: Mutant Creatures Legacy (modid `mutantbeasts`).

### Added
- Mutant Skeleton Titan falls apart on death into 18 giant bones (like the mutant): they fly out, crush what they hit and lie around for 30 minutes; right click a bone to take it as a Titanic Mutant Skeleton pelvis / rib / skull / limb / shoulder pad. Crafting as with the mutant's bones: rib cage, arms, then **Titanic Mutant Skeleton armour** (skull = helmet, chestplate, leggings, boots; between Withrenium and Titanus, night vision, strength + resistance, speed legs, jump boots without fall damage, full set: regeneration, fire resistance, absorption). One titan = one full set.
- Mutant Creeper Titan detonates on death in a 10000 x 10000 block crater down to bedrock (liquids included), carved as a shock wave by ArchaicLib's ChunkBlast without dropping TPS (10000x10000 in ~3 s on a test world).
- Every mutant titan has its own death and wake-up choreography (instead of just tipping over and standing up):
  - Zombie: sleeps face down; claws scrape the ground, plants its fists, heaves itself up, drags a knee under, stands and pounds its chest roaring. Dies staggering back with a howl, drops to its knees, keels over on its face and twitches.
  - Skeleton: sleeps as a scattered heap of bones that rattles, pulls its legs together, stacks its spine vertebra by vertebra, arms and skull snap back into place, cracks its neck and raises its crossbow. Dies with its ribs bursting open and skull thrown back before it falls apart into bones.
  - Creeper: sleeps curled up; vents flicker, sniffs around, rises front legs first, shakes itself off like a wet dog and hisses. Dies in convulsions, slumps onto its side twitching, then staggers up and bloats before the blast.
  - Ender Colossus: dies screaming with all four arms flung wide, sinks to its knees clutching its skull, topples on its back, fingers twitching.
- Mutant Skeleton Titan: new **giga volley** - braces, levels the crossbow and fires 7 fans of 3 giant arrows in a row (every 8 ticks), every shot kicks it back. The leaping multi-shot now fires 3 bolts at once like the mutant's crossbow.
- Mutant Ender Colossus: the block barrage throws **giant spinning blocks** of terrain (size scales with the colossus, the 4th one double size) on a ballistic arc that explode and send out a shock wave on impact.
- Mutant Zombie Titan: the roar now **calls up a titan horde** - 2 Mutant Zombie Titans and 3 Zombie Titans claw their way out of the ground around it and join the fight. Called-up titans drop no loot or xp, spawn no minions and can't call a horde themselves; a new horde comes only once the last one is dead (2 min cooldown). Zombie titans no longer hit mutant zombie titans.
- With Mutant Creatures Legacy installed, four Mutant Titans: **Mutant Zombie Titan, Mutant Skeleton Titan, Mutant Creeper Titan, Mutant Ender Colossus** (spawn eggs in the Spawn Eggs tab, `/summon thetitans:MutantZombieTitan` etc.).
- Health, strength and body size follow the real mutant-to-vanilla ratios read from the installed mod's config (by default: x7.5 health for zombie/skeleton/creeper, x5 for the enderman; Mutant Zombie Titan 72x157 blocks vs 24x96).
- Each one keeps the full move set of its titan and acts it out on the mutant body, plus the mutant's own moves:
  - Zombie: seismic hammer-fists (a wave of ground ruptures), grab &amp; hurl, summoning roar (hunger, slowness, zombie horde), three lives (falls and gets back up with 1/3.75 health unless burning).
  - Skeleton: rib-cage constriction (opens its ribs, swallows and crushes the victim), leaping multi-shot, charged piercing bolt from the rib crossbow.
  - Creeper: pounce that detonates on landing, lightning charge-up (becomes charged below half health), creeper-minion brood.
  - Ender Colossus: four-armed block barrage, tele-smash (lifts the victim into the sky and slams it down), scream (nausea, blindness, weakness), clone swarm + blink.
- Models are the Mutant Creatures rigs with extra titan bones (jaw, claws, spikes, horns, tusks, tail, a fourth rib segment...). Textures for the new bones are painted at runtime from the installed mod's textures; titan variants (jungle/blood/radioactive/void, wither skeleton, hell/ghost/ender creeper, holy/icy colossus) are recoloured. Sounds come from the installed mod. Nothing from Mutant Creatures is copied into this jar.
- `/titanbench mutant`: server test that spawns the mutant titans with a target and forces every mutant move.
- Boss bars of titan subclasses fall back to their parent titan's bar.

## 1.1.0
Performance update. Requires ArchaicLib 1.5.1+.

### Fixed
- Server freeze: an explosion next to a titan could stall the server for up to a minute (watchdog crash). Explosion exposure for huge bodies is now sampled on a small grid.
- Executor Dragon / Witherzilla no longer load or generate chunks up to 100 blocks away while picking lightning spots.

### Performance
- Dormant titans standing on the ground run their full tick only once per 10 ticks (config: "Dormant Titans Fast Tick", on by default). Sleeping titans are now 4-30x cheaper.
- Titan body parts share one entity search per tick instead of 2-3 per part.
- Ghast minions and Ghast guards no longer scan a 200-block cube every tick looking for their titan; their path check is much cheaper.
- Blocks smashed by titans drop their loot as merged stacks: same items, far fewer item entities on the ground.
- Blaze Titan particles are no longer processed on the server.

### Added
- `/titanbench <dormant|awake|none|profile> [ticks] [copies]` (op): built-in performance test that spawns every titan type and reports server tick time per entity type.
