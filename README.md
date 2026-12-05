# Dimensional Traders

Fabric mod for Minecraft Java 26.3 (Java 25, Fabric Loader 0.20.1 or newer, and Fabric API 0.169.0+26.3).

Nether and End villagers supply building materials and expedition supplies through ordinary villager trading. Each player must personally visit the corresponding dimension before opening that trader, at any profession level. Access uses the vanilla `story/enter_the_nether` and `story/enter_the_end` advancements (or being in that dimension now), so existing visits count. Sharing materials, stalls, or levelled villagers does not bypass this check; entering the End does not require defeating its dragon. Players denied access see a short message explaining which dimension to visit. Craft a trading stall and let an unemployed adult villager claim it. Villagers still need access to their stall to restock. Only the bottom half counts as a workstation.

The Nether stall uses cyan carpet, blackstone, two emeralds, and three netherrack. The End stall uses magenta carpet, obsidian, two chorus fruit, and three End stone. Requiring chorus fruit makes the End profession available after visiting the outer End.

Levels 1 and 2 require dimension resources rather than emerald payments: Nether stems, roots, fungi, and Nether wart, or End stone and chorus fruit. These levels mix resource purchases for emeralds with resource-for-resource exchanges. Levels 3-5 retain their normal currencies. Custom CSV payments can be changed, but the personal visit check still applies.

Common supplies come in building-sized batches. Each offer has four uses at levels 1-4 and twelve at master, except rare trades: Netherite scrap and diamonds have one use, and shulker shells have two. Villager XP per transaction is 1, 3, 4, 4, and 5 across levels 1-5. Two distinct offers are selected per level, from at least five candidates at levels 1-3 and three at levels 4-5. Every promotion requires a restock at the current level, even using all earlier offers: at least four restocks from novice to master. Restocking follows the vanilla work schedule and requires access to the stall. Master-tier offers do not receive reputation, curing, or Hero of the Village discounts; earlier offers keep normal discounts. Demand and negative reputation can still raise prices. The master-tier boundary is saved with each villager, independently of later CSV edits. Older default master villagers are recognised by their final two offers; unusual older custom offer lists may need manual migration. Netherite scrap is a master Nether trade at 4 diamonds for one scrap, with one use per restock. It is one of three master candidates, so not every Nether Trader will offer it. The End Trader offers Ender pearls at expert (5 emeralds each; four uses), diamonds at master (8 emerald blocks each; one use), and shulker shells at master (2 diamonds each; two uses). Rare items are candidates in the random pool, not guaranteed offers on every villager. The defaults do not sell diamond equipment, elytra, ancient debris, skulls, blaze rods/powder, or Netherite upgrade templates.

## Trade tier overview

Rewards are grouped by common supplies, processed blocks, specialist utilities, and rare materials. Item rewards do not repeat across levels within a profession; buying different resources for emeralds remains valid.

| Level | Nether Trader rewards | End Trader rewards |
|---|---|---|
| Novice | Common stone, gravel, fungi, roots, and emeralds | End stone, bricks, obsidian, chorus fruit, and emeralds |
| Apprentice | Soul materials, quartz, Nether bricks, magma blocks, and emeralds | Purpur building blocks and emeralds |
| Journeyman | Red Nether bricks, polished blackstone bricks, quartz bricks, smooth basalt, and shroomlights | Popped chorus fruit, chorus flowers, and End-stone brick stairs/slabs/walls |
| Expert | Magma cream, crying obsidian, and respawn anchors | End rods, Ender pearls, and Ender chests |
| Master | Gilded blackstone, ghast tears, and Netherite scrap | Dragon's breath, End crystals, diamonds, and shulker shells |

## Custom trades

On the first server/world start, the mod copies its ten bundled CSV files into:

```
config/dimensional_traders/trades/
  nether_trader/level_1.csv
  nether_trader/level_2.csv
  nether_trader/level_3.csv
  nether_trader/level_4.csv
  nether_trader/level_5.csv
  end_trader/level_1.csv
  ...
  end_trader/level_5.csv
```

Multiplayer uses only the server CSVs. The server sends the selected offers, quantities, prices, and stock to the client; local client CSVs do not override them. Singleplayer uses the local CSVs through the integrated server.

Edit these files on the server, or in your Minecraft instance for singleplayer. Each file replaces the whole trade pool for that profession and level. Existing files are never overwritten by the mod, including when updating it. Delete an individual file to restore its bundled defaults on the next start.

Each bundled file starts with one short comment explaining its columns. Keep this header (the repeated `amount` column is intentional):

```csv
input,amount,output,amount,xp,stock
minecraft:emerald,1,minecraft:blackstone,16,1,8
minecraft:netherrack,32,minecraft:emerald,1,1,8
```

Input is what the player pays; output is what the villager gives. Use namespaced item IDs, including modded item IDs if the corresponding mod is installed. Amounts must be positive whole numbers within each item's normal stack limit. Blank lines and lines beginning with `#` are ignored; surrounding whitespace and a UTF-8 BOM are supported. Use UTF-8, comma separators, and unquoted fields when exporting from a spreadsheet.

