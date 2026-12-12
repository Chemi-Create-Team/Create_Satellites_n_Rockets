package net.createaerospace.assembly;

public record SpacecraftDimensions(double width, double height, double depth, double span, double panelDepth,
        int panelsPerWing, double reflectorDiameter, double reflectorOffset) {
    // GPS Block II drawing MGS-891120-4669, inches converted to metres.
    private static final SpacecraftDimensions GPS = new SpacecraftDimensions(1.4732, 1.5, 1.6,
        (58 + 2 * (17.1 + 68)) * .0254, 2 * 67.8 * .0254, 2, 1.5, 0);
    // NASA TDRS K/L/M: 2.5 m bus, 21 × 13.6 m deployed plan and 4.6 m reflectors.
    private static final SpacecraftDimensions RELAY = new SpacecraftDimensions(2.5, 2.5, 2.5,
        21, 2.5, 4, 4.6, 4.5);

    public static SpacecraftDimensions of(boolean relay) {
        return relay ? RELAY : GPS;
    }

    public double wingRoot() {
        return width / 2 + (relay() ? .60 : 17.1 * .0254);
    }

    public double panelLength() {
        return (span / 2 - wingRoot()) / panelsPerWing;
    }

    public double hingeHeight() {
        return height * .62;
    }

    public double stowedHeight() {
        return Math.max(height + .5, hingeHeight() + panelLength() + .5);
    }

    public int bodyLevels() {
        return (int) Math.ceil(height);
    }

    public boolean relay() {
        return reflectorOffset > 0;
    }
}
