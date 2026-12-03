package ru.bloodhelper.client.gui;

/** Sections of the existing module list, not separate navigation pages. */
public enum ModuleCategory {
    STAFF("Стафф", "Staff", "shield"),
    COMBAT("Бой", "Combat", "swords"),
    VISUALS("Визуал", "Visuals", "palette"),
    UTILITIES("Утилиты", "Utilities", "modules"),
    CHAT("Чат", "Chat", "chat"),
    MUSIC("Музыка", "Music", "music");

    private final String russian, english, icon;
    ModuleCategory(String russian, String english, String icon) {
        this.russian = russian; this.english = english; this.icon = icon;
    }
    public String title(boolean ru) { return ru ? russian : english; }
    public String icon() { return icon; }
    public static ModuleCategory forModule(String id) {
        return switch (id) {
            case "sanctions", "staffRulebook", "staffChat", "staffChecks", "staffJournal", "staffShift", "playerReminders", "playerReturns", "observationHistory", "staffStatus", "spectatorTimer", "staffStats", "chatViolations", "nicknameCopy" -> STAFF;
            case "sizeTimer", "combatHud", "pvp", "cooldowns", "armor", "itemCounter", "effects", "opponentCooldowns",
                    "reachDisplay", "comboCounter", "saturation", "otherTiers", "cooldownReady", "deathRecap", "dropGuard", "abilityGuide" -> COMBAT;
            case "hotbarMarkers", "hotbarKeys", "totemAnimation", "scoreboardControl", "healthDisplay", "titlesControl", "actionbarControl", "timeChanger", "weatherChanger", "fullBright", "ambience", "crosshair", "skins", "hitboxes", "freeLook", "aspectRatio", "motionBlur", "betterNameVisibility", "legendaryVisuals", "watermark", "resourcePack", "zoom", "legendarySize" -> VISUALS;
            case "heads", "chatCalculator", "commandLayout", "chatTools", "chatMentions", "chatDrafts", "coordinateLinks", "quickCommands" -> CHAT;
            case "music", "musicDucking", "legendarySounds" -> MUSIC;
            default -> UTILITIES;
        };
    }
}
