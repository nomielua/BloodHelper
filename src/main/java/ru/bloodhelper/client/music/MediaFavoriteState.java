package ru.bloodhelper.client.music;

import java.util.Set;

/** An observed player state, never an optimistic response to a mouse click. */
public record MediaFavoriteState(String provider, boolean available, boolean saved,
                                 long requestId, boolean accepted, String status) {
    private static final Set<String> PROVIDERS = Set.of("spotify", "yandex", "soundcloud", "local");
    private static final Set<String> STATUSES = Set.of("unsupported", "unavailable", "ready", "saved",
            "pending", "not_confirmed");

    public MediaFavoriteState {
        provider = PROVIDERS.contains(provider == null ? "" : provider) ? provider : "";
        status = STATUSES.contains(status == null ? "" : status) ? status : "unavailable";
        available = available && !provider.isEmpty() && !status.equals("unsupported");
        saved = saved && available;
        requestId = Math.max(0, requestId);
        accepted = accepted && requestId > 0 && saved;
    }

    public static MediaFavoriteState unavailable() {
        return new MediaFavoriteState("", false, false, 0, false, "unavailable");
    }

    public boolean canAdd() { return available && !saved && (status.equals("ready") || status.equals("not_confirmed")); }
}
