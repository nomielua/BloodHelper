package ru.bloodhelper.client.assistant;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** One visible requirements notice per activation; downloading still needs explicit confirmation. */
public final class AssistantNotice {
    private static final SystemToast.SystemToastId ID = new SystemToast.SystemToastId(14000);
    private static boolean active, pending;
    private AssistantNotice() { }
    public static void tick(Minecraft client, boolean enabled, boolean russian) {
        if (!enabled) { active = false; pending = false; return; }
        if (!active) { active = true; pending = true; }
        var state = AssistantService.get().snapshot();
        if (!pending || state.stage() == AssistantService.Stage.CHECKING) return;
        pending = false;
        String body;
        if (state.stage() == AssistantService.Stage.UNSUPPORTED)
            body = russian ? "Локальный ИИ доступен в Windows x64 и Linux x64. Встроенный справочник работает без модели."
                    : "Local AI requires Windows x64 or Linux x64. Built-in help works without the model.";
        else {
            body = state.installed() ? (russian ? "Модель установлена. " : "Model installed. ")
                    : (russian ? "Для работы скачай модель через «Установить ИИ» в панели. " : "Download the model with Install AI in the panel. ");
            body += AssistantAssets.requirements(russian);
            body += russian ? " Закрытие меню не прерывает загрузку. Модель остаётся в ОЗУ до выключения модуля."
                    : " Closing the menu keeps downloads running. The model stays in RAM until you disable the module.";
        }
        SystemToast.forceHide(client.getToastManager(), ID);
        client.getToastManager().addToast(SystemToast.multiline(client, ID,
                Component.literal(russian ? "ИИ-помощник BloodHelper" : "BloodHelper AI assistant"), Component.literal(body)));
    }
}
