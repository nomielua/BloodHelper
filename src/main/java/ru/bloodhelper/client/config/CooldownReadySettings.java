package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Selection uses real server cooldown group IDs, independent of the currently held item. */
public final class CooldownReadySettings {
    public static final int MAX_GROUPS = 128;
    public boolean enabled = false;
    public boolean notify = true;
    public boolean sound = true;
    public double volume = .18;
    public boolean onlySelected = false;
    public int minimumSeconds = 1;
    public List<String> selectedGroups = new ArrayList<>();

    public void sanitize() {
        minimumSeconds = Math.clamp(minimumSeconds, 0, 60);
        volume = Double.isFinite(volume) ? Math.clamp(volume, 0, 1) : .18;
        var clean = new LinkedHashSet<String>();
        if (selectedGroups != null) for (String group : selectedGroups) {
            if (validGroup(group)) clean.add(group);
            if (clean.size() == MAX_GROUPS) break;
        }
        selectedGroups = new ArrayList<>(clean);
    }

    public static boolean validGroup(String value) {
        return value != null && value.length() <= 256 && value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }

    public boolean accepts(String group, String pvpGroup) {
        return validGroup(group) && !group.equals(pvpGroup)
                && (!onlySelected || selectedGroups != null && selectedGroups.contains(group));
    }
}
