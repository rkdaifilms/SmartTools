package com.smarttools.calendar

/** A named, deterministic geometry blueprint for each native OpenGL 3D clock. */
internal data class ClockModelSpec(
    val id: String,
    val name: String,
    val collection: String,
    val paletteKey: String,
    val layoutCode: Int,
    val ringCount: Int,
    val gearCount: Int,
    val orbitCount: Int,
    val mazeTopology: Int,
    val motionProfile: Int,
)

internal object ClockModelCatalog {
    private data class CollectionSpec(val id: String, val title: String, val palette: String, val names: List<String>)

    private val collections = listOf(
        CollectionSpec("MYTHIC", "Mythic Beasts", "GOLD", listOf(
            "Naga Coil", "Dragon Crown", "Phoenix Spiral", "Garuda Orbit",
            "Serpent Labyrinth", "Cobra Jewel", "Celestial Griffin", "Thunder Roc",
            "Moon Wyvern", "Ember Drake", "Jade Basilisk", "Ruby Hydra",
            "Silver Kirin", "Obsidian Chimera", "Solar Sphinx", "Aether Leviathan",
            "Storm Manticore", "Crystal Pegasus", "Eclipse Dragon", "Golden Makara",
            "Sapphire Nāga", "Inferno Phoenix", "Frost Wyrm", "Temple Guardian",
            "Prismatic Roc", "Emerald Wyvern", "Dusk Griffin", "Aurora Serpent",
            "Crimson Hydra", "Starborn Kirin", "Iron Basilisk", "Pearl Leviathan",
            "Sunfire Drake", "Shadow Chimera", "Royal Sphinx", "Glacier Manticore",
            "Lotus Phoenix", "Cosmic Makara", "Dawn Guardian", "Eternal Dragon"
        )),
        CollectionSpec("ROYAL", "Royal & Sacred", "ROYAL", listOf(
            "Lotus Throne", "Ganesha Mandala", "Crown of Twelve", "Imperial Lotus",
            "Temple of Time", "Maharaja Astrolabe", "Sacred Geometry", "Golden Peacock",
            "Jade Mandala", "Sun Temple", "Moon Temple", "Royal Elephant",
            "Lotus Cathedral", "Sapphire Shrine", "Celestial Diya", "Pearl Palace",
            "Vajra Compass", "Gilded Stupa", "Ornate Chakra", "Divine Garden",
            "Regal Banyan", "Sandalwood Dial", "Ruby Pavilion", "Ivory Archway",
            "Silver Lotus", "Mosaic Sanctum", "Amber Pagoda", "Royal Constellation",
            "Saffron Mandala", "Emerald Courtyard", "Crown Jewel", "Palace Labyrinth",
            "Lotus Waterwheel", "Temple Bell", "Golden Kalasha", "Sacred Orbit",
            "Velvet Pavilion", "Marble Mandala", "Sunrise Shrine", "Eternal Lotus"
        )),
        CollectionSpec("CHASE", "Predator Realms", "RUBY", listOf(
            "Tiger Pursuit", "Panther Circuit", "Lion's Labyrinth", "Wolf Moon Chase",
            "Jaguar Gear Hunt", "Leopard Spiral", "Cobra and Tiger", "Snow Leopard Maze",
            "Eagle's Descent", "Falcon Flightpath", "Shark Current", "Orca Orbit",
            "Crocodile Delta", "Scorpion Clockwork", "Raven's Riddle", "Foxfire Tracks",
            "Lynx Snowfield", "Bearclaw Mechanism", "Hawk's Compass", "Viper Switchback",
            "Prowling Panther", "Lionheart Rings", "Tigerstripe Turbine", "Jaguar Eclipse",
            "Wolfpack Orrery", "Falcon Gearwing", "Serpent's Crossing", "Cheetah Sprint",
            "Osprey Spiral", "Raptor Labyrinth", "Moonlit Stalker", "Savanna Pursuit",
            "Jungle Ambush", "Arctic Tracker", "Desert Hunter", "Rainforest Circuit",
            "Cliffside Eagle", "Deepwater Predator", "Night Prowler", "Wild Kingdom"
        )),
        CollectionSpec("MECHANICAL", "Mechanical Puzzles", "COPPER", listOf(
            "Infinite Gear Maze", "Impossible Escapement", "Four-Way Gearlock", "Rotating Labyrinth",
            "Pendulum Cathedral", "Twin Tourbillon", "Spiral Gear Vault", "Sliding Number Maze",
            "Interlocked Orbits", "Mechanical Flower", "Gear Bridge Puzzle", "The Hidden Ratchet",
            "Seven-Ring Cipher", "Helical Escapement", "Nested Gear Worlds", "Floating Balance",
            "Twelve Gate Puzzle", "The Moving Asterism", "Double Helix Clock", "Clockwork Waterfall",
            "Reversible Gearbox", "The Secret Meridian", "Tessellated Engine", "Crown of Pinions",
            "Maze of Levers", "Orbiting Bridges", "The Brass Paradox", "Triple Axis Engine",
            "The Locked Minute", "Pendulum Labyrinth", "Gearwork Kaleidoscope", "The Rotating Key",
            "Twenty-Four Chambers", "The Endless Ratchet", "The Golden Differential", "Spiral Staircase Gear",
            "The Clockwork Iris", "The Puzzle Orrery", "The Hidden Escapement", "The Grand Mechanism"
        )),
        CollectionSpec("COSMIC", "Cosmic & Luxury", "SAPPHIRE", listOf(
            "Nebula Observatory", "Saturn Ring Engine", "Galactic Compass", "Black Hole Orrery",
            "Stellar Cathedral", "Comet Tail Chronos", "Lunar Eclipse Dial", "Solar Flare Engine",
            "Andromeda Spiral", "Quasar Mechanism", "Meteor Shower Maze", "Celestial Tide",
            "Pulsar Heartbeat", "Cosmic Hourglass", "Deep Space Atlas", "Aurora Borealis",
            "Planetary Geartrain", "Constellation Vault", "Milky Way Labyrinth", "Eclipse Observatory",
            "Diamond Supernova", "Platinum Cosmos", "Sapphire Nebula", "Ruby Starfield",
            "Emerald Galaxy", "Pearl Moonphase", "Titanium Orbit", "Gravity Well Clock",
            "Dark Matter Rings", "Stardust Escapement", "Heavenly Meridian", "Orion's Mechanism",
            "Polaris Compass", "Lunar Garden", "Solar Crown", "Event Horizon",
            "Interstellar Maze", "The Cosmic Key", "Infinite Universe", "The Last Star"
        )),
    )

