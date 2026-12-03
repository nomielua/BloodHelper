package ru.bloodhelper.client.modules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Exact Bloodstone weapon families from the resource pack and server translation keys. */
public final class LegendaryItemCatalog {
    public record Weapon(String id, String ru, String en) { }
    private static final List<Weapon> WEAPONS = List.of(
        new Weapon("netherite_shield", "Незеритовый щит", "Netherite Shield"),
        new Weapon("artemis_bow", "Лук Артемиды", "Artemis Bow"),
        new Weapon("bloodsword", "Кровавое оружие", "Blood Weapon"),
        new Weapon("cloud_sword", "Небесный меч", "Cloud Sword"),
        new Weapon("death_scythe", "Коса Смерти", "Death Scythe"),
        new Weapon("dragon_katana", "Катана Дракона", "Dragon Katana"),
        new Weapon("emerald_blade", "Изумрудный клинок", "Emerald Blade"),
        new Weapon("excalibur", "Экскалибур", "Excalibur"),
        new Weapon("frost_sword", "Морозный меч", "Frost Sword"),
        new Weapon("gamble_sword", "Лудо-меч", "Gamble Sword"),
        new Weapon("glove", "Перчатка стойкости", "Gauntlet of Fortitude"),
        new Weapon("hypnosis_staff", "Жезл Гипноза", "Hypnosis Staff"),
        new Weapon("judge_sword", "Судный меч", "Judge Sword"),
        new Weapon("laser", "Лазер", "Laser"),
        new Weapon("lite_mace", "Лёгкая булава", "Light Mace"),
        new Weapon("midas_sword", "Меч Мидаса", "Midas Sword"),
        new Weapon("mirror_blade", "Зеркальный меч", "Mirror Blade"),
        new Weapon("mjolnir", "Мьёльнир", "Mjolnir"),
        new Weapon("orbital_nuke", "Орбитальная пушка", "Orbital Cannon"),
        new Weapon("poseidon_trident", "Трезубец Посейдона", "Poseidon Trident"),
        new Weapon("rail_gun", "Рельсатрон", "Railgun"),
        new Weapon("ravager_horn", "Рог Разорителя", "Ravager Horn"),
        new Weapon("reaper_scythe", "Коса Жнеца", "Reaper Scythe"),
        new Weapon("sculk_crossbow", "Скалковый арбалет", "Sculk Crossbow"),
        new Weapon("shadow_blade", "Теневой клинок", "Shadow Blade"),
        new Weapon("shrink_ray", "Уменьшитель", "Shrink Ray"),
        new Weapon("spider_sword", "Паучий клинок", "Spider Blade"),
        new Weapon("sword_of_nature", "Меч жизни", "Sword of Life"),
        new Weapon("time_bow", "Лук Времени", "Time Bow"),
        new Weapon("unicorn_horn", "Рог Единорога", "Unicorn Horn"),
        new Weapon("villager_staff", "Посох Жителя", "Villager Staff")
    );
    private static final Map<String, String> ALIASES = new LinkedHashMap<>();
    static {
        for (var weapon : WEAPONS) ALIASES.put(normalize(weapon.id()), weapon.id());
        aliases("bloodsword", "blood_sword", "blood_mace", "blood_harpoon", "blood_clot");
        aliases("lite_mace", "light_mace", "lyogkayabulava");
        aliases("glove", "gauntlet_of_fortitude", "endurance_glove");
        aliases("orbital_nuke", "orbital_cannon");
        aliases("rail_gun", "railgun", "relsatron");
        aliases("spider_sword", "spider_blade");
        aliases("sword_of_nature", "sword_of_life");
        aliases("emerald_blade", "emerald_sword");
        aliases("excalibur", "excalibur_sword");
        aliases("villager_staff", "villager_wand");
    }
    private LegendaryItemCatalog() { }
    private static void aliases(String id, String... values) {
        for (String value : values) ALIASES.put(normalize(value), id);
    }
    private static String normalize(String value) { return value.toLowerCase(Locale.ROOT).replace("_", ""); }
    public static List<Weapon> weapons() { return WEAPONS; }
    public static String type(String value) {
        return value == null || value.length() > 80 ? null : ALIASES.get(normalize(value));
    }
    public static boolean contains(String id) { return id != null && WEAPONS.stream().anyMatch(w -> w.id().equals(id)); }
    public static String model(String value) {
        if (value == null || value.length() > 256) return null;
        String tail;
        if (value.startsWith("bloodstone:tools/")) tail = value.substring("bloodstone:tools/".length());
        else if (value.startsWith("bloodstone:item/tools/")) tail = value.substring("bloodstone:item/tools/".length());
        else return null;
        int slash = tail.indexOf('/');
        if (slash < 1) return null;
        // The death skin of the reaper scythe is a distinct legendary weapon.
        if (tail.startsWith("reaper_scythe/death/")) return "death_scythe";
        return type(tail.substring(0, slash));
    }
    public static String translation(String key) {
        if (key == null || !key.endsWith(".name")) return null;
        String tail;
        if (key.startsWith("bloodstone.legendary.")) tail = key.substring("bloodstone.legendary.".length());
        else if (key.startsWith("legendary.")) tail = key.substring("legendary.".length());
        else if (key.startsWith("bloodstone.uwlegendary.item.")) tail = key.substring("bloodstone.uwlegendary.item.".length());
        else return null;
        if (tail.startsWith("uwlegendary.bloodsword.")) return "bloodsword";
        tail = tail.substring(0, tail.length() - ".name".length());
        return type(tail.substring(tail.lastIndexOf('.') + 1));
    }
}
