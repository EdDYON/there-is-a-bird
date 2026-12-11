package EdDYON.guaniao.config;

public class BirdSpeciesConfig {
    public boolean enabled = true;
    public boolean naturalSpawning = true;
    public double spawnMultiplier = 1.0D;
    public int minGroup = 1;
    public int maxGroup = 1;
    public double droppingFrequencyMultiplier = 1.0D;
    public boolean naturalFeathersEnabled = true;
    public double featherFrequencyMultiplier = 1.0D;
    public double soundVolumeMultiplier = 1.0D;
    public int maxWildNearby = 12;
    public double flockRadius = 12.0D;
    public int flockMaxMembers = 12;
    public int foodScanInterval = 20;
    public int threatScanInterval = 20;
    public double ownerTeleportDistance = 24.0D;
    public double ambientSoundCooldownMultiplier = 1.0D;

    public BirdSpeciesConfig() {
    }

    public BirdSpeciesConfig(BirdSpecies species) {
        this.minGroup = species.defaultMinGroup();
        this.maxGroup = species.defaultMaxGroup();
        this.maxWildNearby = switch (species) {
            case SPARROW, LONG_TAILED_TIT, PIGEON -> 12;
            case PLUMBEOUS_WATER_REDSTART -> 2;
            case BUDGERIGAR, SPOTTED_DOVE, SEAGULL, MYNA, HUMMINGBIRD, JAVA_SPARROW -> 8;
            case COCKATIEL, CROW, KIWI, WOODCOCK -> 6;
            case KESTREL, CASSOWARY, OSTRICH -> 3;
            case MACAW, NIGHT_HERON, UMBRELLA_COCKATOO, COCKATOO, KINGFISHER -> 4;
        };
        this.flockMaxMembers = switch (species) {
            case SPARROW -> 12;
            case LONG_TAILED_TIT, BUDGERIGAR, PIGEON -> 10;
            case SEAGULL, MYNA, JAVA_SPARROW -> 8;
            case COCKATIEL, SPOTTED_DOVE, CROW -> 6;
            case NIGHT_HERON, KIWI -> 4;
            case WOODCOCK, KESTREL, HUMMINGBIRD, KINGFISHER, OSTRICH, PLUMBEOUS_WATER_REDSTART -> 2;
            case CASSOWARY -> 1;
            case MACAW, UMBRELLA_COCKATOO, COCKATOO -> 3;
        };
        if (species == BirdSpecies.PLUMBEOUS_WATER_REDSTART) {
            this.flockRadius = 8.0D;
            this.foodScanInterval = 40;
            this.threatScanInterval = 20;
        }
        if (species == BirdSpecies.WOODCOCK) {
            this.flockRadius = 9.0D;
            this.foodScanInterval = 40;
            this.threatScanInterval = 24;
        }
        if (species == BirdSpecies.KINGFISHER) {
            this.flockRadius = 8.0D;
            this.foodScanInterval = 40;
            this.threatScanInterval = 16;
        }
        if (species == BirdSpecies.KESTREL) {
            this.flockRadius = 10.0D;
            this.foodScanInterval = 8;
            this.threatScanInterval = 12;
        }
        if (species == BirdSpecies.CASSOWARY) {
            this.flockRadius = 8.0D;
            this.foodScanInterval = 30;
            this.threatScanInterval = 10;
        }
        if (species == BirdSpecies.OSTRICH) {
            this.flockRadius = 12.0D;
            this.foodScanInterval = 30;
            this.threatScanInterval = 20;
        }
        if (species == BirdSpecies.UMBRELLA_COCKATOO || species == BirdSpecies.COCKATOO) {
            // A calm, deliberate bird: fewer food/threat scans per second than an
            // actively foraging species, which also keeps the observe/inspect
            // goals cheap when several live near a player base.
            this.flockRadius = 12.0D;
            this.foodScanInterval = 24;
            this.threatScanInterval = 16;
        }
    }

    public BirdSpeciesConfig copy() {
        BirdSpeciesConfig copy = new BirdSpeciesConfig();
        copy.enabled = this.enabled;
        copy.naturalSpawning = this.naturalSpawning;
        copy.spawnMultiplier = this.spawnMultiplier;
        copy.minGroup = this.minGroup;
        copy.maxGroup = this.maxGroup;
        copy.droppingFrequencyMultiplier = this.droppingFrequencyMultiplier;
        copy.naturalFeathersEnabled = this.naturalFeathersEnabled;
        copy.featherFrequencyMultiplier = this.featherFrequencyMultiplier;
        copy.soundVolumeMultiplier = this.soundVolumeMultiplier;
        copy.maxWildNearby = this.maxWildNearby;
        copy.flockRadius = this.flockRadius;
        copy.flockMaxMembers = this.flockMaxMembers;
        copy.foodScanInterval = this.foodScanInterval;
        copy.threatScanInterval = this.threatScanInterval;
        copy.ownerTeleportDistance = this.ownerTeleportDistance;
        copy.ambientSoundCooldownMultiplier = this.ambientSoundCooldownMultiplier;
        return copy;
    }
}
