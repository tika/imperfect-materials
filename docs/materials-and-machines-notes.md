1. **Ores:** Copper (needs refining), Iron (needs carbon).
2. **Machine 1:** `Bloomery` (Turns Ore $\rightarrow$ Dirty Ingot).
3. **Machine 2:** `Trip Hammer` (Turns Ingot $\rightarrow$ Plate/Rod).
◦ _Minigame:_ Time the hits to align grain structure.
4. **Item:** `Thermal Excavator` (The Goal).
5. **UI:** A "Tooltip" that shows: _Temperature: 400°C / Max: 800°C_.

# Items

## Raw Resources

To modify existing vanilla ores / materials, use Global Loot Modifiers (GLM)



### Copper

- **Malachite Cluster** (`raw_malachite`)
    - Texture: green/teal/rocky
    - `State: Oxidized`
    - RL context: Copper Carbonate Hydroxide. "Rusted" copper.
- **Chalcopyrite Cluster** (`raw_chalcopyrite`)
    - Texture: Brass-yellow/metallic
    - `State: Sulfurous`
    - RL context: Copper Iron Sulfide. The most common copper ore.
- **Native Copper Cluster** (`raw_native_copper`)
    - Texture: Red-gold, branching
    - `State: Native`
    - RL context: Pure metal formed geologically.



### Iron

- **Hematite Chunk** (`raw_hematite`)
    - Texture: Red, dusty, silver
    - `State: Oxidized`
    - RL context: Iron Oxide ($Fe_2O_3$). Standard iron ore.
- **Magnetite Chunk** (`raw_magnetite`)
    - Texture: Black, cubic, metallic
    - `State: Magnetic`
    - RL context: Iron Oxide ($Fe_3O_4$). Naturally magnetic.
- Bog Iron Clump (`raw_bog_iron`)
    - Texture: Brown, muddy, porous
    - `State: Impure`
    - RL context: Iron formed in swamps by bacteria. High Phosphorus.



## Intermediates

### Copper

- Roasted Copper Dust (`roasted_copper_dust`)
    - Machine used: Roasting Oven
    - `Sulfur: 0%`. The clean input for smelting.
- Copper Bloom (`copper_bloom`)
    - Machine used: Bloomery
    - `Grade: [Calculated]`. A spongy, hot, porous mass.

### Iron

- Iron Bloom (`iron_bloom`)
    - Machine used: Bloomery
    - `Grade: [Calculated]`. Glowing hot sponge iron.
- High-Carbon Bloom (`steel_bloom`)
    - Machine used: Bloomery
    - `Carbon: High`. Result of mixing Iron + Coal.



**Other**

- Sulfur Pile (`sulfur_dust`)
    - Machine used: Roasting Oven
    - Byproduct. Yellow powder. Flammable.
- Slag (`slag_chunk`)
    - Machine used: Bloomery
    - Glassy waste. Clogs machines if not removed.



## Finished Goods

- Copper Ingot (`copper_ingot`)
    - D, C, B, A, S
    - Crafting wires, heat sinks, pipes.
- Wrought Iron Ingot (`iron_ingot`)
    - D, C, B, A, S
    - Crafting plates, basic machine frames.
- Steel Ingot (`steel_ingot`)
    - D, C, B, A, S
    - **Thermal Excavator**, High-tier tools.
- Copper Plate (`copper_plate`)
    - D, C, B, A, S
    - Heat sinks. Made by hammering ingots.
- Steel Rod (`steel_rod`)
    - D, C, B, A, S
    - Tool handles, drill bits. Made by hammering ingots.



# Machines

- Roasting Oven (`roasting_oven`)
    - Process: `raw_chalcopyrite` → `roasted_copper_dust` + `sulfur_dust`
    - **Temperature Control:** Must stay hot enough to liberate gas, but not melt the ore.
- Bloomery (`bloomery_brick`)
    - Process: Ores / Dusts + Charcoal → `_bloom + slag_chunk`
    - **Reduction:** Converts Oxide to Metal. Generates Slag based on input dirtiness.
- Trip Hammer (`trip_hammer`)
    - Process: Hot Blooms / Ingots → Ingots / Plates / Rods
    - **Timing:** A mechanical hammer that strikes periodically. Player must place item on anvil.



# Tools

- Thermal Excavator (`thermal_excavator`)
    - Required: Steel Rod (Drill), Copper Plate (Heat Sink)
    - **Heat System:** Mining speed increases with Temp. Durability drops if "Heat Sink" grade is low.



# Process Catalog

### **Process A: Desulfurization (Cleaning Copper)**

