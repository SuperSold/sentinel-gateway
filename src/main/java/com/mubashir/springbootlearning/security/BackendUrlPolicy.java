package com.mubashir.springbootlearning.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.InetAddress;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class BackendUrlPolicy {
    private final Set<String> privateHostAllowlist;

    public BackendUrlPolicy(@Value("${gateway.backends.allowed-private-hosts:}") String configuredHosts) {
        this.privateHostAllowlist = Arrays.stream(configuredHosts.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    }

    public URI validate(String value) {
        try {
            URI uri = URI.create(value).normalize();
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (host == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    || uri.getUserInfo() != null || uri.getFragment() != null || uri.getQuery() != null
                    || uri.getPort() > 65535 || uri.getPort() == 0 || value.contains("\\")) {
                throw new IllegalArgumentException("Backend URL must be an absolute HTTP(S) URL without credentials, query, or fragment");
            }
            String normalizedHost = host.toLowerCase(Locale.ROOT);
            if (normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost") || normalizedHost.equals("metadata.google.internal")) {
                if (!privateHostAllowlist.contains(normalizedHost)) throw new IllegalArgumentException("Backend host is not allowed");
            }
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) throw new IllegalArgumentException("Backend host did not resolve");
            boolean privateAddress = Arrays.stream(addresses).anyMatch(this::isNonPublicAddress);
            if (privateAddress && !privateHostAllowlist.contains(normalizedHost)) throw new IllegalArgumentException("Private backend addresses require an explicit host allowlist entry");
            return uri;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Backend host could not be safely resolved");
        }
    }

    private boolean isNonPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return true;
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address) {
            int first = Byte.toUnsignedInt(bytes[0]);
            int second = Byte.toUnsignedInt(bytes[1]);
            return first == 0 || first == 10 || first == 127 || first >= 224
                    || (first == 100 && second >= 64 && second <= 127)
                    || (first == 172 && second >= 16 && second <= 31)
                    || (first == 192 && (second == 0 || second == 168))
                    || (first == 198 && (second == 18 || second == 19 || second == 51))
                    || (first == 203 && second == 0 && Byte.toUnsignedInt(bytes[2]) == 113);
        }
        return address instanceof Inet6Address && (Byte.toUnsignedInt(bytes[0]) & 0xfe) == 0xfc;
    }
}
