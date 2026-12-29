package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import org.junit.Test;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;
import static com.liskovsoft.smartyoutubetv2.tv.ui.main.StartupTls.Result.*;

public class StartupTlsTest {
    private static class Probe implements StartupTls.Policy {
        final StringBuilder events = new StringBuilder();
        boolean enabled, available = true;
        @Override public boolean selected() { events.append("read "); return enabled; }
        @Override public boolean available() { events.append("probe "); return available; }
        @Override public int install() { events.append("install "); return 1; }
    }

    @Test public void platformPathNeverTouchesNativeLibrary() {
        Probe p = new Probe();
        StartupTls gate = new StartupTls();
        assertEquals(PLATFORM, gate.initialize(p, false));
        assertEquals(PLATFORM, gate.initialize(p, false));
        assertEquals("read ", p.events.toString());
    }

    @Test public void optedInAndLegacyUseCorrectOrder() {
        Probe p = new Probe();
        p.enabled = true;
        assertEquals(INSTALLED, new StartupTls().initialize(p, false));
        assertEquals("read probe install ", p.events.toString());
        p.events.setLength(0);
        assertEquals(INSTALLED, new StartupTls().initialize(p, true));
        assertEquals("probe read install ", p.events.toString());
    }

    @Test public void missingLibraryOrFailedRegistrationNeverSignalsInstallation() {
        Probe p = new Probe();
        p.enabled = true;
        p.available = false;
        assertEquals(UNAVAILABLE, new StartupTls().initialize(p, false));
        assertEquals("read probe ", p.events.toString());
        StartupTls gate = new StartupTls();
        Probe bad = new Probe() {
            @Override public int install() { throw new UnsatisfiedLinkError(); }
        };
        bad.enabled = true;
        assertEquals(UNAVAILABLE, gate.initialize(bad, false));
        assertEquals(UNAVAILABLE, gate.initialize(new Probe(), false));
    }

    @Test public void concurrentCallersOnlyObserveTheFinalProviderDecision() throws Exception {
        StartupTls gate = new StartupTls();
        AtomicInteger installs = new AtomicInteger();
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        Probe p = new Probe() {
            @Override public int install() {
                installs.incrementAndGet();
                started.countDown();
                try { assertTrue(release.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return 1;
            }
        };
        p.enabled = true;
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<StartupTls.Result> creator = pool.submit(() -> gate.initialize(p, false));
            assertTrue(started.await(5, TimeUnit.SECONDS));
            Future<StartupTls.Result> client = pool.submit(() -> gate.initialize(p, false));
            assertFalse(client.isDone());
            release.countDown();
            assertEquals(INSTALLED, creator.get(5, TimeUnit.SECONDS));
            assertEquals(INSTALLED, client.get(5, TimeUnit.SECONDS));
            assertEquals(1, installs.get());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }
}
