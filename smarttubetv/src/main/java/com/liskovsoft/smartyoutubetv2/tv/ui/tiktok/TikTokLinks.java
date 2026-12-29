package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TikTokLinks {
    static final String ORIGIN = "https://www.tiktok.com";
    private static final Pattern VIDEO = Pattern.compile("/@([A-Za-z0-9_.]{1,64})/video/([1-9][0-9]{0,19})/?");
    private static final int MAX_REDIRECTS = 4;
    private static final Pattern MAIN_SHORT = Pattern.compile("/t/[A-Za-z0-9]{1,64}/?");
    private static final Pattern SHORT = Pattern.compile("/(?:t/)?[A-Za-z0-9]{1,64}/?");

    interface Redirect {
        String location(URI uri) throws IOException;
    }

    static final class Post {
        final String id;
        final String creator;
        final String url;

        Post(String id, String creator) {
            this.id = id;
            this.creator = creator;
            url = ORIGIN + "/@" + creator + "/video/" + id;
        }
    }

    static final class MissingPostId extends IOException {
    }

    static Post resolve(String url, Redirect redirect) throws IOException {
        if (url == null || url.length() > 2048) throw new IllegalArgumentException();
        URI uri = URI.create(url);
        for (int hops = 0; ; hops++) {
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getRawUserInfo() != null
                    || uri.getPort() != -1 || host == null || uri.getRawPath() == null) {
                if (hops == 0) throw new IllegalArgumentException();
                throw new IOException("Invalid TikTok redirect");
            }
            boolean main = host.equalsIgnoreCase("www.tiktok.com");
            String path = uri.getRawPath();
            Matcher video = VIDEO.matcher(path);
            if (main && video.matches()) return new Post(video.group(2), video.group(1));

            boolean shortHost = host.equalsIgnoreCase("vm.tiktok.com") || host.equalsIgnoreCase("vt.tiktok.com");
            boolean shortLink = main && MAIN_SHORT.matcher(path).matches()
                    || shortHost && SHORT.matcher(path).matches();
            if (!shortLink) {
                if (main && (hops > 0 || path.matches("/@[A-Za-z0-9_.]{1,64}/video/?"))) {
                    throw new MissingPostId();
                }
                if (hops == 0) throw new IllegalArgumentException();
                throw new IOException("Invalid TikTok redirect");
            }
            if (hops == MAX_REDIRECTS) throw new IOException("Too many TikTok redirects");

            String location = redirect.location(uri);
            if (location == null || location.isEmpty() || location.length() > 2048) {
                throw new IOException("Missing TikTok redirect");
            }
            try {
                uri = uri.resolve(location);
            } catch (IllegalArgumentException error) {
                throw new IOException("Invalid TikTok redirect");
            }
        }
    }

    // Resolve once and give the validated addresses directly to the HTTP connection.
    // IPv4 only keeps all local, mapped, and transition IPv6 address space out of this resolver.
    static boolean isPublicAddress(InetAddress address) {
        if (!(address instanceof Inet4Address)) return false;
        byte[] bytes = address.getAddress();
        int first = bytes[0] & 255;
        int second = bytes[1] & 255;
        int third = bytes[2] & 255;
        return first > 0 && first < 224 && first != 10 && first != 127
                && !(first == 100 && second >= 64 && second <= 127)
                && !(first == 169 && second == 254)
                && !(first == 172 && second >= 16 && second <= 31)
                && !(first == 192 && (second == 168 || second == 0 && (third == 0 || third == 2)))
                && !(first == 198 && (second == 18 || second == 19 || second == 51 && third == 100))
                && !(first == 203 && second == 0 && third == 113);
    }
}
