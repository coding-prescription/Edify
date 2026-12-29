package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.SystemClock;
import android.util.Base64;
import android.util.JsonReader;
import android.util.JsonToken;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Dns;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class TikTokReceiver {
    static final String PATH = "/api/tiktoks";
    private static final int DEFAULT_PORT = 8765;
    private static final int MAX_HEADERS = 8192;
    private static final int MAX_BODY = 4096;
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static TikTokReceiver instance;

    private final Context context;
    private final SharedPreferences preferences;
    private final TikTokInbox inbox;
    private final LanAddress networkAddress;
    private final boolean enrichMetadata;
    private final TikTokLinks.Redirect testRedirect;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    // Only the serial listener worker resolves redirects or submits metadata jobs.
    // Opening the listening socket needs neither TLS nor the metadata queue.
    private OkHttpClient outbound;
    private TikTokMetadata metadata;

    private OkHttpClient client() {
        if (outbound == null) {
            outbound = new OkHttpClient.Builder()
                    .proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
                    .retryOnConnectionFailure(false).dns(TikTokReceiver::publicDns)
                    .callTimeout(3, TimeUnit.SECONDS).build();
        }
        return outbound;
    }

    private Object owner;
    private Session session;
    private volatile String token;
    private volatile InetAddress address;
    private volatile String status = "Receiver stopped";
    private long rateWindow;
    private int requests;

    interface LanAddress {
        InetAddress get();
    }

    public static synchronized TikTokReceiver get(Context context) {
        if (instance == null) instance = new TikTokReceiver(context.getApplicationContext());
        return instance;
    }

    private TikTokReceiver(Context context) {
        this(context, TikTokInbox.get(context), null, true, null);
    }

    TikTokReceiver(Context context, TikTokInbox inbox, LanAddress networkAddress,
                   boolean enrichMetadata, TikTokLinks.Redirect testRedirect) {
        this.context = context;
        this.inbox = inbox;
        this.networkAddress = networkAddress == null ? this::localAddress : networkAddress;
        this.enrichMetadata = enrichMetadata;
        this.testRedirect = testRedirect;
        preferences = context.getSharedPreferences("edify_tiktok_share", Context.MODE_PRIVATE);
        token = preferences.getString("pairing_token", null);
        if (token == null) regenerate();
    }

    synchronized String regenerate() {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        token = Base64.encodeToString(random, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        preferences.edit().putString("pairing_token", token).apply();
        return token;
    }

    String token() { return token; }
    String status() { return status; }
    String ip() {
        InetAddress local = address;
        return local == null ? null : local.getHostAddress();
    }
    int port() { return preferences.getInt("port", DEFAULT_PORT); }

    synchronized void setPort(int port) {
        if (port < 1024 || port > 65535 || port == port()) return;
        preferences.edit().putInt("port", port).apply();
        if (owner != null) start(owner);
    }

    public synchronized void start(Object activity) {
        stop(owner);
        owner = activity;
        Session next = new Session();
        session = next;
        status = "Looking for a local network";
        worker.execute(() -> listen(next));
    }

    public synchronized void stop(Object activity) {
        if (owner != activity || session == null) return;
        session.close();
        session = null;
        owner = null;
        address = null;
        status = "Receiver stopped";
    }

    private void listen(Session active) {
        while (!active.closed) {
            InetAddress lan = null;
            try {
                lan = networkAddress.get();
                if (lan == null) {
                    publish(active, null, "Connect the TV to home Wi-Fi or Ethernet");
                    Thread.sleep(1000);
                    continue;
                }
                try (ServerSocket server = new ServerSocket()) {
                    if (!active.attach(server)) return;
                    server.setReuseAddress(true);
                    server.bind(new InetSocketAddress(lan, port()), 4);
                    server.setSoTimeout(1000);
                    publish(active, lan, "Listening");
                    while (!active.closed && lan.equals(networkAddress.get())) {
                        try (Socket client = server.accept()) {
                            if (!active.attach(client)) return;
                            if (client.getInetAddress().isSiteLocalAddress()
                                    || lan.isLoopbackAddress() && client.getInetAddress().isLoopbackAddress()) {
                                serve(active, client);
                            }
                        } catch (SocketTimeoutException ignored) {
                            // Recheck the LAN address even when no clients connect.
                        }
                    }
                }
            } catch (IOException | SecurityException error) {
                publish(active, lan, "Receiver unavailable on this port");
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private synchronized void publish(Session active, InetAddress lan, String state) {
        if (active == session) {
            address = lan;
            status = state;
        }
    }

    private InetAddress localAddress() {
        if (Build.VERSION.SDK_INT < 23) return null;
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return null;
        Network network = manager.getActiveNetwork();
        if (network == null) return null;
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        if (capabilities == null || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                || !(capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return null;
        LinkProperties properties = manager.getLinkProperties(network);
        if (properties != null) {
            for (LinkAddress link : properties.getLinkAddresses()) {
                InetAddress candidate = link.getAddress();
                if (candidate instanceof Inet4Address && candidate.isSiteLocalAddress()) return candidate;
            }
        }
        return null;
    }

    private void serve(Session active, Socket client) {
        try {
            client.setSoTimeout(1500);
            if (!allowRequest()) {
                fail(client, 429, "Too many requests");
                return;
            }
            InputStream input = new BufferedInputStream(client.getInputStream());
            RequestReader reader = new RequestReader(input);
            String[] request = reader.line().split(" ", -1);
            if (request.length != 3 || !("HTTP/1.0".equals(request[2]) || "HTTP/1.1".equals(request[2]))) {
                throw new IllegalArgumentException();
            }
            if (!"POST".equals(request[0])) {
                fail(client, 405, "Use POST");
                return;
            }
            if (!PATH.equals(request[1])) {
                fail(client, 404, "Endpoint not found");
                return;
            }
            Map<String, String> headers = reader.headers();
            String authorization = headers.get("authorization");
            String presentedToken = token;
            if (authorization == null || !MessageDigest.isEqual(authorization.getBytes(UTF8),
                    ("Bearer " + presentedToken).getBytes(UTF8))) {
                fail(client, 401, "Invalid pairing token");
                return;
            }
            String type = headers.get("content-type");
            if (type == null || !"application/json".equalsIgnoreCase(type.split(";", 2)[0].trim())) {
                fail(client, 415, "Use application/json");
                return;
            }
            String lengthHeader = headers.get("content-length");
            if (headers.containsKey("transfer-encoding") || lengthHeader == null || !lengthHeader.matches("[0-9]{1,9}")) {
                fail(client, 400, "A valid Content-Length is required");
                return;
            }
            int length = Integer.parseInt(lengthHeader);
            if (length > MAX_BODY) {
                fail(client, 413, "Request body is too large");
                return;
            }
            String url = readUrl(reader, length);
            if (url == null) {
                fail(client, 400, "Missing JSON url field");
                return;
            }
            TikTokLinks.Post post;
            try {
                post = TikTokLinks.resolve(url, testRedirect == null
                        ? uri -> location(active, uri.toASCIIString()) : testRedirect);
            } catch (IllegalArgumentException error) {
                fail(client, 400, "Unsupported HTTPS TikTok URL format");
                return;
            } catch (TikTokLinks.MissingPostId error) {
                fail(client, 422, "TikTok URL has no canonical video post ID");
                return;
            } catch (IOException error) {
                fail(client, 422, "Could not resolve TikTok share link");
                return;
            }
            boolean added;
            synchronized (this) {
                if (session != active) return;
                if (!presentedToken.equals(token)) {
                    fail(client, 401, "Pairing token changed");
                    return;
                }
                added = inbox.add(post);
            }
            if (added && enrichMetadata) {
                if (metadata == null) metadata = new TikTokMetadata(client());
                metadata.fetch(inbox, post);
            }
            send(client, 200, true, added ? "added" : "duplicate",
                    added ? "TikTok added to Edify" : "TikTok is already saved");
        } catch (SocketTimeoutException error) {
            failQuietly(client, 408, "Request timed out");
        } catch (JSONException error) {
            failQuietly(client, 400, "Malformed JSON request body");
        } catch (IllegalArgumentException error) {
            failQuietly(client, 400, "Malformed HTTP request");
        } catch (RuntimeException error) {
            failQuietly(client, 500, "Could not save TikTok");
        } catch (IOException ignored) {
            // The connection was closed or the client disconnected.
        }
    }

    private static String readUrl(RequestReader reader, int length) throws JSONException, IOException {
        byte[] bytes = new byte[length];
        for (int index = 0; index < length; index++) bytes[index] = (byte) reader.read();
        String json;
        try {
            json = UTF8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (java.nio.charset.CharacterCodingException invalid) {
            throw new JSONException("Invalid UTF-8");
        }
        try (JsonReader parser = new JsonReader(new StringReader(json))) {
            parser.beginObject();
            String url = null;
            while (parser.hasNext()) {
                if ("url".equals(parser.nextName())) {
                    if (url != null) throw new JSONException("Duplicate url field");
                    if (parser.peek() == JsonToken.STRING) {
                        url = parser.nextString();
                    } else {
                        parser.skipValue();
                        url = "";
                    }
                } else {
                    parser.skipValue();
                }
            }
            parser.endObject();
            if (parser.peek() != JsonToken.END_DOCUMENT) throw new JSONException("Trailing JSON");
            return url;
        } catch (IllegalStateException | IOException error) {
            throw new JSONException("Invalid JSON");
        }
    }

    private boolean allowRequest() {
        long now = SystemClock.elapsedRealtime();
        if (now - rateWindow >= 60_000) {
            requests = 0;
            rateWindow = now;
        }
        return requests++ < 24;
    }

    private String location(Session active, String url) throws IOException {
        Call call = client().newCall(new Request.Builder().url(url).get().build());
        if (!active.attach(call)) throw new IOException("Receiver stopped");
        try (Response response = call.execute()) {
            int code = response.code();
            return code == 301 || code == 302 || code == 303 || code == 307 || code == 308
                    ? response.header("Location") : null;
        } finally {
            active.clear(call);
        }
    }

    private static List<InetAddress> publicDns(String host) throws UnknownHostException {
        List<InetAddress> allowed = new ArrayList<>();
        for (InetAddress candidate : Dns.SYSTEM.lookup(host)) {
            if (TikTokLinks.isPublicAddress(candidate)) allowed.add(candidate);
        }
        if (allowed.isEmpty()) throw new UnknownHostException("No public TikTok address");
        return allowed;
    }

    private static void failQuietly(Socket socket, int code, String message) {
        try {
            fail(socket, code, message);
        } catch (IOException ignored) {
            // The peer may already have disconnected.
        }
    }

    private static void fail(Socket socket, int code, String message) throws IOException {
        send(socket, code, false, "error", message);
    }

    private static void send(Socket socket, int code, boolean ok, String status, String message) throws IOException {
        byte[] body = ("{\"ok\":" + ok + ",\"status\":" + JSONObject.quote(status)
                + ",\"message\":" + JSONObject.quote(message) + "}").getBytes(UTF8);
        String head = "HTTP/1.1 " + code + (ok ? " OK" : " Error") + "\r\nContent-Type: application/json\r\n"
                + "Connection: close\r\nCache-Control: no-store\r\n"
                + (code == 405 ? "Allow: POST\r\n" : "")
                + "Content-Length: " + body.length + "\r\n\r\n";
        socket.getOutputStream().write(head.getBytes(UTF8));
        socket.getOutputStream().write(body);
    }

    private static final class RequestReader {
        final InputStream input;
        final long deadline = SystemClock.elapsedRealtime() + 3000;
        int headerBytes;

        RequestReader(InputStream input) { this.input = input; }

        int read() throws IOException {
            if (SystemClock.elapsedRealtime() > deadline) throw new SocketTimeoutException();
            int value = input.read();
            if (value == -1) throw new IllegalArgumentException();
            return value;
        }

        String line() throws IOException {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            while (++headerBytes <= MAX_HEADERS) {
                int value = read();
                if (value == '\r' && read() == '\n') return bytes.toString("US-ASCII");
                if (value < 32 || value >= 127) throw new IllegalArgumentException();
                bytes.write(value);
            }
            throw new IllegalArgumentException();
        }

        Map<String, String> headers() throws IOException {
            Map<String, String> values = new HashMap<>();
            for (String line = line(); !line.isEmpty(); line = line()) {
                int colon = line.indexOf(':');
                if (colon < 1) throw new IllegalArgumentException();
                String key = line.substring(0, colon).toLowerCase(Locale.US);
                if (!key.matches("[a-z0-9-]+") || values.put(key, line.substring(colon + 1).trim()) != null) {
                    throw new IllegalArgumentException();
                }
            }
            return values;
        }
    }

    private static final class Session {
        volatile boolean closed;
        private ServerSocket server;
        private Socket client;
        private Call call;

        synchronized boolean attach(ServerSocket socket) {
            if (closed) return false;
            server = socket;
            return true;
        }

        synchronized boolean attach(Socket socket) {
            if (closed) return false;
            client = socket;
            return true;
        }

        synchronized boolean attach(Call request) {
            if (closed) return false;
            call = request;
            return true;
        }

        synchronized void clear(Call request) {
            if (call == request) call = null;
        }

        synchronized void close() {
            closed = true;
            if (call != null) call.cancel();
            try {
                if (server != null) server.close();
            } catch (IOException ignored) {
                // The server may already be closed.
            }
            try {
                if (client != null) client.close();
            } catch (IOException ignored) {
                // The client may already be closed.
            }
        }
    }
}
