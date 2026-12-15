# FluidLogged
**Forked from MrFuzziHead**

[![Build status](https://github.com/Dragonhatch1/FluidLogged/actions/workflows/build-and-test.yml/badge.svg)](https://github.com/Dragonhatch1/FluidLogged/actions/workflows/build-and-test.yml)
[![Latest release](https://img.shields.io/github/v/release/Dragonhatch1/FluidLogged?include_prereleases&sort=semver)](https://github.com/Dragonhatch1/FluidLogged/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.7.10-62a34a)](https://minecraft.wiki/w/Java_Edition_1.7.10)
[![Forge](https://img.shields.io/badge/Forge-10.13.4.1614-1e2b4f)](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html)
[![License](https://img.shields.io/badge/License-LGPL--3.0-yellow)](COPYING.LESSER)

**FluidLogged** is a waterlogging backport for **Minecraft 1.7.10 (Forge)** that extends waterlogging to Forge fluids with block representations. This repository is a continuation of the original [FluidLogged](https://github.com/GTMEGA/FluidLogged) project, maintained with a modernized 1.7.10 build toolchain and ongoing compatibility fixes.

## Features

- Waterlogs compatible blocks with water and Forge fluids that have block versions
- Preserves fluidlogged state in world data and synchronizes it between the client and server
- Supports bucket interactions and fluid simulation for compatible fluid blocks
- Handles the standard 1.7.10 waterloggable block set, including stairs, slabs, fences, panes, ladders, rails, signs, trapdoors, and chests
- Provides APIs for registering additional bucket and world drivers
- Fires a cancellable `FluidLogEvent` before stored-fluid changes
- Has optional ArchaicFix light-engine compatibility

## Changes in this fork

- Fixed water rendering above corners of stained glass.
- Added Fake Waterlogging to certain blocks that have water next to them and are not waterlogged (Glass pane).

## Before
![Before](image1.png)

## After
![After](image2.png)

## Works with Shaders too
![Shaders](image3.png)

## Requirements

| Dependency                                                         | Version      | Notes                                                                                   |
|--------------------------------------------------------------------|--------------|-----------------------------------------------------------------------------------------|
| Minecraft                                                          | 1.7.10       | —                                                                                       |
| Minecraft Forge                                                    | 10.13.4.1614 | [Download](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| [ChunkAPI](https://github.com/FalsePattern/ChunkAPI)               | 0.8.4+       | Required at runtime                                                                     |
| [FalsePatternLib](https://github.com/FalsePattern/FalsePatternLib) | 1.12.2+      | Required at runtime                                                                     |
| [Angelica](https://github.com/GTNewHorizons/Angelica)              | 2.2.45+      | Optional; required for Celeritas rendering. Older versions are unsupported.             |

## Installation

1. Install **Minecraft Forge 10.13.4.1614** for Minecraft 1.7.10.
2. Download the latest **FluidLogged** jar from the [Releases](https://github.com/Dragonhatch1/FluidLogged/releases/latest) page.
3. Download the matching 1.7.10 versions of [ChunkAPI](https://github.com/FalsePattern/ChunkAPI) and [FalsePatternLib](https://github.com/FalsePattern/FalsePatternLib).
4. Drop the FluidLogged and dependency jars into your `.minecraft/mods` folder.
5. If you use Angelica, use **2.2.45 or newer**; FluidLogged relies on Angelica's native
   stored-fluid rendering there and does not ship a custom Celeritas hook.
6. Launch Minecraft using the Forge profile.

## Credits

- **FluidLogged** by FalsePattern and the MEGA Team
- **[ChunkAPI](https://github.com/FalsePattern/ChunkAPI)** for chunk data storage and synchronization
- **[FalsePatternLib](https://github.com/FalsePattern/FalsePatternLib)** for the 1.7.10 library support used by the mod
- **[GTNewHorizons](https://github.com/GTNewHorizons)** for the 1.7.10 build tooling

## License

FluidLogged is licensed under the [GNU Lesser General Public License v3](COPYING.LESSER). See [LICENSE](LICENSE) for the project notice.
