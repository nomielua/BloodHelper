package ru.bloodhelper.client.assistant;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssistantProtocolTest {
    @Test void unrelatedQuestionUsesConversationWithRecentHistoryInsteadOfReturningMissingFeature() throws Exception {
        List<JsonObject> requests = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            JsonObject request = JsonParser.parseString(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            requests.add(request);
            String content = request.has("response_format") ? "{\"article\":\"none\"}" : "Давай поболтаем. Как прошла игра?";
            JsonObject message = new JsonObject(); message.addProperty("content", content);
            JsonObject choice = new JsonObject(); choice.add("message", message);
            JsonArray choices = new JsonArray(); choices.add(choice);
            JsonObject response = new JsonObject(); response.add("choices", choices);
            byte[] bytes = response.toString().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        var service = new AssistantService();
        try {
            service.open(); service.help("привет", new AssistantKnowledge.Context("", List.of()), true);
            var port = AssistantService.class.getDeclaredField("port"); port.setAccessible(true); port.set(service, server.getAddress().getPort());
            var append = AssistantService.class.getDeclaredMethod("append", AssistantService.Message.class); append.setAccessible(true);
            append.invoke(service, new AssistantService.Message(true, false, "У меня был хороший день, поболтаем?", List.of()));
            var generate = AssistantService.class.getDeclaredMethod("generate", long.class, String.class, boolean.class, List.class); generate.setAccessible(true);
            Object answer = generate.invoke(service, 0L, "У меня был хороший день, поболтаем?", true, AssistantKnowledge.entries());
            var text = answer.getClass().getDeclaredMethod("text"); text.setAccessible(true);
            assertEquals("Давай поболтаем. Как прошла игра?", text.invoke(answer));
            assertEquals(2, requests.size());
            JsonObject conversation = requests.getLast();
            assertFalse(conversation.has("response_format")); assertEquals(192, conversation.get("max_tokens").getAsInt());
            var history = conversation.getAsJsonArray("messages");
            assertEquals(4, history.size()); assertEquals("system", history.get(0).getAsJsonObject().get("role").getAsString());
            assertEquals("привет", history.get(1).getAsJsonObject().get("content").getAsString());
            assertTrue(history.get(3).getAsJsonObject().get("content").getAsString().contains("хороший день"));
        } finally { service.shutdown(); server.stop(0); }
    }
}
