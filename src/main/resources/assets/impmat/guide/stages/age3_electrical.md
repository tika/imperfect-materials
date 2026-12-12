---
navigation:
  title: "Age 3: Electrical Age"
  position: 40
  icon: impmat:dynamo
---

# Age 3: The Electrical Age

Drag to rotate the 3D Dynamo + Copper Cable + Lamps circuit below:

<GameScene zoom="5" interactive={true}>
  <Block id="impmat:workshop_lamp" x="0" y="1" z="0" p:lit="true" />
  <Block id="impmat:copper_cable" x="1" y="1" z="0" p:east="true" p:west="true" p:up="true" />
  <Block id="impmat:workshop_lamp" x="1" y="2" z="0" p:lit="true" />
  <Block id="impmat:dynamo" x="2" y="1" z="0" p:facing="east" p:generating="true" />
  <Block id="impmat:waterwheel" x="3" y="1" z="0" p:facing="west" p:spinning="true" />
  <Block id="minecraft:stone_bricks" x="0" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="2" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="3" y="0" z="0" />
</GameScene>

## How It Works

- **Dynamo:** Coupled to a spinning **Waterwheel** to generate **120 FE/t** via standard NeoForge Energy (**amber ports**).
- **Workshop Lamp:** Draws **45 FE/t** each (2 lamps = `90 FE/t`).
- **Failure Mode — Thermal Burnout:** Cable current capacity scales with copper quality (**Crude** `50 FE/t` -> **Standard** `100 FE/t` -> **Refined** `140 FE/t` -> **Electrolytic** `200 FE/t`), minus `6 FE/t` per block of run distance.
- **Recovery:** Overloaded cables glow hot, smoke, and burn out. Right-click to splice, or right-click with a higher-quality **Copper Ingot** to upgrade the conductor in-place (reclaiming the old ingot).
