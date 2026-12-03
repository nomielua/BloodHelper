package ru.bloodhelper.client.modules;

import java.util.HashSet;
import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;

public final class CommandLayoutModule {
    private CommandLayoutModule() {}
    public static String correct(String message) {
        if (!BloodHelperClient.config().commandLayout || !BloodHelperClient.config().serverAllowsModule("commandLayout")) return message;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return message;
        var known = new HashSet<String>();
        for (var command : connection.getCommands().getRoot().getChildren()) known.add(command.getName());
        return CommandLayout.correct(message, known);
    }
}
