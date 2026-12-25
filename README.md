# LitematicaRG

Modern **Litematica + Syncmatica** port for Minecraft **26.4.1** / NeoForge **26.4.1.5-beta**, powered by **RollingGate 1.2.0** and **AnvilLib 2.0.1** — with **0 Mixins**.

## Features
- **Multi-Format Schematic I/O**: Native `.litematic` read & write (bit-packed multi-region NBT), plus importers for Sponge `.schem` (v2/v3), classic MCEdit `.schematic`, and vanilla `.nbt` structures.
- **GPU-Cached Ghost Projection**: Powered by AnvilLib `ProjectionScene` + `ProjectionRenderer`, supporting translucent ghost blocks, automatic wrong-block (red) & wrong-state (yellow) diff overlays, Rotation/Mirror transforms, and all 5 Layer Modes (`ALL`, `SINGLE_LAYER`, `LAYER_RANGE`, `ALL_BELOW`, `ALL_ABOVE`).
- **Area Selections & 9 Tool Modes**: Multi-subregion selections rendered via `RGWorldRenderHelper` + AnvilLib `OutlineUtil`, all 9 tool modes switchable via Ctrl+Scroll or AnvilLib's `WheelMenuBuilder` radial menu (`M + W`).
- **Material List & Schematic Verifier**: Live world & inventory comparison, toggleable HUD tracker, CSV/TXT export, and interactive mismatch inspection (`MISSING`, `EXTRA`, `WRONG_BLOCK`, `WRONG_STATE`).
- **Easy Place, Pick Block & Schematic Projects**: Pure-NeoForge Easy Place & ghost-block middle-click pick block, plus incremental versioned projects under `schematics/projects/`.
- **Syncmatica Collaborative Sync**: Server-side `world/litematica_sync/` repository synchronized over AnvilLib `@Network` / `NetworkRegistrar` packets.

## Default Hotkeys
- `M`: Main Menu
- `M + C`: Config & Hotkeys (`RGConfigScreen`)
- `M + P`: Placement Manager & Syncmatica
- `M + S`: Area Selections & Projects
- `M + L`: Material List
- `M + V`: Schematic Verifier
- `M + R`: Toggle Rendering
- `M + E`: Toggle Easy Place
- `M + W`: Tool Mode Radial Wheel
- `PageUp` / `PageDown`: Layer Up / Down
