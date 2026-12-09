package ru.bloodhelper.client.modules;

import net.minecraft.world.scores.Team;

/** Visibility rules kept separate from Lunar's renderer and its distance override. */
public final class LunarNameVisibility {
    private LunarNameVisibility() {}

    public static boolean inRange(double distanceSquared, boolean discrete, boolean extended) {
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0) return false;
        // Crouching keeps vanilla's shorter range even with extended ordinary names.
        return discrete ? distanceSquared < 32 * 32 : extended || distanceSquared < 64 * 64;
    }

    public static boolean teamAllows(Team.Visibility visibility, boolean viewerHasTeam, boolean allied,
                                     boolean visibleToViewer, boolean friendlyInvisibles) {
        return switch (visibility) {
            case ALWAYS -> visibleToViewer;
            case NEVER -> false;
            case HIDE_FOR_OTHER_TEAMS -> !viewerHasTeam ? visibleToViewer
                    : allied && (visibleToViewer || friendlyInvisibles);
            case HIDE_FOR_OWN_TEAM -> visibleToViewer && (!viewerHasTeam || !allied);
        };
    }
}
