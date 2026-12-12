---
navigation:
  title: "Age 1: Roasting & Rubber"
  position: 20
  icon: impmat:latex_tap
---

# Age 1: Roasting, Ores & Rubber

Hover any highlighted block in the 3D diagram below for placement notes:

<GameScene zoom="7" padding="6" fullWidth={true} interactive={true} background="#1a1d22">
  <IsometricCamera yaw="205" pitch="28" />
  <Block id="impmat:roasting_oven" x="0" y="1" z="0" p:facing="south" />
  <Block id="impmat:roasting_oven" x="0" y="2" z="0" p:facing="south" p:extension="true" />
  <Block id="impmat:rubber_log" x="2" y="1" z="0" p:axis="y" />
  <Block id="impmat:tapped_rubber_log" x="2" y="2" z="0" p:facing="south" p:fill="3" />
  <Block id="impmat:rubber_log" x="2" y="3" z="0" p:axis="y" />
  <Block id="minecraft:grass_block" x="2" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="0" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" y="0" z="0" />

  <BlockAnnotation x="0" y="1" z="0" color="#f28527">
    **Roasting Oven** — Roasts Chalcopyrite with coal/charcoal to remove sulfur before smelting.
  </BlockAnnotation>
  <BlockAnnotation x="2" y="2" z="0" color="#eee8d8">
    **Tapped Rubber Log** — Right-click with a Latex Tap; collect Raw Latex once the cup fills.
  </BlockAnnotation>
</GameScene>

## Key Steps

- **Roasting Sulfides:** Smelting raw **Chalcopyrite** directly loses **15% purity**. Roast it first into **Roasted Copper Dust**.
- **Rubber Tapping:** Fit a **Latex Tap** onto a vertical **Rubber Log** (jungles & swamps), collect **Raw Latex**, cure into **Cured Rubber**, and shape into **Rubber Gaskets** or cable jackets.
