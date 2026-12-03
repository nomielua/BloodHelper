package ru.bloodhelper.client.modules;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Kill-effect controls include the additional legacy events still present in the server pack. */
public final class KillEffectSoundCatalog {
    public record Entry(String id, String ru, String en) {
        public String event() { return "blooddonate:custom." + id; }
        public List<String> events() {
            return switch (id) {
                case "big_ufo", "mini_ufo" -> List.of(event(), "minecraft:custom.ufo", "minecraft:custom.ufo_laser");
                case "heaven", "hell", "portal", "pacman", "white_arm", "hammer" -> List.of(event(), "minecraft:custom." + id);
                case "ragdoll" -> List.of(event(), "minecraft:custom.body_hit", "minecraft:custom.squish");
                default -> List.of(event());
            };
        }
        public boolean matches(String query) { return (id + " " + ru + " " + en).toLowerCase(Locale.ROOT).contains(query); }
    }
    private static final List<Entry> ENTRIES = List.of(
        new Entry("airship", "Дирижабль", "Airship"),
        new Entry("anvil", "Наковальня", "Anvil"),
        new Entry("apple", "Яблоко", "Apple"),
        new Entry("arrows", "Стрелы", "Arrows"),
        new Entry("bamboo", "Бамбук", "Bamboo"),
        new Entry("banana", "Банан", "Banana"),
        new Entry("bats", "Летучие мыши", "Bats"),
        new Entry("bee", "Пчела", "Bee"),
        new Entry("big_ufo", "Большое НЛО", "Big Ufo"),
        new Entry("bubble_burst", "Лопнувший пузырь", "Bubble Burst"),
        new Entry("butterfly", "Бабочка", "Butterfly"),
        new Entry("candy", "Конфеты", "Candy"),
        new Entry("chili", "Перец чили", "Chili"),
        new Entry("clouds", "Облака", "Clouds"),
        new Entry("copper_chains", "Медные цепи", "Copper Chains"),
        new Entry("copper_gears", "Медные шестерёнки", "Copper Gears"),
        new Entry("copper_golem", "Медный голем", "Copper Golem"),
        new Entry("dripstone", "Капельник", "Dripstone"),
        new Entry("egg", "Яйцо", "Egg"),
        new Entry("enderman", "Эндермен", "Enderman"),
        new Entry("flat_ground_trap", "Ловушка в полу", "Flat Ground Trap"),
        new Entry("flowers", "Цветы", "Flowers"),
        new Entry("gravestone", "Надгробие", "Gravestone"),
        new Entry("grim_reaper", "Жнец", "Grim Reaper"),
        new Entry("hammer", "Молот", "Hammer"),
        new Entry("hearts", "Сердца", "Hearts"),
        new Entry("heaven", "Рай", "Heaven"),
        new Entry("hell", "Ад", "Hell"),
        new Entry("ice_spikes", "Ледяные шипы", "Ice Spikes"),
        new Entry("imposter", "Импостер", "Imposter"),
        new Entry("katana", "Катана", "Katana"),
        new Entry("lightning", "Молния", "Lightning"),
        new Entry("mini_ufo", "Маленькое НЛО", "Mini Ufo"),
        new Entry("mini_warden", "Маленький варден", "Mini Warden"),
        new Entry("orbital_strike", "Орбитальный удар", "Orbital Strike"),
        new Entry("pacman", "Пакман", "Pacman"),
        new Entry("paper", "Бумага", "Paper"),
        new Entry("phoenix", "Феникс", "Phoenix"),
        new Entry("pig", "Свинья", "Pig"),
        new Entry("piston", "Поршень", "Piston"),
        new Entry("plantfood_feasting", "Плотоядное растение", "Plantfood Feasting"),
        new Entry("portal", "Портал", "Portal"),
        new Entry("rabbit", "Кролик", "Rabbit"),
        new Entry("ragdoll", "Тряпичная кукла", "Ragdoll"),
        new Entry("red_bomb", "Красная бомба", "Red Bomb"),
        new Entry("robot_terminator", "Терминатор", "Robot Terminator"),
        new Entry("sakura", "Сакура", "Sakura"),
        new Entry("scarecrow", "Пугало", "Scarecrow"),
        new Entry("sculk", "Скалк", "Sculk"),
        new Entry("shadow_merge", "Слияние с тенью", "Shadow Merge"),
        new Entry("snowman", "Снеговик", "Snowman"),
        new Entry("star", "Звезда", "Star"),
        new Entry("sun", "Солнце", "Sun"),
        new Entry("tentacle_grasp", "Хватка щупалец", "Tentacle Grasp"),
        new Entry("time_warp", "Искажение времени", "Time Warp"),
        new Entry("tiny_copper_golem", "Маленький медный голем", "Tiny Copper Golem"),
        new Entry("tornado", "Торнадо", "Tornado"),
        new Entry("train", "Поезд", "Train"),
        new Entry("trapdoor", "Люк", "Trapdoor"),
        new Entry("vines", "Лианы", "Vines"),
        new Entry("warp_into_unknown", "Переход в неизвестность", "Warp Into Unknown"),
        new Entry("wave", "Волна", "Wave"),
        new Entry("white_arm", "Белая рука", "White Arm"));
    private static final Set<String> IDS = ENTRIES.stream().map(Entry::id).collect(Collectors.toUnmodifiableSet());
    private static final String SEARCH = ENTRIES.stream().map(e -> e.ru() + " " + e.en()).collect(Collectors.joining(" ")).toLowerCase(Locale.ROOT);
    private KillEffectSoundCatalog() {}
    public static List<Entry> entries() { return ENTRIES; }
    public static boolean contains(String id) { return id != null && IDS.contains(id); }
    public static String searchTerms() { return SEARCH; }
}
