package ru.bloodhelper.client.access;

/** Compatibility entry for local test fixtures. The offline client has no control service. */
public final class ClientControlService {
    private ClientControlService() {}
    public static void close() {}
}
