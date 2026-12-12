---
navigation:
  title: "Age 0: Copper & Forging"
  position: 10
  icon: impmat:bloomery_brick
---

# Age 0: Copper & Forging

Hover any highlighted block in the 3D diagram below for placement notes:

<GameScene zoom="7" padding="6" fullWidth={true} interactive={true} background="#1a1d22">
  <IsometricCamera yaw="205" pitch="28" />
  <Block id="impmat:bloomery_brick" x="0" y="1" z="0" p:facing="south" />
  <Block id="impmat:bloomery_brick" x="0" y="2" z="0" p:facing="south" p:extension="true" />
  <Block id="minecraft:campfire" x="2" y="0" z="0" p:lit="true" />
  <Block id="impmat:trip_hammer" x="2" y="1" z="0" p:facing="east" p:extension="true" />
  <Block id="impmat:trip_hammer" x="3" y="1" z="0" p:facing="east" />
  <Block id="minecraft:stone_bricks" x="0" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" y="0" z="0" />
  <Block id="minecraft:stone_bricks" x="3" y="0" z="0" />

  <BlockAnnotation x="0" y="1" z="0" color="#dfa483">
    **Bloomery** — Load copper ore + Charcoal. Sneak-click with empty hand to pump the bellows.
  </BlockAnnotation>
  <BlockAnnotation x="2" y="0" z="0" color="#f28527">
    **Recessed Campfire Hearth** — Heats the Trip Hammer anvil cleanly from below.
  </BlockAnnotation>
  <BlockAnnotation x="3" y="1" z="0" color="#f2be49">
    **Copper Crank** — Turn 4 times once the bloom glows. Cold strikes crack the bloom!
  </BlockAnnotation>
</GameScene>

## Steps

1. **Prospect** rich copper veins for **Malachite**, **Chalcopyrite**, or **Native Copper**.
2. **Smelt** ore + **Charcoal** in the **Bloomery** to produce a **Copper Bloom**.
3. **Heat & Forge** the bloom on the **Trip Hammer** anvil over a lit **Campfire** and turn the crank **4 times**.
