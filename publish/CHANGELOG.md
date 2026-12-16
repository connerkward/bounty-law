---
made_by: "Conner Ward via Opus 5.5 2026"
---

# Changelog

## 0.3.1
- Wanted posters are never hung on or against blocks a player placed or broke inside a village. The mod now records them (capped, cleared when a block is broken back), so a wall you build in a village stays poster-free. Blocks placed before this mod was installed cannot be known.
- Poster text and look unchanged; new gallery screenshots.

## 0.3.0
Posters plastered across every town.
- When a player becomes wanted, their Wanted Poster is hung automatically on house walls in every village, new and old, loaded now or later while they stay wanted. Up to 6 per village (`postersPerVillage`), spread across the wanted players by bounty size.
- Posters go at eye height on plain village walls: never on doors, windows, trapdoors, trees, dirt or stone ground, and only on blocks inside the village's own structure pieces.
- A claimed or pardoned poster stays up for a game day (`claimedPosterDays`), then is taken down or replaced by another wanted player's poster. Never more than the cap per village.
- `plasterTowns` (default on) turns it off. Villages found in older worlds are plastered too.
- Rewritten listing description.

## 0.2.0
Posters you can see in the world.
- Wanted Posters hang on walls (use the item on a block side). Face from the target's skin, name, live bounty; a red CLAIMED or PARDONED stamp when it clears. Breaking one gives the poster back.
- The Bounty Board shows the top four wanted players on its front face as mini posters, updated live. It now faces the player when placed.
- Bounty Boards appear beside the bell of villages (config `villageBoards`, default on), on first load of a village.
- The live amount reaches clients only when the ledger changes, plus a 5 s sweep for decay. No per-tick polling.
- Ops get test helpers: `/bounty fake`, `poster`, `hang`, `claim`.

## 0.1.0
First public release.
- Crimes (assault, murder, golem kill, village theft, piracy on Caravan Roads) build points, a bounty and a wanted level.
- Bounty Board block and Wanted Poster item. The poster is the claim contract.
- Villagers refuse to trade at wanted level 2; iron golems and any `enforcers` tag member hunt wanted players.
- Claim modes `contract`, `any_kill`, `enforcers_only`. Paid from the victim's purse; nothing is minted unless configured.
- Arrest with a poster at low health; shackles through Cuffed Ported when installed.
- `/bounty`, `/bounty list`, `/bounty pay`. Tradewind Currency optional.