A header-only file disables new offers at that level. If any row is malformed, has an invalid value, references an unknown item or air, or exceeds an item stack limit, the entire file is ignored and its bundled default pool is used. Unreadable files and incorrect/missing headers also fall back to the defaults. The log explains the error; the original file is left untouched so you can fix it. Other valid CSV files continue to apply.

Restart the server or leave and reopen the singleplayer world after editing. `/reload` does not reload CSVs. Existing saved villager offers remain intact, including their prices, stock limits, and villager XP rewards; changes affect newly generated offers and future level unlocks. More than two rows provide random alternatives, rather than making every row appear on every villager.

The optional fifth `xp` column controls villager experience per individual transaction, not player experience orbs. Use a whole number from 0 to 250, or leave it blank for the level default (1, 3, 4, 4, 5). Zero grants no villager XP. Legacy four-column files remain supported and use those defaults. Keep each data row the same width as its header; with an `xp` header, leave a trailing comma for default XP. Higher custom XP or stock values can bypass the default requirement to restock at every level.

Cumulative XP thresholds are 0 / 10 / 70 / 150 / 250 for novice through master; each promotion requires an additional 10 / 60 / 80 / 100 XP. Earlier offers remain usable after levelling. The optional sixth `stock` column sets completed transactions per offer before restocking (1-1024). Blank stock uses 4 at levels 1-4 and 12 at master. A transaction delivers the output quantity once: stock 8 and output amount 16 allows 128 items before restocking. Shift-clicking can consume multiple uses. Four- and five-column files remain compatible; their stock uses the level default. With the six-column header, use two trailing commas to leave XP and stock at their defaults. Raising either XP or stock can bypass the default requirement to restock at every level. The CSV supports one input and one output; second payments, potion effects, enchantments, and other item components are not encoded.

## Development

Install a Java 25 JDK. The checked-in `gradle/gradle-daemon-jvm.properties` makes Gradle select Java 25 for the build even when the launcher uses another Java version. In IntelliJ, set the project SDK and Gradle JVM to Java 25, then reload the Gradle project.

Run:

```
./gradlew runDatagen
./gradlew build
```

`build` runs CSV parser unit tests and server game tests, including selection across 32 seeded villagers per pool and a round trip through the vanilla trade packet codec into the receiving merchant menu with a conflicting client CSV fixture. This packet/menu test does not launch separate multiplayer clients. Generated recipes, advancements, loot tables, translations, tags, blockstates, item models, and item definitions live in `src/main/generated`. Detailed block model geometry remains in `src/main/resources/assets/dimensional_traders/models/block` for editing in Blockbench. Edit the generator for shared rotations and item display transforms, then run `runDatagen`; do not edit the generated copies. Existing stall models, profession artwork, mod icon, and creative tab branding are retained.

## Live multiplayer regression

The optional test uses two JVMs and independent config directories, a dedicated Fabric server on `127.0.0.1:25575`, and a rendered Minecraft client. The server CSVs offer 3 emeralds for 7 stone and 4 emeralds for 2 obsidian. The client's CSVs instead offer 64 diamonds for 1 emerald. The server first verifies that trading is blocked without the player's dimension advancement, then grants it and opens trading through the vanilla entry point. The client checks both trading screens, completes both purchases, and checks inventory; the server independently checks payments and outputs and logs `CSV SYNC PASS` for each profession. The client remains connected briefly, then disconnects and returns to the title screen.

To repeat locally, accept the Minecraft EULA in `build/run/csvSyncServer/eula.txt` (`eula=true`) if you agree to it, then run `./gradlew runCsvSyncServer` in one terminal and `./gradlew runClientGameTest` in another. Stop the test server after the run. The test server task replaces only its isolated test configuration; your normal server and client configurations are unaffected. Client screenshots are saved under `build/run/clientGameTest/screenshots`. These test classes and commands are excluded from the shipped mod jar.

## Recipe discovery and stall drops

Picking up a block item in `#dimensional_traders:nether_stall_materials` or `#dimensional_traders:end_stall_materials` reveals the corresponding stall recipe. These generated item tags cover the vanilla dimensional block palettes (including decorative variants and Nether wood variants); data packs can extend them with other mods' blocks. Merely placing an ordinary Overworld block in another dimension does not make it qualify. Discovery reveals the recipe; its crafting ingredients are still required.

Mining either half with a pickaxe yields exactly one stall. Breaking it with bare hands or other tools yields nothing. Explosions yield nothing, and removing the supporting block removes the stall without a drop. Creative breaking gives no drops. The loot tables require a pickaxe, and the block also rejects loot contexts without a pickaxe or with an explosion radius. The other half is removed automatically and does not produce a second item.

## Trader hat rendering

The client builds a solid brim from each trader texture's rounded silhouette, preserving the original top and underside artwork. This avoids the hollow edges and square outline caused by painting vanilla's rectangular brim box. The two custom professions use this geometry on regular and zombie villagers, reading each entity type's own profession texture. Vanilla professions retain their normal brim. Resource reloads rebuild the brim from the current texture.

Run `./gradlew runClientGameTest -PhatTest` for the client geometry regressions and in-game top/front screenshots for both regular and zombie traders. This mode skips the external multiplayer CSV test. Installing this rendering change requires restarting the client because it adds client mixins.
