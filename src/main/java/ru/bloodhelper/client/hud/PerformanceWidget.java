package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiIcons;

public final class PerformanceWidget {
    private record Metric(String key,String label, String value) {}
    private static final PerformanceTracker.Snapshot PREVIEW = createPreview();
    private PerformanceWidget() {}
    public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        var s = c.performance;
        var sample = preview ? PREVIEW : PerformanceTracker.snapshot(s.showGraph);
        List<Metric> metrics = new ArrayList<>(3);
        if (s.showFps) metrics.add(new Metric("fps","FPS", sample.fps() < 0 ? "—" : Integer.toString(sample.fps())));
        String milliseconds = HudStyle.tr(c, " мс", " ms");
        if (s.showPing) metrics.add(new Metric("ping",HudStyle.tr(c, "Пинг", "Ping"), sample.pingMs() < 0 ? "—" : sample.pingMs() + milliseconds));
        if (s.showFrameTime) metrics.add(new Metric("frame",HudStyle.tr(c, "Кадр", "Frame"), Double.isFinite(sample.frameTimeMs())
                ? frameTime(sample.frameTimeMs()) + milliseconds : "—"));
        if(c.simpleHud) {
            if(metrics.isEmpty())return;
            if("SEPARATE".equals(s.layout))for(Metric metric:metrics){String text=metric.label()+" "+metric.value();HudRenderer.begin(g,"performance."+metric.key(),s.partPosition(metric.key()),"LEFT",false,HudStyle.width(text)+4,14);try{HudStyle.text(g,text,2,2,HudStyle.TEXT,s.shadow);}finally{g.pose().popMatrix();}}
            else {String text=String.join("  ·  ",metrics.stream().map(m->m.label()+" "+m.value()).toList());HudRenderer.begin(g,"performance",s.position,s.alignment,s.bottom,HudStyle.width(text)+4,14);try{HudStyle.text(g,text,2,2,HudStyle.TEXT,s.shadow);}finally{g.pose().popMatrix();}}
            return;
        }
        if("SEPARATE".equals(s.layout)) {
            for(Metric metric:metrics){String key="performance."+metric.key();boolean title=c.hudTitle(key)&&c.hudTitle("performance");
                int w=Math.max(72,Math.max(HudStyle.strongWidth(metric.value()),title?HudStyle.strongWidth(metric.label()):0)+16),h=title?38:24;
                HudRenderer.begin(g,key,s.partPosition(metric.key()),"LEFT",false,w,h);
                try{if(c.background&&s.background)HudStyle.panel(g,w,h,c);if(title)HudStyle.label(g,metric.label(),8,6,HudStyle.MUTED,s.shadow);HudStyle.strong(g,metric.value(),8,title?21:7,HudStyle.TEXT,s.shadow);}finally{g.pose().popMatrix();}
            }
            if(s.showGraph){HudRenderer.begin(g,"performance.graph",s.partPosition("graph"),"LEFT",false,152,40);
                try{if(c.background&&s.background)HudStyle.panel(g,152,40,c);drawGraph(g,sample.frames(),6,7,140,26,HudStyle.BAR,false);}finally{g.pose().popMatrix();}}
            return;
        }
        boolean compact = g.guiWidth() < 550;
        int width = compact ? 118 : Math.max(136, metrics.size() * 57 + 14);
        String title = HudStyle.tr(c, "Производительность", "Performance");
        if (c.hudTitle("performance")) width = Math.max(width, HudStyle.strongWidth(title) + 32);
        if (!c.hudTitle("performance") && metrics.isEmpty() && !s.showGraph) return;
        int metricsHeight = compact ? metrics.size() * 15 : metrics.isEmpty() ? 0 : 31;
        int contentY = c.hudTitle("performance") ? 26 : 3;
        int height = contentY - 1 + metricsHeight + (s.showGraph ? 31 : 0);
        HudRenderer.begin(g, "performance", s.position, s.alignment, s.bottom, width, height);
        try {
            if (c.background && s.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("performance")) {
                UiIcons.draw(g, "performance", 6, 5, 13, HudStyle.MUTED);
                HudStyle.strong(g, title, 24, 6, HudStyle.TEXT, s.shadow);
            }
            int y = contentY;
            for (int i = 0; i < metrics.size(); i++) {
                int x = compact ? 8 : 8 + i * ((width - 16) / metrics.size());
                Metric m = metrics.get(i);
                HudStyle.label(g, m.label(), x, compact ? y + i * 15 : y, HudStyle.FAINT, s.shadow);
                String value = HudStyle.fitStrong(m.value(), compact ? 67 : (width - 16) / metrics.size() - 4);
                HudStyle.strong(g, value, compact ? width - 8 - HudStyle.strongWidth(value) : x, compact ? y + i * 15 : y + 12, HudStyle.TEXT, s.shadow);
            }
            if (s.showGraph) drawGraph(g, sample.frames(), 8, contentY + 2 + metricsHeight, width - 16, 22, HudStyle.BAR, c.hudTitle("performance"));
        } finally { g.pose().popMatrix(); }
    }
    private static void drawGraph(GuiGraphicsExtractor g, double[] values, int x, int y, int width, int height, int color, boolean background) {
        if (background) UiDraw.rounded(g, x, y, width, height, 3, 0x4423222A);
        if (values.length == 0) {
            HudStyle.label(g, "—", x + width / 2 - 3, y + 6, HudStyle.FAINT, false);
            return;
        }
        double max = 33.333;
        for (double v : values) max = Math.max(max, v);
        int baseline = y + height - 2;
        int reference = baseline - (int)Math.round((height - 4) * 16.667 / max);
        g.fill(x + 2, reference, x + width - 2, reference + 1, 0x445D5660);
        int runStart = 0, runHeight = -1;
        int fill = UiDraw.alpha(color, 160);
        for (int column = 0; column < width - 4; column++) {
            // Newest samples stay at the right; one-column peak preserves short stalls.
            int index = (int)((long)column * values.length / (width - 4));
            int next = Math.max(index + 1, (int)((long)(column + 1) * values.length / (width - 4)));
            double peak = values[index];
            for (int i = index + 1; i < Math.min(next, values.length); i++) peak = Math.max(peak, values[i]);
            int h = Math.max(1, (int)Math.round((height - 4) * peak / max));
            if (h != runHeight) {
                if (runHeight >= 0) graphRun(g, x + 2 + runStart, x + 2 + column, baseline, runHeight, fill, color);
                runStart = column;
                runHeight = h;
            }
        }
        if (runHeight >= 0) graphRun(g, x + 2 + runStart, x + width - 2, baseline, runHeight, fill, color);
    }
    private static void graphRun(GuiGraphicsExtractor g, int left, int right, int baseline, int height, int fill, int color) {
        // Identical adjacent columns form one rectangle: the same pixels and short-stall
        // peaks, but far fewer elements in Minecraft's GUI overlap/order calculation.
        g.fill(left, baseline - height, right, baseline, fill);
        g.fill(left, baseline - height, right, baseline - height + 1, color);
    }
    private static String frameTime(double milliseconds) {
        long tenths = Math.round(milliseconds * 10);
        return tenths / 10 + "." + tenths % 10;
    }
    private static PerformanceTracker.Snapshot createPreview() {
        double[] values = new double[90];
        for (int i = 0; i < values.length; i++) values[i] = 6.2 + Math.sin(i * .35) * .7 + (i == 62 ? 6 : 0);
        return new PerformanceTracker.Snapshot(144, 42, 6.9, values);
    }
}
