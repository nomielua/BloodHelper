package ru.bloodhelper.client.config;

/** Local, third-person cosmetics. Never changes a player's physical dimensions. */
public final class SkinsSettings {
    public boolean enabled = false;
    public String character = "RUDY";
    public boolean heldItems = true;
    public boolean share = true;
    public boolean showOthers = true;

    public void sanitize() {
        if (character == null || !java.util.Set.of("RUDY", "VERITI", "JENNY", "MIMI_TYPH").contains(character) && !character.matches("CUSTOM_[a-f0-9]{64}"))
            character = "RUDY";
    }
}
