package ru.bloodhelper.client.config;

/** Four explicit, local shortcuts. Nothing is sent until its wheel sector is clicked. */
public final class QuickCommandsSettings {
    public static final int SLOT_COUNT = 4;
    public boolean enabled = false;
    public int slotsVersion;
    public Slot[] slots = emptySlots();

    public static final class Slot {
        public String label = "";
        public String value = "";
        public Slot() {}
        public Slot(String label, String value) { this.label = label; this.value = value; }
    }

    private static Slot[] emptySlots() {
        return new Slot[]{new Slot(), new Slot(), new Slot(), new Slot()};
    }

    public void sanitize() {
        Slot[] normalized = emptySlots();
        if (slots != null) for (int i = 0; i < Math.min(SLOT_COUNT, slots.length); i++) {
            if (slots[i] != null) {
                String label = clean(slots[i].label, 28);
                String value = clean(slots[i].value, 256);
                // Recover actions entered into the first (label) column of the old editor once.
                if (slotsVersion < 1 && value.isEmpty() && !label.isEmpty()) value = label;
                normalized[i] = new Slot(label, value);
            }
        }
        slots = normalized;
        slotsVersion = 1;
    }

    /** A single valid chat line, bounded in UTF-16 units as required by Minecraft. */
    public static String clean(String value, int maximum) {
        if (value == null || maximum <= 0) return "";
        StringBuilder result = new StringBuilder(Math.min(maximum, value.length()));
        for (int offset = 0; offset < value.length();) {
            int cp = value.codePointAt(offset);
            offset += Character.charCount(cp);
            if (cp == 0xA7 || cp >= 0xD800 && cp <= 0xDFFF) continue;
            if (Character.isISOControl(cp) || Character.getType(cp) == Character.LINE_SEPARATOR
                    || Character.getType(cp) == Character.PARAGRAPH_SEPARATOR) cp = ' ';
            if (result.length() + Character.charCount(cp) > maximum) break;
            result.appendCodePoint(cp);
        }
        return result.toString().strip();
    }
}
