package ru.bloodhelper.client.gui;

import java.util.ArrayList;
import java.util.List;

/** Screen-space group translation. Every member receives the same delta, preserving anchors and spacing. */
public final class HudSnap {
    public record Box(double x, double y, double width, double height) {
        public double right() { return x + width; }
        public double bottom() { return y + height; }
    }
    public record Guide(boolean vertical, double coordinate, double from, double to, double gap) { }
    public record Result(double dx, double dy, List<Guide> guides) { }
    private record Candidate(double origin, Guide guide) { }
    private HudSnap() { }
    public static Result move(Box group, double dx, double dy, List<Box> neighbors,
                              int width, int height, boolean snapping, int gap) {
        double x = clamp(group.x + dx, 0, Math.max(0, width - group.width));
        double y = clamp(group.y + dy, 0, Math.max(0, height - group.height));
        if (!snapping) return new Result(x - group.x, y - group.y, List.of());
        var gx = new ArrayList<Candidate>(); var gy = new ArrayList<Candidate>();
        screenCandidates(gx, width, group.width, height, true, gap);
        screenCandidates(gy, height, group.height, width, false, gap);
        for (var b : neighbors) {
            // Align edges/centers; fixed-gap candidates only apply to adjacent rows/columns.
            align(gx, b.x, b.width, group.width, b.y, b.bottom(), y, y + group.height, true);
            align(gy, b.y, b.height, group.height, b.x, b.right(), x, x + group.width, false);
            if (overlap(y, y + group.height, b.y, b.bottom())) {
                gx.add(new Candidate(b.right() + gap, new Guide(true, b.right() + gap / 2., Math.min(y, b.y), Math.max(y + group.height, b.bottom()), gap)));
                gx.add(new Candidate(b.x - gap - group.width, new Guide(true, b.x - gap / 2., Math.min(y, b.y), Math.max(y + group.height, b.bottom()), gap)));
            }
            if (overlap(x, x + group.width, b.x, b.right())) {
                gy.add(new Candidate(b.bottom() + gap, new Guide(false, b.bottom() + gap / 2., Math.min(x, b.x), Math.max(x + group.width, b.right()), gap)));
                gy.add(new Candidate(b.y - gap - group.height, new Guide(false, b.y - gap / 2., Math.min(x, b.x), Math.max(x + group.width, b.right()), gap)));
            }
        }
        // Only the nearest neighbors in the current row/column can enclose the dragged group.
        // This remains linear even with hundreds of separate item-counter widgets.
        Box left=null,right=null,top=null,bottom=null;
        for(var b:neighbors) {
            if(overlap(y,y+group.height,b.y,b.bottom())) {
                if(b.right()<=x+group.width/2. && (left==null||b.right()>left.right()))left=b;
                if(b.x>=x+group.width/2. && (right==null||b.x<right.x))right=b;
            }
            if(overlap(x,x+group.width,b.x,b.right())) {
                if(b.bottom()<=y+group.height/2. && (top==null||b.bottom()>top.bottom()))top=b;
                if(b.y>=y+group.height/2. && (bottom==null||b.y<bottom.y))bottom=b;
            }
        }
        if(left!=null&&right!=null) {
            double space=right.x-left.right()-group.width;
            if(space>=0)gx.add(new Candidate(left.right()+space/2.,new Guide(true,left.right()+space/4.,y,y+group.height,space/2.)));
        }
        if(top!=null&&bottom!=null) {
            double space=bottom.y-top.bottom()-group.height;
            if(space>=0)gy.add(new Candidate(top.bottom()+space/2.,new Guide(false,top.bottom()+space/4.,x,x+group.width,space/2.)));
        }
        var guides = new ArrayList<Guide>(2);
        var bestX = nearest(gx, x, width - group.width);
        if (bestX != null) { x = bestX.origin; guides.add(bestX.guide); }
        var bestY = nearest(gy, y, height - group.height);
        if (bestY != null) { y = bestY.origin; guides.add(bestY.guide); }
        return new Result(x - group.x, y - group.y, List.copyOf(guides));
    }
    private static void screenCandidates(List<Candidate> out, int size, double ownSize, int otherSize, boolean vertical, int gap) {
        for (double start : new double[]{0, gap, (size - ownSize) / 2., size - gap - ownSize, size - ownSize}) {
            double at = start == (size - ownSize) / 2. ? size / 2. : start >= size / 2. ? start + ownSize : start;
            out.add(new Candidate(start, new Guide(vertical, at, 0, otherSize, -1)));
        }
    }
    private static void align(List<Candidate> out, double start, double size, double ownSize,
                              double from, double to, double ownFrom, double ownTo, boolean vertical) {
        for (double point : new double[]{start, start + size / 2., start + size}) {
            for (double offset : new double[]{0, ownSize / 2., ownSize})
                out.add(new Candidate(point - offset, new Guide(vertical, point, Math.min(from, ownFrom) - 5, Math.max(to, ownTo) + 5, -1)));
        }
    }
    private static Candidate nearest(List<Candidate> candidates, double value, double max) {
        Candidate result = null; double distance = 4.5;
        for (var candidate : candidates) {
            double next = Math.abs(candidate.origin - value);
            if (candidate.origin >= 0 && candidate.origin <= Math.max(0, max) && next < distance) { result = candidate; distance = next; }
        }
        return result;
    }
    private static boolean overlap(double a, double b, double c, double d) { return a < d && c < b; }
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
}
