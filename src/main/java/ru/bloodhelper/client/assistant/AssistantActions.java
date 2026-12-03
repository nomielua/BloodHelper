package ru.bloodhelper.client.assistant;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import ru.bloodhelper.client.policy.ModulePolicy;

/** Only explicit user commands enter this dispatcher. Generated replies are never executable. */
public final class AssistantActions {
    public enum Kind { ENABLE, DISABLE, OPEN }
    public record Request(Kind kind, String target) {}
    public record Intent(boolean command, Request request, List<AssistantKnowledge.Entry> related) {}
    public record Result(boolean success, String text) {}
    public interface Controls {
        boolean allowed(String id);
        boolean enabled(String id);
        void setEnabled(String id, boolean value);
        boolean open(String id);
    }
    private static final Pattern ENABLE = words("включи|включить|активируй|enable|turn on|switch on");
    private static final Pattern DISABLE = words("выключи|выключить|отключи|отключить|disable|turn off|switch off");
    private static final Pattern OPEN = words("открой|открыть|покажи|open|show");
    private static final Set<String> SCREENS = Set.of("_menu", "_hud", "_themes", "_profiles", "_about");
    private AssistantActions() {}
    private static Pattern words(String value) { return Pattern.compile("(?U)\\b(?:" + value + ")\\b"); }

    public static Intent parse(String text, List<AssistantKnowledge.Entry> previous) {
        String q = text.toLowerCase(Locale.ROOT).replace('ё', 'е');
        if (words("как|почему|зачем|если|нельзя|не|пишет|сказал|скажи|попросил|просил|напиши|объясни|расскажи|пример|цитата|write|explain|example|asked|told|how|why|if|not|don't|says|said|quote").matcher(q).find()
                || q.indexOf('"') >= 0 || q.indexOf('«') >= 0 || q.indexOf('`') >= 0)
            return new Intent(false, null, List.of());
        boolean on = ENABLE.matcher(q).find(), off = DISABLE.matcher(q).find(), open = OPEN.matcher(q).find();
        int verbs = (on ? 1 : 0) + (off ? 1 : 0) + (open ? 1 : 0);
        if (verbs == 0) return new Intent(false, null, List.of());
        List<AssistantKnowledge.Entry> entries = AssistantKnowledge.candidates(q, true);
        if (entries.isEmpty() && previous.size() == 1 && words("его|это|ее|it|that").matcher(q).find()) entries = previous;
        if (verbs != 1 || entries.size() != 1) return new Intent(true, null, entries.stream().limit(2).toList());
        String id = entries.getFirst().target();
        Kind kind = on ? Kind.ENABLE : off ? Kind.DISABLE : Kind.OPEN;
        if (!ModulePolicy.MODULES.contains(id) && !(kind == Kind.OPEN && SCREENS.contains(id)))
            return new Intent(true, null, entries);
        return new Intent(true, new Request(kind, id), entries);
    }

    public static Result execute(Request request, Controls controls, boolean ru) {
        if (request == null || request.kind() == null || request.target() == null || !(ModulePolicy.MODULES.contains(request.target())
                || request.kind() == Kind.OPEN && SCREENS.contains(request.target())))
            return new Result(false, ru ? "Назови один модуль и действие: включить, выключить или открыть настройки."
                    : "Name one module and an action: enable, disable or open settings.");
        String name = AssistantKnowledge.entries().stream().filter(e -> e.id().equals(request.target()))
                .findFirst().map(e -> AssistantKnowledge.title(e, ru)).orElse(request.target());
        if (request.kind() == Kind.OPEN) {
            boolean opened = controls.open(request.target());
            return new Result(opened, opened ? (ru ? "Открыл настройки: " : "Opened settings: ") + name
                    : (ru ? "Не удалось открыть настройки: " : "Could not open settings: ") + name);
        }
        boolean desired = request.kind() == Kind.ENABLE;
        if (desired && !controls.allowed(request.target()))
            return new Result(false, ru ? name + " сейчас запрещён правилами клиента или Safe Mode. Включить его не удалось."
                    : name + " is currently blocked by client policy or Safe Mode. It was not enabled.");
        if (controls.enabled(request.target()) != desired) controls.setEnabled(request.target(), desired);
        boolean changed = controls.enabled(request.target()) == desired;
        return new Result(changed, changed ? (ru ? desired ? "Включил: " : "Выключил: " : desired ? "Enabled: " : "Disabled: ") + name
                : (ru ? "Не удалось изменить настройку: " : "Could not change the setting: ") + name);
    }
}
