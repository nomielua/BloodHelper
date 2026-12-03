package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Custom and shared ability sounds; overlapping controls use the lower gain, never the last entry. */
public final class LegendarySoundCatalog {
    public record Entry(String id, String abilityRu, String abilityEn, String noteRu, String noteEn, List<String> events) {
        public Entry { events = List.copyOf(events); }
    }
    public record Weapon(String id, String ru, String en, List<Entry> entries) {
        public Weapon { entries = List.copyOf(entries); }
        public boolean matches(String query) {
            if (query.isBlank()) return false;
            if ((ru + " " + en).toLowerCase(Locale.ROOT).contains(query)) return true;
            return entries.stream().anyMatch(e -> (e.abilityRu + " " + e.abilityEn).toLowerCase(Locale.ROOT).contains(query));
        }
    }
    private static Entry entry(String id, String ru, String en, String noteRu, String noteEn, String event) {
        return new Entry(id, ru, en, noteRu, noteEn, List.of(event));
    }
    private static Entry shared(String id, String ru, String en, String... events) {
        return new Entry(id, ru, en, "Общий звук Minecraft: тише и вне способности",
                "Shared Minecraft sound: also quieter outside this ability", List.of(events));
    }
    private static final List<Weapon> WEAPONS = List.of(
        new Weapon("gamble", "Лудо-меч", "Gamble Sword", List.of(
            entry("gamble.jackpot_start", "Джекпот: начало", "Jackpot: start", "Звук начала джекпота", "Jackpot activation sound", "bloodstone:gamble_sword.gamble_sword2"),
            entry("gamble.jackpot_loop1", "Джекпот: музыка 1", "Jackpot: music 1", "Первый вариант музыки джекпота", "First jackpot music variant", "bloodstone:gamble_sword.gamble_sword3"),
            entry("gamble.jackpot_loop2", "Джекпот: музыка 2", "Jackpot: music 2", "Второй вариант музыки джекпота", "Second jackpot music variant", "bloodstone:gamble_sword.gamble_sword4"))),
        new Weapon("laser", "Лазер", "Laser", List.of(
            entry("laser.start", "Луч: начало", "Beam: start", "Включение луча", "Beam activation", "bloodstone:laser.laser_start"),
            entry("laser.loop1", "Луч: звук 1", "Beam: sound 1", "Первый вариант звука луча", "First beam sound variant", "bloodstone:laser.laser1"),
            entry("laser.loop2", "Луч: звук 2", "Beam: sound 2", "Второй вариант звука луча", "Second beam sound variant", "bloodstone:laser.laser2"),
            entry("laser.finish", "Луч: окончание", "Beam: end", "Выключение луча", "Beam deactivation", "bloodstone:laser.laser_finish"))),
        new Weapon("bloodsword", "Кровавый меч", "Blood Sword", List.of(
            entry("bloodsword.transition", "Смена и окончание форм", "Form change / end", "Общий звук трёх стадий формы", "Shared by three form transitions", "bloodstone:bloodsword.transition"))),
        new Weapon("glove", "Перчатка стойкости", "Resilience Glove", List.of(
            entry("glove.hit", "Удар перчаткой", "Glove hit", "Звук удара", "Impact sound", "bloodstone:glove.hit"),
            shared("glove.totem_break", "Разрушение / извлечение тотема", "Totem break / removal", "minecraft:block.respawn_anchor.deplete"),
            shared("glove.totem_insert", "Установка тотема", "Totem insertion", "minecraft:block.beacon.power_select"))),
        new Weapon("railgun", "Рельсатрон", "Railgun", List.of(
            entry("railgun.shot", "Выстрел", "Shot", "Звук выстрела рельсатрона", "Railgun firing sound", "bloodstone:rail_gun.shot"),
            entry("railgun.headshot", "Попадание в голову", "Headshot", "Звуковое подтверждение попадания", "Headshot sound feedback", "bloodstone:rail_gun.headshot"),
            shared("railgun.reload", "Перезарядка: наковальня", "Reload: anvil", "minecraft:block.anvil.land", "minecraft:block.anvil_land"))),
        new Weapon("unicorn", "Рог Единорога", "Unicorn Horn", List.of(
            entry("unicorn.presence", "Присутствие единорога", "Unicorn presence", "Звук присутствия", "Presence sound", "bloodstone:unicorn_horn.presence"),
            shared("unicorn.summon", "Призыв единорога", "Unicorn summon", "minecraft:entity.horse.angry"))),
        new Weapon("sculk", "Скалковый арбалет", "Sculk Crossbow", List.of(
            shared("sculk.sonic", "Звуковой удар и заряд", "Sonic boom and charge", "minecraft:entity.warden.sonic_boom", "minecraft:entity.warden.sonic_charge"),
            shared("sculk.infection", "Скалк: крик и распространение", "Sculk: shriek and spread", "minecraft:block.sculk_shrieker.shriek", "minecraft:block.sculk_catalyst.bloom", "minecraft:block.sculk.spread"),
            shared("sculk.crossbow", "Зарядка и выстрел арбалета", "Crossbow loading and firing", "minecraft:item.crossbow.shoot", "minecraft:item.crossbow.loading_start", "minecraft:item.crossbow.loading_middle", "minecraft:item.crossbow.loading_end", "minecraft:item.crossbow.quick_charge_1", "minecraft:item.crossbow.quick_charge_2", "minecraft:item.crossbow.quick_charge_3"))),
        new Weapon("cloud", "Небесный меч", "Cloud Sword", List.of(
            shared("cloud.activation", "Включение", "Activation", "minecraft:block.beacon.activate"),
            shared("cloud.deactivation", "Отключение", "Deactivation", "minecraft:block.beacon.deactivate"),
            shared("cloud.trail", "Снежный след", "Snow trail", "minecraft:block.snow.place"),
            shared("cloud.overheat", "Перегрев", "Overheat", "minecraft:entity.blaze.hurt"))),
        new Weapon("spider", "Паучий Клинок", "Spider Blade", List.of(
            shared("spider.ability", "Способность", "Ability", "minecraft:entity.spider.death"))),
        new Weapon("light_mace", "Лёгкая Булава", "Light Mace", List.of(
            shared("light_mace.burst", "Порыв ветра", "Wind burst", "minecraft:entity.wind_charge.wind_burst"))),
        new Weapon("orbital", "Орбитальная Пушка", "Orbital Cannon", List.of(
            entry("orbital.nuclear", "Ядерный взрыв", "Nuclear explosion", "Звук ядерного взрыва из серверного пака", "Server-pack nuclear explosion", "minecraft:custom.nuclear_explosion"),
            entry("orbital.radiation", "Радиация", "Radiation", "Звук радиации из серверного пака", "Server-pack radiation sound", "minecraft:custom.radiation"))),
        new Weapon("mirror", "Зеркальный Меч", "Mirror Sword", List.of(
            shared("mirror.activation", "Способность", "Ability", "minecraft:block.beacon.activate"))),
        new Weapon("death_scythe", "Коса Смерти", "Death Scythe", List.of(
            shared("death_scythe.ability", "Способность", "Ability", "minecraft:entity.wither.hurt", "minecraft:entity_wither_hurt")))
    );
    private static final List<Entry> ENTRIES;
    private static final Map<String, String> EVENT_TO_ABILITY;
    private static final String SEARCH_TERMS;
    static {
        List<Entry> entries = new ArrayList<>();
        Map<String, String> events = new LinkedHashMap<>();
        StringBuilder search = new StringBuilder();
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Weapon weapon : WEAPONS) {
            search.append(weapon.ru).append(' ').append(weapon.en).append(' ');
            for (Entry entry : weapon.entries) {
                if (!ids.add(entry.id)) throw new IllegalStateException("Duplicate ability " + entry.id);
                entries.add(entry);
                search.append(entry.abilityRu).append(' ').append(entry.abilityEn).append(' ');
                for (String event : entry.events) {
                    // Shared vanilla events can belong to several abilities. The gain builder merges them.
                    events.putIfAbsent(event, entry.id);
                }
            }
        }
        ENTRIES = List.copyOf(entries);
        EVENT_TO_ABILITY = Map.copyOf(events);
        SEARCH_TERMS = search.toString().toLowerCase(Locale.ROOT);
    }
    private LegendarySoundCatalog() {}
    public static List<Weapon> weapons() { return WEAPONS; }
    public static List<Entry> entries() { return ENTRIES; }
    public static Map<String, String> eventToAbility() { return EVENT_TO_ABILITY; }
    public static String searchTerms() { return SEARCH_TERMS; }
}
