---
navigation:
  title: "Age 2: Mechanical Power"
  position: 30
  icon: impmat:waterwheel
---

# Age 2: Mechanical Power

Hover any highlighted block in the 3D diagram below for placement notes:

<GameScene zoom="7" padding="6" fullWidth={true} interactive={true} background="#1a1d22">
  <IsometricCamera yaw="205" pitch="28" />
  <Block id="minecraft:water" x="0" y="1" z="0" />
  <Block id="impmat:water_pump" x="1" y="1" z="0" p:facing="east" p:sealed="true" />
  <Block id="impmat:waterwheel" x="2" y="1" z="0" p:facing="west" p:spinning="true" />
  <Block id="minecraft:water" x="2" y="2" z="0" p:level="8" />
  <Block id="minecraft:stone_bricks" x="0" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="2" y="0" z="0" />

  <BlockAnnotation x="2" y="2" z="0" color="#58acd9">
    **Flowing Water** — Falling or sloped water spins the Waterwheel below.
  </BlockAnnotation>
  <BlockAnnotation x="2" y="1" z="0" color="#f2be49">
    **Waterwheel** — Align its axle directly to a Trip Hammer, Water Pump, or Dynamo.
  </BlockAnnotation>
  <BlockAnnotation x="1" y="1" z="0" color="#9adcf2">
    **Water Pump** — Blue ports mark intake (back/bottom) & discharge (top). Right-click with a Rubber Gasket to stop leaks!
  </BlockAnnotation>
</GameScene>

## How It Works

- **Waterwheel:** Spins from adjacent **flowing water** and drives any aligned machine automatically.
- **Unsealed Leak:** An unsealed **Water Pump** sprays water from its center flange until you fit a **Rubber Gasket**.
