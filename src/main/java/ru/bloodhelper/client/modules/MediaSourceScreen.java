package ru.bloodhelper.client.modules;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.hud.MusicWidget;
import ru.bloodhelper.client.music.MediaSources;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** A chooser shared by the Island and its module settings. Opening it never starts playback. */
public final class MediaSourceScreen extends ModuleDetailScreen {
    public MediaSourceScreen(Screen parent) { super(parent, tr("Музыкальное приложение", "Music application")); }
    @Override protected int preferredPanelHeight() { return 330; }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Музыкальное приложение", "Music application"), mx, my);
        var service = BloodHelperClient.media();
        var catalog = service.sources();
        String selected = BloodHelperClient.config().music.preferredSource;
        String description = selected.isEmpty() ? tr("Авто — активный системный плеер", "Auto — active system player")
                : tr("Закреплён: ", "Pinned: ") + MediaSources.labelFor(selected);
        text(g, CustomFont.regular().ellipsize(description, 11, panelWidth - 28), left + 14, bodyTop, TEXT);
        int listTop = bodyTop + 26;
        int savedTop = bodyTop; bodyTop = listTop;
        scrollbar(g, 36 * (catalog.apps().size() + 1));
        g.enableScissor(left + 8, bodyTop, left + panelWidth - 8, bodyBottom);
        int y = bodyTop - scroll;
        sourceRow(g, "", tr("Авто", "Auto"), tr("Следовать за активным приложением", "Follow the active application"), y, selected, mx, my);
        y += 36;
        for (var source : catalog.apps()) {
            String label = ru.bloodhelper.client.music.LocalMusicController.SOURCE.equals(source.id()) ? tr("Моя музыка", "My music") : source.label();
            long duplicates = catalog.apps().stream().filter(other -> other.label().equals(source.label())).count();
            if (duplicates > 1) label += " · " + (catalog.apps().indexOf(source) + 1);
            sourceRow(g, source.id(), label, source.playing() ? tr("Играет", "Playing") : tr("На паузе", "Paused"), y, selected, mx, my);
            y += 36;
        }
        g.disableScissor(); bodyTop = savedTop;
        String hint = !service.isSupported() ? tr("Выбор приложений доступен в Windows и Linux", "Application selection requires Windows or Linux")
                : !selected.isEmpty() && catalog.apps().stream().noneMatch(app -> app.id().equals(selected))
                    ? tr("Ожидаем выбранный плеер. Запусти в нём трек.", "Waiting for the pinned player. Start a track in it.")
                    : tr("Нет нужного плеера? Открой его и запусти трек.", "Missing a player? Open it and start a track.");
        footer(g, hint);
    }
    private void sourceRow(GuiGraphicsExtractor g, String id, String label, String detail, int y, String selected, int mx, int my) {
        // Fully visible rows alone receive hitboxes; the footer/header never activate clipped buttons.
        if (y < bodyTop || y + 30 > bodyBottom) return;
        button(g, left + 14, y, panelWidth - 28,
                (id.equals(selected) ? "✓  " : "") + label + "  ·  " + detail, mx, my, () -> choose(id));
    }
    private void choose(String id) {
        BloodHelperClient.config().music.preferredSource = MediaSources.cleanId(id);
        ConfigStore.requestSave();
        BloodHelperClient.media().setPreferredSource(id);
        MusicWidget.resetMotion();
        if (ru.bloodhelper.client.music.LocalMusicController.SOURCE.equals(id)) minecraft.gui.setScreen(new LocalMusicScreen(parent));
        else onClose();
    }
}
