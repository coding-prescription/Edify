package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.Charset;
import java.util.UUID;

import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, application = android.app.Application.class,
        shadows = TikTokInboxReceiverTest.SQLiteDefaults.class)
public class TikTokInboxReceiverTest {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final String BODY = "{\"url\":\"https://www.tiktok.com/@test/video/123\"}";

    @Test public void pairingDoesNotAllocateNetworkClientOrMetadataQueue() {
        Context context = RuntimeEnvironment.getApplication();
        try (TikTokInbox inbox = new TikTokInbox(context)) {
            TikTokReceiver receiver = new TikTokReceiver(context, inbox, () -> null, true, null);
            assertNull(ReflectionHelpers.getField(receiver, "outbound"));
            assertNull(ReflectionHelpers.getField(receiver, "metadata"));
            Object first = ReflectionHelpers.callInstanceMethod(receiver, "client");
            assertNotNull(first);
            assertSame(first, ReflectionHelpers.callInstanceMethod(receiver, "client"));
            assertNull(ReflectionHelpers.getField(receiver, "metadata"));
        }
    }

    @Test
    public void privateInboxPersistsAndRejectsDuplicates() {
        Context context = RuntimeEnvironment.getApplication();
        TikTokLinks.Post post = new TikTokLinks.Post("123", "test");
        try (TikTokInbox initial = new TikTokInbox(context)) {
            assertTrue(initial.add(post));
        }
        try (TikTokInbox reopened = new TikTokInbox(context)) {
            assertFalse(reopened.add(new TikTokLinks.Post("123", "other")));
            assertTrue(reopened.add(new TikTokLinks.Post("456", "other")));
        }
    }

    @Test
    public void receiverServesTheShortcutContractOnlyForTheActiveOwner() throws Exception {
        Context application = RuntimeEnvironment.getApplication();
        String suffix = UUID.randomUUID().toString();
        Context testContext = new ContextWrapper(application) {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return super.getSharedPreferences(name + suffix, mode);
            }
        };
        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        int port;
        try (ServerSocket reserve = new ServerSocket(0, 1, loopback)) {
            port = reserve.getLocalPort();
        }
        Object owner = new Object();
        try (TikTokInbox inbox = new TikTokInbox(testContext)) {
            TikTokReceiver receiver = new TikTokReceiver(testContext, inbox, () -> loopback, false, uri -> {
                switch (uri.getRawPath()) {
                    case "/t/ZPF1Tp8y4/":
                        return "/@rendraardiyansyah_1/video/7557176934795332875?_r=1";
                    case "/t/NoRedirect/":
                        return null;
                    case "/t/NoPost/":
                        return "/@creator/video/";
                    default:
                        throw new AssertionError("Unexpected redirect request");
                }
            });
            receiver.setPort(port);
            receiver.start(owner);
            try {
                for (int attempt = 0; attempt < 100 && !"Listening".equals(receiver.status()); attempt++) {
                    Thread.sleep(20);
                }
                assertEquals("Listening", receiver.status());
                assertResponse(exchange(port, "GET", receiver.token(), BODY), 405, "\"status\":\"error\"");
                assertResponse(exchange(port, "POST", null, BODY), 401, "Invalid pairing token");
                assertResponse(exchange(port, "POST", "wrong", BODY), 401, "Invalid pairing token");
                assertResponse(exchange(port, "POST", receiver.token(), "{url:'invalid'}"), 400, "Malformed JSON");
                assertResponse(exchange(port, "POST", receiver.token(), BODY + " true"), 400, "Malformed JSON");
                assertResponse(exchange(port, "POST", receiver.token(), "{\"other\":true}"), 400, "Missing JSON url field");
                assertResponse(exchange(port, "POST", receiver.token(), "{\"url\":123}"), 400, "Unsupported HTTPS");
                String share = " \r\n{ \n \"url\" : \"https:\\/\\/www.tiktok.com\\/t\\/ZPF1Tp8y4\\/\" }\t";
                assertResponse(exchange(port, "POST", receiver.token(), share), 200, "\"status\":\"added\"");
                String shareWithMetadata = share.replace("}", ", \"metadata\": {\"source\": \"Shortcuts\"}}");
                assertResponse(exchange(port, "POST", receiver.token(), shareWithMetadata), 200,
                        "\"status\":\"duplicate\"");
                assertResponse(exchange(port, "POST", receiver.token(),
                        share.replace("www.tiktok.com", "www.tiktok.com.evil.test")), 400, "Unsupported HTTPS");
                assertResponse(exchange(port, "POST", receiver.token(),
                        share.replace("ZPF1Tp8y4", "NoRedirect")), 422, "Could not resolve TikTok share link");
                assertResponse(exchange(port, "POST", receiver.token(),
                        share.replace("ZPF1Tp8y4", "NoPost")), 422, "no canonical video post ID");
                assertResponse(exchange(port, "POST", receiver.token(), BODY), 200,
                        "{\"ok\":true,\"status\":\"added\",\"message\":\"TikTok added to Edify\"}");
                receiver.stop(new Object());
                assertResponse(exchange(port, "POST", receiver.token(), BODY), 200,
                        "{\"ok\":true,\"status\":\"duplicate\",\"message\":\"TikTok is already saved\"}");
                String stale = receiver.token();
                receiver.regenerate();
                assertResponse(exchange(port, "POST", stale, BODY), 401, "Invalid pairing token");
            } finally {
                receiver.stop(owner);
            }
            assertNull(receiver.ip());
            try {
                exchange(port, "POST", receiver.token(), BODY);
                fail("Receiver remained available after its owner stopped");
            } catch (java.io.IOException expected) {
                // The foreground listener has been closed.
            }
        }
    }

    private static String exchange(int port, String method, String token, String body) throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 1000);
            socket.setSoTimeout(3000);
            String request = method + " /api/tiktoks HTTP/1.1\r\nHost: localhost\r\n"
                    + (token == null ? "" : "Authorization: Bearer " + token + "\r\n")
                    + "Content-Type: application/json\r\nContent-Length: " + body.getBytes(UTF8).length
                    + "\r\n\r\n" + body;
            socket.getOutputStream().write(request.getBytes(UTF8));
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            InputStream input = socket.getInputStream();
            byte[] bytes = new byte[1024];
            int size;
            while ((size = input.read(bytes)) != -1) response.write(bytes, 0, size);
            return response.toString("UTF-8");
        }
    }

    private static void assertResponse(String response, int code, String body) {
        assertTrue(response, response.startsWith("HTTP/1.1 " + code + " "));
        assertTrue(response, response.contains("\r\n\r\n") && response.substring(response.indexOf("\r\n\r\n") + 4)
                .contains(body));
    }
    // Robolectric's legacy resource loader cannot resolve SQLite's framework defaults.
    @Implements(className = "android.database.sqlite.SQLiteGlobal", isInAndroidSdk = false)
    public static class SQLiteDefaults {
        @Implementation public static String getDefaultJournalMode() { return "DELETE"; }
        @Implementation public static String getDefaultSyncMode() { return "FULL"; }
        @Implementation public static int getJournalSizeLimit() { return 524288; }
        @Implementation public static int getIdleConnectionTimeout() { return 30000; }
        @Implementation public static int getWALAutoCheckpoint() { return 100; }
        @Implementation public static int getWALConnectionPoolSize() { return 4; }
        @Implementation public static String getWALSyncMode() { return "NORMAL"; }
    }
}
