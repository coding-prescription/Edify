package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class TikTokLinksTest {
    @Test
    public void canonicalIdAndCreatorIgnoreTracking() throws Exception {
        TikTokLinks.Post post = TikTokLinks.resolve(
                "https://www.tiktok.com/@test.user/video/6718335390845095173/?utm_source=share",
                uri -> { throw new AssertionError("Canonical URLs need no network"); });
        assertEquals("6718335390845095173", post.id);
        assertEquals("test.user", post.creator);
        assertEquals("https://www.tiktok.com/@test.user/video/6718335390845095173", post.url);
    }

    @Test
    public void bothShortHostsFollowOnlyValidatedRedirects() throws Exception {
        List<String> hosts = new ArrayList<>();
        TikTokLinks.Post post = TikTokLinks.resolve("https://vm.tiktok.com/Start/", uri -> {
            hosts.add(uri.getHost());
            return hosts.size() == 1 ? "//vt.tiktok.com/Next/" :
                    "https://www.tiktok.com/@creator/video/1234567890";
        });
        assertEquals(Arrays.asList("vm.tiktok.com", "vt.tiktok.com"), hosts);
        assertEquals("1234567890", post.id);
    }

    @Test
    public void mainHostShareUrlsResolveWithOptionalSlashAndQuery() throws Exception {
        for (String suffix : new String[] {"/", "", "?_r=1&_t=ZP-9C7xY35AaFx", "/?utm_source=copy&next=a%2Fb"}) {
            String url = "https://www.tiktok.com/t/ZPF1Tp8y4" + suffix;
            TikTokLinks.Post post = TikTokLinks.resolve(url, uri -> {
                assertEquals(url, uri.toString());
                return "/@rendraardiyansyah_1/video/7557176934795332875?_r=1";
            });
            assertEquals("7557176934795332875", post.id);
        }
    }

    @Test
    public void invalidLinksAndRedirectsNeverReachTheNetwork() throws Exception {
        String[] invalid = {"http://www.tiktok.com/@test/video/123", "https://www.tiktok.com.evil.test/@test/video/123",
                "https://www.tiktok.com:443/@test/video/123", "https://test@www.tiktok.com/@test/video/123",
                "https://www.tiktok.com/@test/video/%31", "https://www.tiktok.com/@test/photo/123",
                "https://www.tiktok.com/@test/video/0", "https://127.0.0.1/@test/video/123",
                "https://www.tiktok.com/@test/video/123/extra", "https://vt.tiktok.com/../../a",
                "https://www.tiktok.com.evil.test/t/ZPF1Tp8y4/",
                "https://www-tiktok.com/t/ZPF1Tp8y4/", "https://www.tiktok.com@evil.test/t/ZPF1Tp8y4/"};
        for (String url : invalid) {
            rejects(url, () -> TikTokLinks.resolve(url,
                    uri -> { throw new AssertionError("Unexpected network request"); }));
        }
        rejectsRedirect(() -> TikTokLinks.resolve("https://vm.tiktok.com/Start/",
                uri -> {
                    if (!"vm.tiktok.com".equals(uri.getHost())) fail("Redirect was fetched");
                    return "https://169.254.169.254/private";
                }));
    }

    @Test
    public void redirectDepthIsBounded() throws Exception {
        int[] calls = {0};
        rejectsRedirect(() -> TikTokLinks.resolve("https://vm.tiktok.com/Again/",
                uri -> {
                    calls[0]++;
                    return "/Again/";
                }));
        assertEquals(4, calls[0]);
    }

    @Test
    public void dnsFilterRejectsLocalAndReservedAddresses() throws Exception {
        for (String address : new String[] {"10.0.0.3", "127.1.2.3", "169.254.169.254", "172.16.3.4",
                "192.168.1.1", "100.64.0.1", "198.18.0.1", "::1", "fc00::1", "224.0.0.1"}) {
            assertFalse(address, TikTokLinks.isPublicAddress(InetAddress.getByName(address)));
        }
        assertTrue(TikTokLinks.isPublicAddress(InetAddress.getByName("8.8.8.8")));
    }
    private static void rejectsRedirect(java.util.concurrent.Callable<TikTokLinks.Post> call) throws Exception {
        try {
            call.call();
            fail("Expected redirect failure");
        } catch (IOException expected) {
            assertFalse(expected instanceof TikTokLinks.MissingPostId);
        }
    }

    private static void rejects(String label, java.util.concurrent.Callable<TikTokLinks.Post> call) throws Exception {
        try {
            call.call();
            fail(label);
        } catch (IllegalArgumentException expected) {
            // Rejected before fetching an unsafe destination.
        }
    }
}
