package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.scale.BirdModelScaleProfile;
import java.util.Locale;

/** Fractions of a normal adult bird, independent of inventory and menu preview fitting. */
public enum BirdFigurineSize {
    ORIGINAL(1), LARGE(.75F), MEDIUM(.5F), SMALL(.25F);

    private final float ratio;
    BirdFigurineSize(float ratio) { this.ratio = ratio; }
    public float ratio() { return ratio; }
    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static BirdFigurineSize read(String id, boolean legacySmall) {
        for (var size : values()) if (size.id().equals(id)) return size;
        return legacySmall ? SMALL : ORIGINAL;
    }

    public float modelScale(String id) { return adultModelScale(id) * ratio; }

    public static float adultModelScale(String id) {
        var species = BirdSpecies.fromId(id);
        if (species == null) species = BirdSpecies.SPARROW;
        // Reuse the same profiles as the living renderers; no April Fools or individual variation.
        BirdModelScaleProfile profile = switch (species) {
            case NIGHT_HERON -> BirdModelScaleProfile.NIGHT_HERON;
            case SPARROW -> BirdModelScaleProfile.SPARROW;
            case LONG_TAILED_TIT -> BirdModelScaleProfile.LONG_TAILED_TIT;
            case COCKATIEL -> BirdModelScaleProfile.COCKATIEL;
            case MACAW -> BirdModelScaleProfile.MACAW;
            case BUDGERIGAR -> BirdModelScaleProfile.BUDGERIGAR;
            case SPOTTED_DOVE -> BirdModelScaleProfile.SPOTTED_DOVE;
            case PIGEON -> BirdModelScaleProfile.COLUMBID;
            case CROW -> BirdModelScaleProfile.CROW;
            case SEAGULL -> BirdModelScaleProfile.SEAGULL;
            case KIWI -> BirdModelScaleProfile.KIWI;
            case MYNA -> BirdModelScaleProfile.MYNA;
            case CASSOWARY -> BirdModelScaleProfile.CASSOWARY;
            case KESTREL -> BirdModelScaleProfile.KESTREL;
            case WOODCOCK -> BirdModelScaleProfile.WOODCOCK;
            case UMBRELLA_COCKATOO -> BirdModelScaleProfile.UMBRELLA_COCKATOO;
            case COCKATOO -> BirdModelScaleProfile.COCKATOO;
            case KINGFISHER -> BirdModelScaleProfile.KINGFISHER;
            case OSTRICH -> BirdModelScaleProfile.OSTRICH;
            case JAVA_SPARROW -> BirdModelScaleProfile.JAVA_SPARROW;
            case PLUMBEOUS_WATER_REDSTART -> BirdModelScaleProfile.PLUMBEOUS_WATER_REDSTART;
            case HUMMINGBIRD -> null; // Its authored geometry is already life size.
        };
        return profile == null ? 1 : profile.baseRenderScale();
    }
}
