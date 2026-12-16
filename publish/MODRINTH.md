---
made_by: "Conner Ward via Opus 5.5 2026"
---

Hurt the wrong villager and the whole road remembers.

<!-- gallery -->

**Bounty Law** puts a price on your head. Hit or kill a villager or an iron golem where someone can see you, break open a village chest, or rob a trader on a Caravan Roads road, and your crimes add up to a bounty. Cross a line and villagers stop trading with you, golems come for you, and your name goes up on the Bounty Board for any hunter to take.

## How it works
- **Crimes add points.** Assault, murder, killing a golem, theft from a village container, and piracy on a trade road each add points. Witnesses count: a villager or golem has to see you, except on the road.
- **Points become a bounty and a wanted level.** Noticed, wanted, outlaw. The bounty is paid in the world's currency.
- **Wanted means trouble.** Villagers refuse to trade. Iron golems hunt you on sight.
- **The Bounty Board.** Craft one, or find one beside the bell of a village. It pins the four biggest bounties on its front face, each a mini poster with the face, name and live reward, and it updates as bounties change. Right-click to read the list, sneak and right-click to take a **Wanted Poster**. The target is told your name.
- **Posters on the wall.** Use a Wanted Poster on the side of a block to hang it like a painting. It shows WANTED, the target's face (from their skin), their name and the live bounty. When the bounty clears, the poster stays up with a red CLAIMED stamp (a hunter collected) or PARDONED stamp (the fine was paid or it lapsed). Break it to get the poster back.
- **The poster is the contract.** Kill the target while you carry their poster and you are paid out of their purse. Hit them down to a quarter health and use the poster on them to arrest them instead.
- **Ways out.** Lay low (points fade each game day), pay the fine with `/bounty pay`, or take the hit.

## For modpack makers
- **Who collects is a setting.** `claimMode`: `contract` (poster holders only, the default), `any_kill` (anyone who kills a wanted player), or `enforcers_only`.
- **A faction can enforce it.** Add entity types to the `tradewind_bounty_law:enforcers` tag (a navy, a town guard) and they hunt wanted players. Mods can also read and write the ledger through `BountyLawApi` and listen for `WantedLevelChangedEvent`.
- **Piracy** needs Caravan Roads and uses the `tradewind_bounty_law:caravan_folk` tag.
- `villageBoards` (default on) places a Bounty Board beside each village's bell when the village first loads. No other mod needed.
- Every crime's points, the level thresholds, decay and the trade and enforcer levels are in `tradewind_bounty_law-common.toml`.

## Compatibility
- **Tradewind Currency** (part of Tradewind Lib): optional. All money goes through it; without it a fallback item is used (emerald by default, set in the config).
- **Caravan Roads**: optional. Turns on piracy along its roads.
- **Cuffed Ported**: optional. An arrest shackles the target. Without it the target is slowed for 30 seconds.

## Requirements
- Minecraft 1.21.1, NeoForge
- Install on both client and server.

## Good to know
- Nothing about vanilla villages, golems or trading changes for players with a clean name.
- Operators can use `/bounty add`, `/bounty clear` and `/bounty selftest`.

---

**Tradewind** · mods for life on the road and at sea: travel, trade, towns and the people in them.
Every Tradewind mod works on its own; together they make the world feel lived in.
