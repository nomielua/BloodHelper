package ru.bloodhelper.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.assistant.*;
import ru.bloodhelper.client.config.ClientConfig;
import java.util.*;
import java.util.function.*;

/** A separate, same-height sheet beside ClickGUI, in the parent's logical coordinates. */
public final class AiAssistantPanel {
    public static final int WIDTH = 320, GAP = 12;
    private static final int TOP = 80, BOTTOM = 402;
    private final GuiTextField input = new GuiTextField(0, 0, 220, 20, "");
    private final Consumer<String> navigate;
    private final Function<AssistantActions.Request, AssistantActions.Result> execute;
    private final Function<String, String> catalog;
    private final List<Action> actions = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private List<AssistantService.Message> measuredMessages = List.of();
    private ClientConfig config;
    private int left, contentHeight;
    private double scroll;
    private final ScrollBarDrag scrollBar=new ScrollBarDrag();
    private final AnswerReveal reveal = new AnswerReveal();
    private AssistantService.Message revealing;
    private boolean followBottom = true;
    private boolean opened, confirmInstall, measuredRu = true;
    private record Action(int x, int y, int w, int h, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x+w && my >= y && my < y+h; }
    }
    private record Card(AssistantService.Message message, List<String> lines, int height) { }
    public AiAssistantPanel(Consumer<String> navigate, Function<String, String> catalog, Function<AssistantActions.Request, AssistantActions.Result> execute) {
        this.navigate = navigate; this.catalog = catalog; this.execute = execute;
        input.setMaxLength(400); input.setTextSize(12);
    }
    private boolean ru() { return config == null || !"en".equals(config.language); }
    private String tr(String russian, String english) { return ru() ? russian : english; }
    public boolean focused() { return opened && input.isFocused(); }
    public void blur() { input.setFocused(false); }
    public void close() {
        if (!opened) return;
        opened = false; scrollBar.release(); scrollBar.hide(); confirmInstall = false; input.setFocused(false); actions.clear();
        reveal.finish(); AssistantService.get().closePanel();
    }
    public void render(GuiGraphicsExtractor g, int x, ClientConfig config, double mx, double my) {
        this.left = x; this.config = config; opened = true;
        AssistantService service = AssistantService.get(); service.open();
        AssistantService.Snapshot state = service.snapshot();
        actions.clear(); scrollBar.hide();
        if ("LIQUID_GLASS".equals(config.surfaceStyle))
            LiquidGlass.surfaceMenu(g, x, 0, WIDTH, 500, 14, ThemeColors.surface(0xF214151A), config);
        else if ("OUTLINE".equals(config.surfaceStyle)) OutlineSurface.draw(g, x, 0, WIDTH, 500, 8, 255, config, true);
        else UiDraw.border(g, x, 0, WIDTH, 500, 8, ThemeColors.surface(0xFF141518), ThemeColors.line());
        // Three independent inset sections leave visible channels around header, history and composer.
        inset(g, x+10, 10, WIDTH-20, 58);
        inset(g, x+10, 76, WIDTH-20, 330);
        inset(g, x+10, 414, WIDTH-20, 76);
        UiDraw.rounded(g, x+10, 28, 3, 21, 1, config.accent);
        text(g, tr("ИИ-помощник", "AI assistant"), x+22, 19, 14, 0xFFE0E1E4);
        text(g, "Qwen2.5 · 0.49B · CPU", x+22, 42, 10, 0xFF989BA2);
        button(g, x+WIDTH-80, 20, 58, 22, tr("Очистить", "Clear"), mx, my, () -> { service.clearConversation(); scroll=0; });
        String status = switch (state.stage()) {
            case CHECKING -> tr("Подготовка…", "Preparing…");
            case MISSING -> tr("Модель не установлена", "Model not installed");
            case INSTALLING -> tr("Загрузка: ", "Downloading: ") + Math.round(state.progress()*100) + "%";
            case STARTING -> tr("Загружаю модель в память…", "Loading model into memory…");
            case ANSWERING -> tr("Думаю над ответом…", "Thinking about your message…");
            case READY -> reveal.active(System.nanoTime()) ? tr("Пишу ответ…", "Writing the answer…") : service.resident() ? tr("Локально · модель в памяти", "Local · model in memory") : tr("Локальная справка", "Local help");
            case UNSUPPORTED -> tr("ИИ: Windows/Linux x64 · справка доступна", "AI: Windows/Linux x64 · help available");
            case ERROR -> tr("Не удалось завершить действие", "Could not finish the action");
        };
        text(g, status, x+20, 390, 10, state.stage()==AssistantService.Stage.ERROR ? 0xFFFFB38A : 0xFF989BA2);
        boolean setup = confirmInstall || (!state.installed() && state.messages().isEmpty());
        if (setup) setup(g, state, mx, my);
        else conversation(g, state, mx, my);
        if (state.stage()==AssistantService.Stage.INSTALLING) {
            UiDraw.rounded(g,x+20,382,WIDTH-40,3,1,ThemeColors.line());
            UiDraw.rounded(g,x+20,382,(int)((WIDTH-40)*state.progress()),3,1,config.accent);
        }
        UiDraw.border(g,x+20,423,WIDTH-40,25,5,ThemeColors.surface(0xFF0E0F13),
                input.isFocused()?config.accent:ThemeColors.line());
        input.setX(x+27); input.setY(426); input.setWidth(WIDTH-54);
        input.setHint(tr("Напиши сообщение или просьбу…", "Chat or request a setting change…"));
        input.setTextColor(ThemeColors.text(0xFFE0E1E4)); input.setHintColor(ThemeColors.text(0xFF72767E));
        input.render(g,(int)mx,(int)my,0);
        if (state.busy()) button(g,x+20,456,134,25,tr("Остановить", "Stop"),mx,my,service::cancel);
        else if (state.installed()) button(g,x+20,456,134,25,tr("Спросить ИИ", "Ask AI"),mx,my,() -> submit(true));
        else if (AssistantAssets.supported()) button(g,x+20,456,134,25,tr("Установить ИИ", "Install AI"),mx,my,() -> confirmInstall=true);
        else text(g,tr("ИИ недоступен в этой ОС", "AI unavailable on this OS"),x+20,463,10,0xFF989BA2);
        if (!state.busy()) button(g,x+162,456,138,25,tr("Найти в справке", "Search help"),mx,my,() -> submit(false));
    }
    private void setup(GuiGraphicsExtractor g, AssistantService.Snapshot state, double mx, double my) {
        int y = 94;
        text(g,tr("Помощь по BloodHelper", "BloodHelper help"),left+22,y,14,0xFFE0E1E4); y+=28;
        String description = tr("Можно общаться, искать справку и управлять модулями: «включи Crosshair», «выключи Motion Blur», «открой хитбоксы».",
                "Chat, search help or control modules: enable Crosshair, disable Motion Blur, open hitboxes.");
        y = paragraph(g,description,left+22,y,WIDTH-44,12)+18;
        y = paragraph(g,AssistantAssets.requirements(ru()),left+22,y,WIDTH-44,11)+12;
        y = paragraph(g,tr("Загрузка продолжится вне меню. Модель остаётся в памяти до выключения модуля. Вопросы обрабатываются локально.",
                "Downloads continue outside the menu. The model stays resident until disabled. Questions are processed locally."),left+22,y,WIDTH-44,11)+12;
        if (confirmInstall && !state.busy()) {
            button(g,left+22,342,180,28,tr("Скачать и установить", "Download and install"),mx,my,() -> {confirmInstall=false;AssistantService.get().install();});
            button(g,left+210,342,88,28,tr("Назад", "Back"),mx,my,() -> confirmInstall=false);
        } else if (!state.busy()) {
            text(g,tr("Справка работает без установки ИИ.", "Help works without installing AI."),left+22,348,11,0xFF989BA2);
        }
    }
    private void conversation(GuiGraphicsExtractor g, AssistantService.Snapshot state, double mx, double my) {
        if (!measuredMessages.equals(state.messages()) || measuredRu != ru()) {
            if (!state.messages().isEmpty()) {
                var last = state.messages().getLast();
                if (!last.user() && last != revealing && !measuredMessages.contains(last)) {
                    revealing = last; reveal.begin(last.text(),System.nanoTime(),config.animations);
                }
            }
            cards.clear();
            for (AssistantService.Message message : state.messages()) {
                List<String> lines = new ArrayList<>();
                for (String paragraph : message.text().split("\n",-1)) {
                    if (paragraph.isBlank()) lines.add(""); else lines.addAll(CustomFont.regular().wrap(paragraph,12,WIDTH-68));
                }
                int height=30+lines.size()*16+(!message.user()&&!message.related().isEmpty()?29:0)+8;
                cards.add(new Card(message,List.copyOf(lines),height));
            }
            measuredMessages=state.messages(); measuredRu=ru();
        }
        int viewBottom=state.stage()==AssistantService.Stage.ERROR?330:382;
        int viewport=viewBottom-TOP;
        long now=System.nanoTime();
        if(!config.animations) reveal.finish();
        boolean thinking=state.stage()==AssistantService.Stage.STARTING||state.stage()==AssistantService.Stage.ANSWERING;
        contentHeight=8;
        for(Card card:cards) contentHeight+=liveHeight(card,now)+8;
        if(thinking) contentHeight+=66;
        if(followBottom) scroll=Math.max(0,contentHeight-viewport);
        scroll=Math.clamp(scroll,0,Math.max(0,contentHeight-viewport));
        if(cards.isEmpty() && !thinking) {
            paragraph(g,tr("Спроси, как настроить растяжение, передать конфиг или изменить HUD.",
                    "Ask how to stretch the view, share a config or arrange the HUD."),left+22,100,WIDTH-44,12);
        }
        g.enableScissor(left+14,TOP,left+WIDTH-14,viewBottom);
        int yy=TOP+8-(int)scroll;
        try {
            for(Card card:cards) {
                int height=liveHeight(card,now);
                int y=yy; yy+=height+8;
                if(y+height<TOP||y>viewBottom)continue;
                var message=card.message();
                UiDraw.rounded(g,left+18,y,WIDTH-36,height,7,ThemeColors.surface(message.user()?0xFF252832:0xFF191C23));
                String author=message.user()?tr("Ты", "You"):message.generated()?tr("Помощник BloodHelper", "BloodHelper assistant"):tr("Справка BloodHelper", "BloodHelper help");
                text(g,author,left+28,y+8,10,message.user()?0xFF989BA2:config.accent);
                if(!message.user()) clippedButton(g,left+WIDTH-72,y+5,43,18,tr("Копия", "Copy"),mx,my,viewBottom,
                        () -> Minecraft.getInstance().keyboardHandler.setClipboard(message.text()));
                int ty=y+28, remaining=message==revealing&&reveal.active(now)?reveal.visible(now):Integer.MAX_VALUE;
                for(String line:card.lines()) {
                    int points=line.codePointCount(0,line.length());
                    if(remaining<=0) break;
                    String visible=AnswerReveal.prefix(line,remaining);
                    if(ty+16>=TOP&&ty<viewBottom)text(g,visible,left+28,ty,12,0xFFE0E1E4);
                    remaining-=Math.max(1,points); ty+=16;
                }
                if(!message.user()&&!message.related().isEmpty() && !(message==revealing&&reveal.active(now))) {
                    var entry=message.related().getFirst();
                    String title=tr("Открыть: ", "Open: ")+AssistantKnowledge.title(entry,ru());
                    clippedButton(g,left+28,ty+3,WIDTH-56,23,title,mx,my,viewBottom,() -> navigate.accept(entry.target()));
                }
            }
            if(thinking) {
                UiDraw.rounded(g,left+18,yy,WIDTH-36,58,7,ThemeColors.surface(0xFF191C23));
                thinkingFace(g,left+28,yy+14,now);
                text(g,tr("Думаю", "Thinking")+".".repeat(config.animations?(int)((now/350_000_000L)%3)+1:3),left+56,yy+10,12,0xFFE0E1E4);
                text(g,state.stage()==AssistantService.Stage.STARTING?tr("Подготавливаю модель", "Preparing the model")
                        :tr("Ищу подходящую статью", "Searching the documentation"),left+56,yy+30,10,0xFF989BA2);
            }
        } finally { g.disableScissor(); }
        int maximum=Math.max(0,contentHeight-viewport);
        scrollBar.configure(left+WIDTH-17,TOP,3,viewport,22,scroll,maximum);
        if(maximum>0){
            int thumb=Math.max(22,viewport*viewport/Math.max(1,contentHeight));
            int sy=TOP+(int)((viewport-thumb)*scroll/maximum);
            UiDraw.rounded(g,left+WIDTH-17,TOP,3,viewport,1,ThemeColors.line());
            UiDraw.rounded(g,left+WIDTH-17,sy,3,thumb,1,ThemeColors.text(0xFF989BA2));
        }
        if(state.stage()==AssistantService.Stage.ERROR) {
            String error = switch(state.issue()) {
                case "linux_engine" -> tr("Не запустился движок Linux. Нужны glibc 2.34+, libstdc++, OpenSSL 3, libgomp, zlib и zstd.", "Linux engine failed to start. Requires glibc 2.34+, libstdc++, OpenSSL 3, libgomp, zlib and zstd.");
                case "linux_execute" -> tr("Нет права запуска движка. Проверь права и параметр noexec у папки игры.", "Engine cannot execute. Check permissions and the game folder mount noexec option.");
                case "download" -> tr("Загрузка не завершена. Проверь соединение и свободное место, затем повтори установку.", "Download did not finish. Check your connection and disk space, then retry setup.");
                case "timeout" -> tr("Ответ занял слишком долго. Процесс остановлен; попробуй более короткий вопрос.", "The answer took too long. The process was stopped; try a shorter question.");
                default -> tr("Локальный движок не ответил. Можно повторить запрос или переустановить компоненты.", "The local engine did not respond. Retry the question or reinstall the components.");
            };
            paragraph(g,error,left+22,332,WIDTH-44,10);
            if(AssistantAssets.supported())button(g,left+22,365,125,20,tr("Переустановить", "Reinstall"),mx,my,() -> confirmInstall=true);
        }
    }
    private int liveHeight(Card card,long now) {
        if(card.message()!=revealing || !reveal.active(now)) return card.height();
        int remaining=reveal.visible(now),lines=0;
        for(String line:card.lines()) {
            if(remaining<=0)break;
            remaining-=Math.max(1,line.codePointCount(0,line.length()));lines++;
        }
        return 38+Math.max(1,lines)*16;
    }
    /** Small native thinking emoji, independent of installed fonts or emoji textures. */
    private void thinkingFace(GuiGraphicsExtractor g,int x,int y,long now) {
        int bob=config.animations?(int)Math.round(Math.sin(now/250_000_000.0)):0; y+=bob;
        UiDraw.rounded(g,x,y,20,20,10,0xFFFFCF56);
        g.fill(x+5,y+6,x+7,y+8,0xFF5A371E);g.fill(x+13,y+7,x+15,y+9,0xFF5A371E);
        g.fill(x+4,y+3,x+8,y+4,0xFF7C4D22);g.fill(x+12,y+4,x+16,y+5,0xFF7C4D22);
        g.fill(x+7,y+13,x+13,y+14,0xFF7C4D22);
        UiDraw.rounded(g,x+11,y+13,7,9,3,0xFFFFB93E);
        UiDraw.rounded(g,x+8,y+16,8,4,2,0xFFFFD46C);
    }
    private void submit(boolean ai) {
        String question=input.getValue().strip(); if(question.isEmpty())return;
        var service=AssistantService.get(); var state=service.snapshot();
        if(state.busy()||(ai&&!state.installed()))return;
        var context=AssistantKnowledge.find(question,ru(),catalog.apply(question));
        if (!service.handleCommand(question, ru(), execute)) {
            if(ai)service.ask(question,context,ru(),config.aiAssistant.threads);
            else service.help(question,context,ru());
        }
        input.setValue(""); confirmInstall=false; followBottom=true; scroll=Double.MAX_VALUE;
    }
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if(!opened)return false;
        if(event.x()<left||event.x()>=left+WIDTH||event.y()<0||event.y()>=500){blur();return false;}
        if(event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return true;
        if(scrollBar.press(event.x(),event.y())){scroll=scrollBar.value();followBottom=false;blur();return true;}
        if(input.mouseClicked(event,doubled))return true;
        for(int i=actions.size()-1;i>=0;i--)if(actions.get(i).contains(event.x(),event.y())){actions.get(i).run().run();return true;}
        return true;
    }
    public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){if(opened&&scrollBar.drag(event.y())){scroll=scrollBar.value();followBottom=false;return true;}return opened&&input.mouseDragged(event,dx,dy);}
    public boolean mouseReleased(MouseButtonEvent event){if(scrollBar.release())return true;return opened&&input.mouseReleased(event);}
    public boolean mouseScrolled(double x,double y,double amount){
        if(!opened||x<left||x>=left+WIDTH||y<TOP||y>=BOTTOM)return false;
        scroll=Math.clamp(scroll-amount*30,0,Math.max(0,contentHeight-300));
        followBottom=scroll>=Math.max(0,contentHeight-300)-8;return true;
    }
    public boolean keyPressed(KeyEvent event){
        if(!focused())return false;
        if(event.key()==258){blur();return true;}
        if(event.key()==257||event.key()==335){submit(AssistantService.get().snapshot().installed());return true;}
        return input.keyPressed(event);
    }
    public boolean charTyped(CharacterEvent event){return focused()&&input.charTyped(event);}
    private static void inset(GuiGraphicsExtractor g,int x,int y,int w,int h){
        UiDraw.rounded(g,x,y,w,h,9,ThemeColors.surface(0xC50E1015));
        UiDraw.outline(g,x,y,w,h,9,ThemeColors.line());
    }
    private static void text(GuiGraphicsExtractor g,String value,int x,int y,int size,int color){CustomFont.regular().draw(g,value,x,y,size,ThemeColors.text(color));}
    private int paragraph(GuiGraphicsExtractor g,String value,int x,int y,int width,int size){
        for(String line:CustomFont.regular().wrap(value,size,width)){text(g,line,x,y,size,0xFF989BA2);y+=size+4;}return y;
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int w,int h,String title,double mx,double my,Runnable run){
        Action action=new Action(x,y,w,h,run); boolean hot=action.contains(mx,my);
        UiDraw.border(g,x,y,w,h,5,ThemeColors.surface(hot?0xFF343945:0xFF242832),hot?config.accent:ThemeColors.line());
        text(g,CustomFont.regular().ellipsize(title,10,w-14),x+7,y+(h-10)/2,10,0xFFE0E1E4);actions.add(action);
    }
    private void clippedButton(GuiGraphicsExtractor g,int x,int y,int w,int h,String title,double mx,double my,int bottom,Runnable run){
        // A partly scrolled button is drawn but never has an invisible click target.
        int previous=actions.size();button(g,x,y,w,h,title,mx,my,run);
        if(y<TOP||y+h>bottom)actions.remove(previous);
    }
}
