package ru.bloodhelper.client.policy;

import com.google.gson.JsonObject;
import java.net.IDN;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Matches the selected multiplayer address locally; never resolves DNS or sends it to GitHub. */
public record ServerModuleRule(boolean ips, List<Address> bannedIps) {
    public static final Map<String, ServerModuleRule> DEFAULTS = Map.of();

    public ServerModuleRule { bannedIps = List.copyOf(bannedIps); }

    public static ServerModuleRule parse(JsonObject rule) {
        boolean ips = true;
        if (rule.has("ips")) {
            var value = rule.get("ips");
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean())
                throw new IllegalArgumentException("ips must be a boolean");
            ips = value.getAsBoolean();
        }
        var banned = new ArrayList<Address>();
        if (rule.has("banned-ips")) {
            if (!rule.get("banned-ips").isJsonArray() || rule.getAsJsonArray("banned-ips").size() > 256)
                throw new IllegalArgumentException("banned-ips must be a bounded array");
            for (var entry : rule.getAsJsonArray("banned-ips")) {
                if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString())
                    throw new IllegalArgumentException("Server address must be a string");
                banned.add(Address.parse(entry.getAsString(), true));
            }
        }
        return new ServerModuleRule(ips, banned);
    }

    public boolean blocks(String serverAddress) {
        if (!ips || bannedIps.isEmpty() || serverAddress == null) return false;
        final Address server;
        try { server = Address.parse(serverAddress, false); }
        catch (IllegalArgumentException error) { return false; }
        return bannedIps.stream().anyMatch(pattern -> pattern.matches(server));
    }

    public static boolean allows(Map<String, ServerModuleRule> rules, String module, String address) {
        var rule = rules.get(module);
        return rule == null || !rule.blocks(address);
    }

    /** Local worlds and disconnected screens never inherit a previous server's restrictions. */
    public static String contextAddress(boolean connectedWorld, boolean localConnection, String selectedAddress) {
        return connectedWorld && !localConnection ? selectedAddress : null;
    }

    public record Address(String host, int port, boolean wildcard) {
        static Address parse(String text, boolean pattern) {
            if (text == null || text.length() > 300) throw new IllegalArgumentException("Invalid server address");
            String value = text.strip().toLowerCase(Locale.ROOT);
            boolean wildcard = pattern && value.startsWith("*.");
            if (wildcard) value = value.substring(2);
            String host = value;
            int port = -1;
            if (value.startsWith("[")) {
                int end = value.indexOf(']');
                if (end < 0) throw new IllegalArgumentException("Unclosed IPv6 address");
                host = value.substring(1, end);
                String tail = value.substring(end + 1);
                if (!tail.isEmpty()) {
                    if (!tail.startsWith(":")) throw new IllegalArgumentException("Invalid address suffix");
                    port = port(tail.substring(1));
                }
                if (!host.contains(":")) throw new IllegalArgumentException("Brackets require IPv6");
            } else if (value.indexOf(':') >= 0 && value.indexOf(':') == value.lastIndexOf(':')) {
                int colon = value.indexOf(':');
                host = value.substring(0, colon); port = port(value.substring(colon + 1));
            }
            if (host.contains(":")) {
                // A colon and only numeric IPv6 characters guarantee this call cannot perform DNS.
                if (wildcard || !host.matches("[0-9a-f:.]+")) throw new IllegalArgumentException("Invalid IPv6 address");
                try { host = InetAddress.getByName(host).getHostAddress(); }
                catch (java.net.UnknownHostException error) { throw new IllegalArgumentException("Invalid IPv6 address", error); }
            } else {
                if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
                host = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
                if (host.isEmpty() || host.length() > 253 || host.endsWith(".")
                        || !host.matches("[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?"))
                    throw new IllegalArgumentException("Invalid server host");
                if (host.matches("[0-9.]+")) {
                    var parts = host.split("\\.", -1);
                    if (wildcard || parts.length != 4) throw new IllegalArgumentException("Invalid IPv4 address");
                    for (String part : parts)
                        if (!part.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(part) > 255)
                            throw new IllegalArgumentException("Invalid IPv4 address");
                }
            }
            return new Address(host, port, wildcard);
        }
        private static int port(String value) {
            if (!value.matches("[0-9]{1,5}")) throw new IllegalArgumentException("Invalid server port");
            int port = Integer.parseInt(value);
            if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid server port");
            return port;
        }
        boolean matches(Address server) {
            return (port == -1 || port == (server.port == -1 ? 25565 : server.port))
                    && (wildcard ? server.host.endsWith("." + host) : host.equals(server.host));
        }
    }
}
