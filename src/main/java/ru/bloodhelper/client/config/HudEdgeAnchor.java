package ru.bloodhelper.client.config;

/** Logical GUI-pixel distances survive window/GUI-scale changes and config reloads. */
public final class HudEdgeAnchor {
    public double sourceX, sourceY, sourceScale;
    public String sourceAlignment = "LEFT";
    public boolean sourceBottom;
    public String horizontal = "LEFT", vertical = "TOP";
    public double offsetX, offsetY;

    public HudEdgeAnchor copy() {
        var c = new HudEdgeAnchor();
        c.sourceX=sourceX; c.sourceY=sourceY; c.sourceScale=sourceScale; c.sourceAlignment=sourceAlignment; c.sourceBottom=sourceBottom;
        c.horizontal=horizontal; c.vertical=vertical; c.offsetX=offsetX; c.offsetY=offsetY;
        return c;
    }
    @Override public boolean equals(Object other) {
        return other instanceof HudEdgeAnchor a && Double.compare(sourceX,a.sourceX)==0 && Double.compare(sourceY,a.sourceY)==0
                && Double.compare(sourceScale,a.sourceScale)==0 && java.util.Objects.equals(sourceAlignment,a.sourceAlignment)
                && sourceBottom==a.sourceBottom && java.util.Objects.equals(horizontal,a.horizontal)
                && java.util.Objects.equals(vertical,a.vertical) && Double.compare(offsetX,a.offsetX)==0 && Double.compare(offsetY,a.offsetY)==0;
    }
    @Override public int hashCode() {
        return java.util.Objects.hash(sourceX,sourceY,sourceScale,sourceAlignment,sourceBottom,horizontal,vertical,offsetX,offsetY);
    }

    public boolean valid() {
        return Double.isFinite(sourceX) && Double.isFinite(sourceY) && Double.isFinite(sourceScale)
                && sourceScale > 0 && Double.isFinite(offsetX) && Double.isFinite(offsetY)
                && Math.abs(offsetX) <= 32768 && Math.abs(offsetY) <= 32768
                && ("LEFT".equals(horizontal) || "CENTER".equals(horizontal) || "RIGHT".equals(horizontal))
                && ("TOP".equals(vertical) || "BOTTOM".equals(vertical))
                && ("LEFT".equals(sourceAlignment) || "CENTER".equals(sourceAlignment) || "RIGHT".equals(sourceAlignment));
    }
}
