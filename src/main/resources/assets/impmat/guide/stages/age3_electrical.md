---
navigation:
  title: "Age 3: Electrical Age"
  position: 40
  icon: impmat:dynamo
---

# Age 3: The Electrical Age

Hover any highlighted block in the 3D diagram below for placement notes:

<GameScene zoom="7" padding="6" fullWidth={true} interactive={true} background="#1a1d22">
  <IsometricCamera yaw="205" pitch="28" />
  <Block id="impmat:workshop_lamp" x="0" y="1" z="0" p:lit="true" />
  <Block id="impmat:copper_cable" x="1" y="1" z="0" p:east="true" p:west="true" p:up="true" />
  <Block id="impmat:workshop_lamp" x="1" y="2" z="0" p:lit="true" />
  <Block id="impmat:dynamo" x="2" y="1" z="0" p:facing="east" p:generating="true" />
  <Block id="impmat:waterwheel" x="3" y="1" z="0" p:facing="west" p:spinning="true" />
  <Block id="minecraft:stone_bricks" x="0" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="2" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="3" y="0" z="0" />

  <BlockAnnotation x="2" y="1" z="0" color="#f2be49">
    **Dynamo** — Driven by the Waterwheel to generate 120 FE/t (amber power ports).
  </BlockAnnotation>
  <BlockAnnotation x="1" y="1" z="0" color="#f28527">
    **Insulated Copper Cable** — Overloads & burns out on Crude copper under 2 lamps (90 FE/t). Right-click with Refined copper to upgrade in-place!
  </BlockAnnotation>
  <BlockAnnotation x="0" y="1" z="0" color="#fff099">
    **Workshop Lamp** — Draws 45 FE/t via NeoForge Energy.
  </BlockAnnotation>
</GameScene>

## How It Works

- **Thermal Overload:** Cable capacity scales with copper quality (**Crude** `50` -> **Standard** `100` -> **Refined** `140` -> **Electrolytic** `200 FE/t`) minus `6 FE/t` per block of run length.
- **Recovery:** Right-click a burned-out cable to splice it, or right-click with a higher-quality **Copper Ingot** to upgrade the conductor in-place (reclaiming the old ingot).