    private val modelPalettes = listOf("GOLD", "JADE", "SAPPHIRE", "RUBY", "COPPER", "SILVER", "VIOLET", "CRIMSON")

    val models: List<ClockModelSpec> = collections.flatMapIndexed { collectionIndex, collection ->
        collection.names.mapIndexed { localIndex, name ->
            val index = collectionIndex * 40 + localIndex
            ClockModelSpec(
                id = "CLOCK_${(index + 1).toString().padStart(3, '0')}",
                name = name,
                collection = collection.title,
                paletteKey = modelPalettes[(index * 5 + collectionIndex) % modelPalettes.size],
                layoutCode = index,
                ringCount = 2 + ((index * 7 + 1) % 5),
                gearCount = 6 + ((index * 11 + 3) % 19),
                orbitCount = 1 + ((index * 13 + 2) % 7),
                // 73 is coprime to 200, so every clock receives its own maze seed.
                mazeTopology = (index * 73 + 19) % 200,
                motionProfile = (index * 19 + 5) % 23,
            )
        }
    }

    init {
        check(models.size == 200) { "Clock catalogue must contain exactly 200 models" }
        check(models.map { it.id }.toSet().size == 200) { "Clock model IDs must be unique" }
        check(models.map { it.layoutCode }.toSet().size == 200) { "Clock layouts must be unique" }
        check(models.map { it.mazeTopology }.toSet().size == 200) { "Clock maze topologies must be unique" }
    }
}
