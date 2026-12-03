package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Local navigation state; deliberately separate from portable gameplay settings. */
public final class MenuState {
    public String page = "VISUALS", query = "";
    public List<String> expanded = new ArrayList<>(), advanced = new ArrayList<>();
    public double scroll, profileScroll;
    public void sanitize() {
        if (page == null || !Set.of("VISUALS", "STAFF", "APPEARANCE", "PROFILES", "ABOUT").contains(page)) page = "VISUALS";
        if (query == null) query = "";
        query = query.replaceAll("[\\p{Cntrl}]", "");
        if (query.length() > 80) query = query.substring(0, 80);
        expanded = clean(expanded); advanced = clean(advanced);
        scroll = finiteScroll(scroll); profileScroll = finiteScroll(profileScroll);
    }
    public MenuState copy() {
        MenuState result = new MenuState();
        result.page = page; result.query = query; result.scroll = scroll; result.profileScroll = profileScroll;
        result.expanded = expanded == null ? null : new ArrayList<>(expanded);
        result.advanced = advanced == null ? null : new ArrayList<>(advanced);
        result.sanitize(); return result;
    }
    private static List<String> clean(List<String> ids) {
        return ids == null ? new ArrayList<>() : new ArrayList<>(ids.stream().filter(Objects::nonNull)
                .filter(id -> id.matches("[A-Za-z0-9_.:-]{1,100}")).distinct().limit(128).toList());
    }
    private static double finiteScroll(double value) { return Double.isFinite(value) ? Math.clamp(value, 0, 100_000) : 0; }
}
