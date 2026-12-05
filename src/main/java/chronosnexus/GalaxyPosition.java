package chronosnexus;

/** Coordinates in the model's distance units. */
public record GalaxyPosition(double x, double y, double z) {
    public GalaxyPosition {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordinates must be finite");
        }
    }
}
