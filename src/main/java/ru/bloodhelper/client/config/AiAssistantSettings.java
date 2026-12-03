package ru.bloodhelper.client.config;

/** Installation, consent and activation are local to this client, never shared in profiles. */
public final class AiAssistantSettings {
    public boolean enabled = false;
    public int threads = 1;
    public void sanitize() { threads = Math.clamp(threads, 1, 2); }
}
