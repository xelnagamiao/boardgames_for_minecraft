# boardgames_for_minecraft Documentation

[简体中文](README.md) | [English](README.en.md) | [日本語](README.ja.md)

## Overview

**Boardgames for Minecraft** is a Minecraft tabletop boardgames mod supporting Go, Gomoku, Xiangqi (Chinese Chess), Chess, and Shogi (Japanese Chess). It provides 3D physical boards, two-player matches, spectating, move logs, and interactive demonstration boards.

- [Salasasa Official Download Page](https://salasasa.cn/minecraft-download)
- Salasasa for Minecraft Player QQ Group: `1136412504`

## Features

### 1. Tables & Seating

The Boardgame Table can hold any tabletop board and automatically spawns two wooden chairs when placed. The Shogi board can also be placed directly on the ground, allowing players to sit on zabuton cushions on either side. When both seats are occupied, other players interacting with the board enter spectator view.

![Boardgame Table, Board, and Two-Player Chairs](docs/features/01-table.jpg)

### 2. Go

Supports 9×9, 13×13, and 19×19 boards. Players can use Nigiri to decide who plays Black, and use score estimation and pass during a match. Once the game enters the scoring phase, both players can mark dead stones, confirm the result, or resume play.

![Go Nigiri Opening Interface](docs/features/02-go.jpg)

### 3. Gomoku

Go and Gomoku share the same board block. Switching to Gomoku mode sets the board to 15×15. When both players are seated, switching modes requires mutual agreement.

![15x15 Gomoku Opening](docs/features/03-gomoku.jpg)

### 4. Xiangqi (Chinese Chess)

Features a standard 9×10 board with full legal-move validation and check indicators. When the side to move has no legal moves, it is ruled checkmate if in check, or stalemate otherwise.

### 5. Chess

Supports both 3D sculpted pieces and flat disc pieces. Pawns reaching the opposite back rank can promote to Queen, Rook, Bishop, or Knight, and players can offer a draw during a match.

![3D Chess Pieces](docs/features/04-chess.jpg)

![Flat Disc Chess Pieces](docs/features/05-discs.jpg)

### 6. Shogi (Japanese Chess)

Supports Furigoma (piece toss for first turn), single-kanji and double-kanji piece display toggling, move logs, and full position editing. In edit/redeploy mode, players can adjust piece positions, ownership, promotion status, captured pieces in hand, and side to move for endgame analysis and Tsume-Shogi practice.

![Shogi Furigoma Opening](docs/features/05b-shogi.jpg)

### 7. Demonstration Board

Supports switching game types, freely placing and removing pieces, clearing the board, and resetting to the initial setup. The demonstration board is independent of match tables, making it ideal for opening commentary, endgame study, and post-game review.

![Xiangqi Demonstration Board with Spare Pieces](docs/features/06-demo.jpg)

## Installation

- **Requirements**: Minecraft Java Edition `1.21.1`, Java `21`, Fabric Loader `0.19.5` or higher (multi-version & NeoForge builds are also available on the release/download page).
- **Fabric API**: Starting from `0.0.2.1`, the universal Fabric JAR bundles Fabric API `0.116.18+1.21.1`, so no separate installation is required.
- **Standalone Installation**: Place `boardgames_for_minecraft_<version>.jar` into your instance's `mods/` folder. For multiplayer, install on both client and server.
- **Modpack Installation**: Import `boardgames-and-broadcast-<version>.mrpack` in any Modrinth-compatible launcher; it includes both the Boardgames and Broadcast mods with Fabric API bundled.

### Controls

In Creative mode, all boards, the Boardgame Table, and the Demonstration Board are located in the **Boardgames** creative tab. Right-click a chair or cushion to sit, scroll the mouse wheel to zoom, and press Left Shift to stand up. On the Demonstration Board, left-click to pick up or place pieces, and right-click with an empty hand to switch games.

### Crafting Recipes

"Top", "Middle", and "Bottom" correspond to the three rows of a crafting table from left to right. "Empty" means leaving that slot blank.

| Item | Top Row | Middle Row | Bottom Row |
| --- | --- | --- | --- |
| Boardgame Table | Any Planks × 3 | Stick, Empty, Stick | Stick, Empty, Stick |
| Demonstration Board | Spruce Planks × 3 | Spruce Planks × 3 | Stick, Empty, Stick |
| Go / Gomoku Board | Oak Planks × 3 | Oak Planks × 3 | Black Dye, Nether Quartz, White Dye |
| Shogi Board | Birch Planks × 3 | Birch Planks × 3 | Black Dye, Birch Planks, Red Dye |
| Xiangqi Board | Dark Oak Planks × 3 | Dark Oak Planks × 3 | Black Dye, Dark Oak Planks, Red Dye |
| Chess Board | Birch Planks, Spruce Planks, Birch Planks | Spruce Planks, Birch Planks, Spruce Planks | Black Dye, Any Planks, Yellow or White Dye |

## Project Info

### 1. Integration with Broadcast for Minecraft

When **Broadcast for Minecraft** is installed, both match boards and demonstration boards can be selected as live broadcast sources. Different screens can bind to the live match table and a demonstration board simultaneously to showcase both the active game and commentary variations.

### 2. Related Projects

- [open_mahjong_unity](https://github.com/xelnagamiao/open_mahjong_unity) · Salasasa Open-Source Mahjong Platform
- [Salasasa for Minecraft](https://github.com/xelnagamiao/salasasa_for_minecraft) · Minecraft Mahjong Mod
- [Salasasa Web](https://salasasa.cn) ｜ [Discord](https://discord.gg/RqvxDDgdFH)

## Credits & Licensing

This mod is licensed under the **MIT License** as declared in `fabric.mod.json`. All screenshots are captured in-game from the Salasasa Minecraft project.

*Last updated: December 13, 2026 · dev ver 0.0.2.1*