1. **Input:** `raw_chalcopyrite` (Item).
2. **Machine:** `roasting_oven`.
3. **Logic:** Removes `State: Sulfurous`.
4. **Output:** `roasted_copper_dust` (Item) + `sulfur_dust` (Item).



### **Process B: Reduction (Smelting)**

1. **Input:** `roasted_copper_dust` OR `raw_malachite` OR `raw_hematite`.
2. **Machine:** `bloomery_brick` (Requires Fuel).
3. **Logic:**
    - If Input has `State: Sulfurous` (Player skipped Process A) -> **30% Purity Penalty**.
    - If Input has `State: Oxidized` (Malachite) -> **10% Purity Penalty** (Natural loss).
    - Calculates Slag amount (more impurities = more slag).
4. **Output:** `[metal]_bloom` (Item) + `slag_chunk` (Item).



### **Process C: Shingling (Hammering)**

1. **Input:** `[metal]_bloom` (Item).
2. **Machine:** `trip_hammer`.
3. **Logic:**
    - Converts NBT Purity Float (e.g., 0.82) into Discrete Grade (e.g., Grade C).
4. **Output:** `[metal]_ingot` (Item). _Now Stackable._



## Ore Generation rules

**Copper Generation Rules:**

- **Surface (Y > 48):** Purity 30-50%. Trait: `[Oxidized]`.
    - _Gameplay:_ Easy to find, but melts into low-grade wire (high resistance).
- **Mid-Level (Y 0 to 48):** Purity 50-70%. Trait: `[None]`.
- **Deep (Y < 0):** Purity 70-90%. Trait: `[Sulfur Rich]`.
    - _Gameplay:_ High purity, but requires a "Roasting" step to remove sulfur or the ingot becomes brittle.
- **Dripstone Caves:** Purity 90-99%. Trait: `[Native]`.
    - _Gameplay:_ The jackpot. Can be used for high-tier electronics immediately.



**Iron Generation Rules:**

- **Standard:** Purity 60%.
- **Deepslate (Magnetite):** Purity 75%. Magnetic properties (useful for motors).
- **Swamp Biomes (Bog Iron):** Purity 40%. Trait: `[Phosphorus]`.
    - _Defect:_ "Cold Shortness" (Steel made from this breaks if used in cold biomes/freezers).



**The New Tooltip Layout:**

> Sulfurous Copper ClusterQuality: B (Good)
>
> ⚠️ **High Sulfur Content**_Roast to remove (produces Sulfuric Acid).Direct smelting will cause brittleness._



## 1. World Generation & Ores

_We use Global Loot Modifiers to change vanilla drops into these variants based on biome and depth._

### **Copper Variants**

- **Malachite Cluster** (`raw_malachite`)
    - **Texture:** Green/Teal, rocky.
    - **Location:** Surface (Y > 48).
    - **Processing Rule: Oxidized.** (Contains Oxygen).
    - **Game Logic:** If smelted directly, loses 10-20% mass to slag. Ideally needs acid cleaning (Future feature).
- **Chalcopyrite Cluster** (`raw_chalcopyrite`)
    - **Texture:** Brass-yellow, metallic.
    - **Location:** Deep Underground (Y < 0).
    - **Processing Rule: Sulfurous.** (Contains Sulfur).
    - **Game Logic:** Must be **Roasted** first. If smelted directly, the bar becomes [Brittle].
- **Native Copper Cluster** (`raw_native_copper`)
    - **Texture:** Red-gold, branching veins.
    - **Location:** Dripstone Caves.
    - **Processing Rule: Native.** (Pure Metal).
    - **Game Logic:** No penalty. Can be processed directly into High-Grade wire.

### **Iron Variants**

- **Hematite Chunk** (`raw_hematite`)
    - **Texture:** Red, dusty.
    - **Location:** Standard generation.
    - **Processing Rule: Oxide.** (Standard).
    - **Game Logic:** The baseline iron ore.
- **Magnetite Chunk** (`raw_magnetite`)
    - **Texture:** Black, cubic.
    - **Location:** Deepslate.
    - **Processing Rule: Magnetic.**
    - **Game Logic:** Yields slightly more iron; needed for motors later.
- **Bog Iron Clump** (`raw_bog_iron`)
    - **Texture:** Muddy brown.
    - **Location:** Swamps / Rivers.
    - **Processing Rule: Impure.** (Phosphorus).
    - **Game Logic:** Yields "Cold Short" steel (breaks in cold biomes) unless heavily refined.

---

## 2. The Intermediates

_Items that exist only inside the factory flow._

### **Dusts & Blooms**

