package ru.bloodhelper.client.access;

import com.google.gson.JsonObject;
import java.io.IOException;

/** Personal manually created coordinates, never remote player positions. */
public record HostedMarker(String id, String label, String dimension, int x, int y, int z) {
    static HostedMarker parse(JsonObject object) throws IOException {
        String id = ServiceJson.string(object,"id",64), label = ServiceJson.string(object,"label",96), dimension = ServiceJson.string(object,"dimension",128);
        long x=coordinate(object,"x"), y=coordinate(object,"y"), z=coordinate(object,"z");
        if (!id.matches("[A-Za-z0-9_-]{1,64}") || !dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || Math.abs(x)>30_000_000 || y < -2048 || y>2048 || Math.abs(z)>30_000_000
                || label.isBlank() || label.codePoints().anyMatch(Character::isISOControl)) throw new IOException("Invalid marker");
        return new HostedMarker(id,label,dimension,(int)x,(int)y,(int)z);
    }
    private static long coordinate(JsonObject object,String name) throws IOException {
        var value=object.get(name);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw new IOException("Invalid marker coordinate");
        double number=value.getAsDouble();
        if(!Double.isFinite(number)||Math.abs(number)>30_000_000)throw new IOException("Invalid marker coordinate");
        return (long)Math.floor(number);
    }
    JsonObject payload() {
        var object = new JsonObject(); object.addProperty("label",label); object.addProperty("dimension",dimension);
        object.addProperty("x",x); object.addProperty("y",y); object.addProperty("z",z); return object;
    }
}
