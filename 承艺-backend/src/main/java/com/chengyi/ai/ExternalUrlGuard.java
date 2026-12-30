package com.chengyi.ai;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

/**
 * ExternalUrlGuard —— 外部媒体 URL SSRF 防护校验
 * 仅允许 http/https 且禁止解析到本机、链路本地、内网私网或组播地址。
 */
final class ExternalUrlGuard {

    private ExternalUrlGuard() {
    }

    static void validate(URI uri) {
        if (uri == null || uri.getScheme() == null) {
            throw new AiException("不支持的外部资源地址");
        }
        String scheme = uri.getScheme().toLowerCase();
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new AiException("外部资源仅支持 HTTP/HTTPS 协议");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new AiException("外部资源地址缺少有效主机名");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new AiException("外部资源域名无法解析");
            }
            for (InetAddress address : addresses) {
                if (address.isAnyLocalAddress()
                        || address.isLoopbackAddress()
                        || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress()
                        || address.isMulticastAddress()
                        || isUniqueLocalIpv6(address)) {
                    throw new AiException("出于安全限制，禁止访问内网或本机地址");
                }
            }
        } catch (UnknownHostException ex) {
            throw new AiException("外部资源域名无法解析", ex);
        }
    }

    private static boolean isUniqueLocalIpv6(InetAddress address) {
        byte[] bytes = address.getAddress();
        // IPv6 Unique Local Address: fc00::/7
        return bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC;
    }
}
