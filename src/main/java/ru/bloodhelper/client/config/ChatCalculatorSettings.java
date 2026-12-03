package ru.bloodhelper.client.config;

/** Local expressions are opt-in and are never submitted as chat messages. */
public final class ChatCalculatorSettings {
    public boolean enabled = false;
    public void sanitize() { }
}
