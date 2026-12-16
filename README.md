---
made_by: "Conner Ward via Opus 5.5 2026"
---

# Bounty Law (NeoForge 1.21.1)

Mod id `tradewind_bounty_law`. Crimes against villagers and trade-route traders build a bounty on the player.
Pure ledger and claim rules are in `core/` and unit-tested without Minecraft.

- Blocks: **Bounty Board** (planks + paper; also placed beside village bells), hung **Wanted Poster**. Item: **Wanted Poster**.
- `/bounty`, `/bounty list`, `/bounty pay`; operators: `/bounty add|clear|arrest|selftest`.
- Config: `config/tradewind_bounty_law-common.toml` (`claimMode`, crime points, levels, decay, fallback money).
- Tags: `tradewind_bounty_law:enforcers`, `tradewind_bounty_law:caravan_folk` (entity types).
- API: `BountyLawApi`, `WantedLevelChangedEvent`.
- Optional: Tradewind Currency (money), Caravan Roads (piracy), Cuffed Ported (shackles).

Build: `./gw build` (JDK 21). `libs/` needs `tradewind-lib-neoforge-1.21.1-0.3.0.jar` (compile only).
MIT license.
