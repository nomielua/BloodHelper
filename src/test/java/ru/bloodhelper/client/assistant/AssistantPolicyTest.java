package ru.bloodhelper.client.assistant;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.*;
import static org.junit.jupiter.api.Assertions.*;

class AssistantPolicyTest {
    @Test void specificRussianTopicsWinOverGenericMenuWordsAndUnknownQuestionsStayUnmatched() {
        for(var example:java.util.Map.of("Как поменять тему меню?","_themes",
                "Как экспортировать конфиг и передать другу?","_profiles",
                "Как автоматически приглушать музыку во время PvP?","musicDucking").entrySet()) {
            var choices=AssistantKnowledge.candidates(example.getKey(),true);
            assertEquals(1,choices.size());assertEquals(example.getValue(),choices.getFirst().id());
        }
        assertTrue(AssistantKnowledge.candidates("Какая столица Франции?",true).isEmpty());
    }
    @Test void sharedConfigCannotEnableModelOrChangeLocalCpuLimit() throws Exception {
        var author=new ClientConfig();author.aiAssistant.enabled=true;author.aiAssistant.threads=2;
        String json=PortableConfigProfile.capture("Shared",author).encode();
        assertFalse(json.contains("aiAssistant"));
        var edited=JsonParser.parseString(json).getAsJsonObject();
        edited.getAsJsonObject("settings").add("aiAssistant",JsonParser.parseString("{\"enabled\":true,\"threads\":999}"));
        var local=new ClientConfig();local.aiAssistant.threads=1;
        var result=PortableConfigProfile.decode(edited.toString()).preview(local);
        assertFalse(result.aiAssistant.enabled);assertEquals(1,result.aiAssistant.threads);
        local.aiAssistant.enabled=true;
        assertTrue(PortableConfigProfile.decode(json).preview(local).aiAssistant.enabled);
    }
    @Test void unrelatedQuestionDoesNotInventHelpOrNavigation() {
        var context=AssistantKnowledge.find("квантовая гравитация",true,"");
        assertTrue(context.related().isEmpty());
        assertTrue(context.guide().contains("нет"));
    }
    @Test void russianHelpFindsDocumentedFeatureAndPreservesUnicodeLimits() {
        var context=AssistantKnowledge.find("Как растянуть изображение в Aspect Ratio?",true,"");
        assertEquals("aspectRatio",context.related().getFirst().id());
        assertTrue(context.guide().contains("4:3"));
        assertEquals("x",AssistantKnowledge.limit("x😀y",2));
        assertTrue(AssistantKnowledge.find("конфиг экспорт",true,"x".repeat(10000)).guide().length()<=1800);
    }
}
