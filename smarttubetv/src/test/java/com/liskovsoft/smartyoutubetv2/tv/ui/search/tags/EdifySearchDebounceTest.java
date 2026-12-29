package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class EdifySearchDebounceTest {
    private final Clock clock = new Clock();
    private final List<String> queries = new ArrayList<>();
    private final EdifySearchDebounce debounce = new EdifySearchDebounce(clock, queries::add);

    @Test
    public void waitsThreeSecondsAfterTheLastMeaningfulChange() {
        debounce.changed("amb");
        clock.advance(2500);
        debounce.changed("ambient");
        clock.advance(2999);
        assertTrue(queries.isEmpty());
        clock.advance(1);
        assertEquals(Arrays.asList("ambient"), queries);
    }

    @Test
    public void submitCancelsTimerAndRepeatedOrBlankQueriesDoNotRun() {
        debounce.changed("remix");
        debounce.submit(" remix ");
        debounce.submit("remix");
        debounce.changed(" ");
        clock.advance(4000);
        assertEquals(Arrays.asList("remix"), queries);
    }

    @Test
    public void leavingSearchCancelsPendingTextAndReturningCanReschedule() {
        debounce.changed("edit");
        debounce.cancel();
        clock.advance(3000);
        assertTrue(queries.isEmpty());
        debounce.schedule();
        clock.advance(3000);
        assertEquals(Arrays.asList("edit"), queries);
    }

    @Test
    public void anExistingRequestCancelsAnIdenticalPendingSubmission() {
        debounce.changed("ambient");
        debounce.requestStarted("ambient");
        clock.advance(4000);
        debounce.submit("ambient");
        assertTrue(queries.isEmpty());
    }

    @Test
    public void failedOrCanceledRequestCanBeRetried() {
        debounce.submit("mix");
        debounce.invalidateRequest();
        debounce.submit("mix");
        assertEquals(Arrays.asList("mix", "mix"), queries);
    }

    private static final class Clock implements EdifySearchDebounce.Scheduler {
        long time;
        long deadline;
        Runnable task;

        @Override public void schedule(Runnable task, long delay) {
            this.task = task;
            deadline = time + delay;
        }

        @Override public void cancel(Runnable task) {
            if (this.task == task) this.task = null;
        }

        void advance(long millis) {
            time += millis;
            if (task != null && time >= deadline) {
                Runnable due = task;
                task = null;
                due.run();
            }
        }
    }
}
