package ru.bloodhelper.client.assistant;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.policy.ModulePolicy;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AssistantUpgradeTest {
    @Test void everyModuleHasDocumentationAndEveryButtonHasAKnownTarget() {
        var ids=new HashSet<String>();
        for(var entry:AssistantKnowledge.entries()) {
            assertTrue(ids.add(entry.id()),entry.id());
            assertFalse(entry.russian().isBlank());assertFalse(entry.english().isBlank());
            assertTrue(ModulePolicy.MODULES.contains(entry.target()) || Set.of("_menu","_hud","_themes","_profiles","_about").contains(entry.target()),entry.target());
        }
        assertTrue(ids.containsAll(ModulePolicy.MODULES));
    }
    @Test void semanticSectionsCoverEveryArticleExactlyOnce() {
        var ids=new HashSet<String>();
        for(var section:AssistantKnowledge.SECTIONS) {
            assertTrue(AssistantKnowledge.section(section.id()).size()<=12);
            for(var article:AssistantKnowledge.section(section.id())) assertTrue(ids.add(article.id()));
        }
        assertEquals(AssistantKnowledge.entries().size(),ids.size());
        assertTrue(AssistantKnowledge.section("untrusted-id").isEmpty());
    }
    @Test void reportedSpellingsAndCommonTyposFindTheActualFeature() {
        for(String q:List.of("мотион блур","моушн блюр","моушен блур","motion blru","мотион блюр"))
            assertEquals("motionBlur",AssistantKnowledge.candidates(q,true).getFirst().id(),q);
        assertEquals("motionBlur",AssistantKnowledge.candidates("objects appear to leave a ghost behind as I turn",true).getFirst().id());
        assertEquals("aspectRatio",AssistantKnowledge.candidates("как растянуть экран",true).getFirst().id());
        assertEquals("_leggings",AssistantKnowledge.candidates("штаны на взрывку",true).getFirst().id());
        assertEquals("_profiles",AssistantKnowledge.candidates("импрот конфига",true).getFirst().id());
        assertEquals("_themes",AssistantKnowledge.candidates("How can I change the colors of the menu?",true).getFirst().id());
        assertEquals("chatDrafts",AssistantKnowledge.candidates("Can I keep the sentence I was typing after pressing Escape?",true).getFirst().id());
        assertEquals("aspectRatio",AssistantKnowledge.candidates("How can I make all objects look wider?",true).getFirst().id());
    }
    @Test void aSemanticMissIsSearchedAcrossTheFullCatalogueAndFollowupsKeepTheTopic() {
        var all=AssistantKnowledge.search("unknown unfamiliar wording",true,List.of());
        assertEquals(AssistantKnowledge.entries(),all);
        var blur=AssistantKnowledge.candidates("мотион блур",true);
        assertEquals(blur.getFirst(),AssistantKnowledge.search("а как выключить",true,blur).getFirst());
        assertTrue(AssistantKnowledge.reply(blur.getFirst(),"а как выключить",true).contains("выключи"));
        assertTrue(AssistantKnowledge.reply(blur.getFirst(),"сделай слабее",true).contains("Сила"));
        assertEquals("_profiles",AssistantKnowledge.search("как импортировать конфиг",true,blur).getFirst().id());
    }
    @Test void revealUsesElapsedTimeAndNeverSplitsUnicode() {
        var r=new AnswerReveal();String text="a😀b";
        r.begin(text,1000,true);assertEquals(0,r.visible(1000));
        assertTrue(r.active(1000));assertEquals("a😀",AnswerReveal.prefix(text,2));
        assertEquals(3,r.visible(1_000_001_000L));assertFalse(r.active(1_000_001_000L));
        r.begin(text,0,false);assertEquals(3,r.visible(0));
        r.begin("x".repeat(2000),0,true);assertEquals(2000,r.visible(4_000_000_000L));
        r.finish();assertFalse(r.active(0));
    }
    @Test void closingPanelDoesNotCancelAnActiveDownloadButDisablingDoes() throws Exception {
        var s=new AssistantService();
        try {
            set(s,"enabled",true);set(s,"opened",true);
            var task=new FutureTask<Void>(() -> null);set(s,"task",task);
            set(s,"snapshot",new AssistantService.Snapshot(AssistantService.Stage.INSTALLING,.4,"",false,List.of()));
            long generation=(long)get(s,"generation");
            s.closePanel();assertFalse(task.isCancelled());assertEquals(generation,get(s,"generation"));
            assertEquals(AssistantService.Stage.INSTALLING,s.snapshot().stage());
            s.clearConversation();assertFalse(task.isCancelled());
            s.configure(false,1);assertTrue(task.isCancelled());assertFalse(s.snapshot().busy());
        } finally {s.shutdown();}
    }
    @Test void modelSurvivesMenuCloseClearAndAnswerCancellationButNotModuleOff() throws Exception {
        var s=new AssistantService();var process=new DummyProcess();
        try {
            set(s,"enabled",true);set(s,"installed",true);set(s,"engineReady",true);set(s,"process",process);
            s.closePanel();s.clearConversation();assertTrue(process.isAlive());
            s.cancel();assertTrue(process.isAlive());assertSame(process,get(s,"process"));
            s.configure(false,1);assertFalse(process.isAlive());assertNull(get(s,"process"));
        } finally{s.shutdown();}
    }
    private static Object get(Object o,String name)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    private static void set(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
    private static class DummyProcess extends Process {
        boolean alive=true;
        public OutputStream getOutputStream(){return OutputStream.nullOutputStream();}
        public InputStream getInputStream(){return InputStream.nullInputStream();}
        public InputStream getErrorStream(){return InputStream.nullInputStream();}
        public int waitFor(){alive=false;return 0;}
        public boolean waitFor(long t,TimeUnit u){return !alive;}
        public int exitValue(){if(alive)throw new IllegalThreadStateException();return 0;}
        public void destroy(){alive=false;}
        public boolean isAlive(){return alive;}
    }
}
