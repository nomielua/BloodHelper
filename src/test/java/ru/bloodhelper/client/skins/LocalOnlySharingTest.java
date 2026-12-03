package ru.bloodhelper.client.skins;
import com.google.gson.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LocalOnlySharingTest {
 private JsonObject roster(String model){var root=new JsonObject();var array=new JsonArray();var entry=new JsonObject();entry.addProperty("uuid","a2bb457c-8f8b-4d4c-a0e4-884a46aa45a1");entry.addProperty("name","TestPlayer");entry.addProperty("model",model);array.add(entry);root.add("entries",array);return root;}
 @Test void acceptsAllFourBundledCostumes(){for(String model:new String[]{"RUDY","VERITI","JENNY","MIMI_TYPH"}){SharedSkins.accept(roster(model));assertEquals(model,SharedSkins.model(UUID.fromString("a2bb457c-8f8b-4d4c-a0e4-884a46aa45a1"),"TestPlayer"));}}
 @Test void remoteCustomModelCannotEnterTheRoster(){assertThrows(IllegalArgumentException.class,()->SharedSkins.accept(roster("CUSTOM_"+"a".repeat(64))));}
}
