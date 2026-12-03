package ru.bloodhelper.client.modules;

import java.util.Set;

/** Corrects the command name, never player names, arguments or chat text. */
public final class CommandLayout {
    private static final String RU = "ёйцукенгшщзхъфывапролджэячсмитьбю";
    private static final String EN = "`qwertyuiop[]asdfghjkl;'zxcvbnm,.";
    private CommandLayout() {}

    public static String correct(String message, Set<String> knownCommands) {
        if (message == null || message.length() < 2) return message;
        char prefix = message.charAt(0);
        if (prefix != '/' && prefix != '.') return message;
        int end = 1;
        while (end < message.length() && !Character.isWhitespace(message.charAt(end))) end++;
        String command = message.substring(1, end);
        if (knownCommands.contains(command)) return message;
        StringBuilder converted = new StringBuilder(command.length());
        boolean changed = false;
        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);
            int index = RU.indexOf(Character.toLowerCase(c));
            if (index >= 0) {
                char mapped = EN.charAt(index);
                converted.append(Character.isUpperCase(c) ? Character.toUpperCase(mapped) : mapped);
                changed = true;
            } else converted.append(c);
        }
        String result = converted.toString();
        if (!changed || !result.matches("[A-Za-z0-9_:-]+")) return message;
        // A dot can be ordinary prose. Only treat it as a misplaced slash for known commands.
        if (prefix == '.' && !knownCommands.contains(result)) return message;
        return "/" + result + message.substring(end);
    }
}
