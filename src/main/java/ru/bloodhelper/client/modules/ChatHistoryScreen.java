package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.UiDraw;

import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class ChatHistoryScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 23, "");
    private record DisplayRow(ChatHistory.Row<Component> row, List<String> lines, int height) {}
    private record Hit(int top, int bottom, ChatHistory.Row<Component> row) {}
    private final List<Hit> visible = new ArrayList<>();
    private long copiedUntil;
    private String copiedText = "";
    private long selectedId;
    private String cachedQuery = "", cachedLanguage = "";
    private int cachedWidth = -1;
    private List<ChatHistory.Row<Component>> cachedSource = List.of();
    private List<DisplayRow> cachedRows = List.of();
    @Override protected int preferredPanelHeight() { return ChatTools.size() == 0 || StreamerMode.hideChat() ? 170 : 410; }

    public ChatHistoryScreen(Screen parent) {
        super(parent, tr("История чата", "Chat History"));
        search.setTextSize(11);
        search.setMaxLength(256);
        search.setResponder(value -> scroll = 0);
        search.setFocused(true);
    }

    @Override protected void init() {
        search.setFocused(search.isFocused() && !StreamerMode.hideChat());
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        frame(g, tr("История чата", "Chat History"), mouseX, mouseY);
        if (StreamerMode.hideChat()) {
            search.setFocused(false);
            // Do not draw even the search query or old selected/cached rows while streaming.
            visible.clear();
            maximumScroll = 0;
            String label = tr("История чата скрыта в Streamer Mode.", "Chat history is hidden by Streamer Mode.");
            int y = top + 60;
            for (String line : wrap(label, panelWidth - 40)) { text(g, line, left + 20, y, MUTED); y += 15; }
            footer(g, tr("Сообщения сохранены и появятся после отключения скрытия чата.",
                    "Messages are preserved and return when chat hiding is disabled."));
            return;
        }
        int inputWidth = Math.max(20, panelWidth - 132);
        search.setX(left + 22); search.setY(top + 46); search.setWidth(inputWidth - 16);
        search.setHint(tr("Поиск в полученных сообщениях…", "Search received messages…"));
        UiDraw.border(g, left + 14, top + 44, inputWidth, 27, 3, 0xFF121215,
                search.isFocused() ? UiDraw.alpha(BloodHelperClient.config().accent, 160) : 0xFF393940);
        search.render(g, mouseX, mouseY, delta);
        button(g, left + panelWidth - 104, top + 47, 90, tr("Очистить", "Clear"), mouseX, mouseY,
                () -> { ChatTools.clear(); scroll = 0; selectedId = 0; });
        bodyTop = top + 80;
        visible.clear();
        List<ChatHistory.Row<Component>> source = ChatTools.rows(search.getValue());
        if (!source.equals(cachedSource) || !cachedQuery.equals(search.getValue()) || cachedWidth != panelWidth
                || !cachedLanguage.equals(BloodHelperClient.config().language)) {
            cachedSource = source; cachedQuery = search.getValue(); cachedWidth = panelWidth;
            cachedLanguage = BloodHelperClient.config().language;
            cachedRows = source.reversed().stream().map(row -> {
                List<String> lines = wrap(row.latest().text(), Math.max(1, panelWidth - 46));
                return new DisplayRow(row, lines, 23 + lines.size() * 14);
            }).toList();
        }
        int totalHeight = cachedRows.stream().mapToInt(DisplayRow::height).sum();
        maximumScroll = Math.max(0, totalHeight - Math.max(1, bodyBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            int y = bodyTop - scroll;
            for (DisplayRow display : cachedRows) {
                int end = y + display.height;
                if (end >= bodyTop && y < bodyBottom) {
                    boolean hovered = mouseX >= left + 12 && mouseX < left + panelWidth - 12
                            && mouseY >= Math.max(y, bodyTop) && mouseY < Math.min(end, bodyBottom);
                    boolean selected = display.row.latest().id() == selectedId;
                    if (hovered || selected) UiDraw.rounded(g, left + 12, y, panelWidth - 24,
                            display.height - 3, 3, selected ? 0xFF30252A : 0xFF222228);
                    String metadata = BloodHelperClient.config().chatTools.timestamps
                            ? ChatTools.time(display.row.latest().receivedAt()) : "";
                    if (display.row.count() > 1) metadata += (metadata.isEmpty() ? "" : "  ·  ") + "×" + display.row.count();
                    CustomFont.regular().draw(g, metadata, left + 20, y + 4, 9, MUTED);
                    if (hovered) {
                        String copy = tr("Копировать", "Copy");
                        CustomFont.regular().draw(g, copy, left + panelWidth - 20 - CustomFont.regular().width(copy, 9),
                                y + 4, 9, TEXT);
                    }
                    int lineY = y + 17;
                    for (String line : display.lines) {
                        if (lineY + 13 >= bodyTop && lineY < bodyBottom) text(g, line, left + 20, lineY, TEXT);
                        lineY += 14;
                    }
                    visible.add(new Hit(Math.max(y, bodyTop), Math.min(end, bodyBottom), display.row));
                }
                y = end;
            }
            if (cachedRows.isEmpty()) {
                String label = ChatTools.size() == 0
                        ? tr("Полученные сообщения появятся здесь.", "Received messages will appear here.")
                        : tr("Сообщения не найдены.", "No messages found.");
                text(g, CustomFont.regular().ellipsize(label, 11, panelWidth - 40), left + 20, bodyTop + 18, MUTED);
            }
        } finally { g.disableScissor(); }
        scrollbar(g, totalHeight);
        String footer = System.nanoTime() < copiedUntil ? tr("Сообщение скопировано", "Message copied")
                : ChatTools.size() + " / " + BloodHelperClient.config().chatTools.maxMessages + "  ·  "
                + tr("Нажми строку, чтобы скопировать · Ctrl+F: поиск", "Click a row to copy · Ctrl+F: search");
        footer(g, footer);
    }

    private void copy(ChatHistory.Row<Component> row) {
        copiedText = row.latest().text();
        selectedId = row.latest().id();
        minecraft.keyboardHandler.setClipboard(copiedText);
        copiedUntil = System.nanoTime() + 1_500_000_000L;
    }

    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        if (StreamerMode.hideChat()) return super.panelMouseClicked(event, doubled);
        if (search.mouseClicked(event, doubled)) return true;
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && event.x() >= left + 12 && event.x() < left + panelWidth - 12) {
            for (Hit row : visible) if (event.y() >= row.top && event.y() < row.bottom) {
                copy(row.row); return true;
            }
        }
        return super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (StreamerMode.hideChat()) return super.panelMouseDragged(event, dx, dy);
        return search.mouseDragged(event, dx, dy) || super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        if (StreamerMode.hideChat()) return super.panelMouseReleased(event);
        return search.mouseReleased(event) || super.panelMouseReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (StreamerMode.hideChat()) return super.keyPressed(event);
        if (event.hasControlDown() && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_F) { search.setFocused(true); return true; }
        if (event.hasControlDown() && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_C && !search.isFocused() && selectedId != 0) {
            minecraft.keyboardHandler.setClipboard(copiedText); copiedUntil = System.nanoTime() + 1_500_000_000L; return true;
        }
        return search.keyPressed(event) || super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) {
        return !StreamerMode.hideChat() && search.charTyped(event) || super.charTyped(event);
    }
}
