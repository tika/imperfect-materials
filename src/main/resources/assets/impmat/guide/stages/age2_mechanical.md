---
navigation:
  title: "Age 2: Mechanical Power"
  position: 30
  icon: impmat:waterwheel
---

# Age 2: Mechanical Power

Drag to rotate the 3D Waterwheel + Water Pump setup below:

<GameScene zoom="5" interactive={true}>
  <Block id="minecraft:water" x="0" y="1" z="0" />
  <Block id="impmat:water_pump" x="1" y="1" z="0" p:facing="east" p:sealed="true" />
  <Block id="impmat:waterwheel" x="2" y="1" z="0" p:facing="west" p:spinning="true" />
  <Block id="minecraft:water" x="2" y="2" z="0" p:level="8" />
  <Block id="minecraft:stone_bricks" x="0" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="2" y="0" z="0" />
</GameScene>

## How It Works

- **Waterwheel:** Place beside or beneath **flowing water** (falling or sloped). Align its axle directly to a **Trip Hammer**, **Water Pump**, or **Dynamo**.
- **Color-Coded Ports:** **Blue ports** mark fluid intake (back/bottom) and discharge (top).
- **Failure Mode — Unsealed Leak:** Driving an unsealed **Water Pump** sprays water from its center flange. Right-click with a **Rubber Gasket** to seal it and lift water upward.