- **Roasted Copper Dust** (`roasted_copper_dust`)
    - **Source:** Roasting Oven (from Chalcopyrite).
    - **Stats:** Sulfur removed. Ready for smelting.
- **Copper Bloom** (`copper_bloom`)
    - **Source:** Bloomery.
    - **Visual:** A hot, glowing, porous sponge of copper.
    - **Logic:** Stores the `Purity` float value before it gets "Binned" into a grade.
- **Iron Bloom** (`iron_bloom`)
    - **Source:** Bloomery (Iron only).
    - **Visual:** Glowing sponge iron.
- **High-Carbon Bloom** (`steel_bloom`)
    - **Source:** Bloomery (Iron + Charcoal).
    - **Visual:** Darker glowing bloom.
    - **Logic:** Required to make Steel.

### **Byproducts**

- **Sulfur Dust** (`sulfur_dust`)
    - **Source:** Roasting Oven.
    - **Use:** Essential for making Sulfuric Acid (Battery Tier).
- **Slag Chunk** (`slag_chunk`)
    - **Source:** Bloomery.
    - **Use:** Waste. Can be crushed into gravel/concrete.

---

## 3. The Finished Goods

_These items are "Graded." They stack with other items of the same Grade._

**Grades:** D (Scrap), C (Standard), B (Refined), A (High-Spec), S (Perfect).

- **Copper Ingot** (`copper_ingot`)
    - _Usage:_ Wire drawing, heat sinks. Low grades overheat.
- **Wrought Iron Ingot** (`iron_ingot`)
    - _Usage:_ Structural plates. Low grades rust faster.
- **Steel Ingot** (`steel_ingot`)
    - _Usage:_ Tools, drill bits. Low grades break faster.
- **Copper Plate** (`copper_plate`)
    - _Usage:_ The primary component for **Heat Sinks**.
- **Steel Rod** (`steel_rod`)
    - _Usage:_ The primary component for **Tool Handles** and **Drill Tips**.

---

## 4. The Machines

_The blocks that process the materials._

1. **Roasting Oven** (`roasting_oven`)
    - **Process:** `raw_chalcopyrite` →`roasted_copper_dust` + `sulfur_dust`
    - **Mechanic:** Temperature Control. Must stay in the "Roast Zone" (400-600°C). If too hot, ore melts and clogs.
2. **Bloomery** (`bloomery_brick`)
    - **Process:** Ore/Dust + Charcoal → `Bloom` + `Slag`
    - **Mechanic:** Reduction. It calculates the impurity of the input and spawns a proportional amount of Slag.
3. **Trip Hammer** (`trip_hammer`)
    - **Process:** Hot Bloom → Ingot
    - **Mechanic:** Timing Minigame.
        - _Hit while glowing:_ Improves Grade.
        - _Hit while cold:_ Cracks the ingot (downgrades it).

---

## 5. The Goal: The Thermal Excavator

_The MVP Item that proves the system is fun._

- **Item:** `thermal_excavator`
- **Components:**
    - **Drill Tip:** `Steel Rod` (Determines mining level).
    - **Heat Sink:** `Copper Plate` (Determines cooling rate).
- **Mechanic:**
    - Mining blocks adds **Heat**.
    - Hotter Drill = Faster Mining (Softens rock).
    - **Danger:** If Heat > Max Temp (determined by Copper Grade), the drill stops working.

---

## 6. Process Flow Logic

_The exact code logic for the three main loops._

### **Process A: The Sulfur Cleanse (Mid-Game)**

- **Input:** `raw_chalcopyrite`
- **Action:** Roast in Oven.
- **Result:** `roasted_copper_dust` (Clean).
- **Why:** Removes the penalty for the next step.

### **Process B: The Reduction (Smelting)**

- **Input:** `roasted_copper_dust` OR `raw_malachite`
- **Action:** Smelt in Bloomery with Charcoal.
- **Calculation:**
    - Start Purity = Input Purity (e.g., 80%).
    - _If Malachite:_ -10% (Oxide loss).
    - _If Unroasted Chalcopyrite:_ -30% (Sulfur embrittlement).
    - _Slag Gen:_ (1.0 - Final Purity) * Mass.
- **Result:** `copper_bloom` (Stores the final Float value).

### **Process C: The Shaping (Binning)**

- **Input:** `copper_bloom` (Purity: 0.72)
- **Action:** Hammer on Trip Hammer.
- **Calculation:**
    - 0.72 Purity $\rightarrow$ rounds to **Grade C**.
- **Result:** `copper_ingot` (Grade C). **[Stackable]**.
