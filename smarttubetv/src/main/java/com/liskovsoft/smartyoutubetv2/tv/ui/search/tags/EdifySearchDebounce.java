package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;


final class EdifySearchDebounce {
    static final long DELAY_MS = 3000;

    interface Submit { void query(String text); }
    interface Scheduler {
        void schedule(Runnable task, long delay);
        void cancel(Runnable task);
    }

    private final Scheduler scheduler;
    private final Submit submit;
    private final Runnable timeout = this::submitCurrent;
    private String text = "";
    private String requested;

    EdifySearchDebounce(Scheduler scheduler, Submit submit) {
        this.scheduler = scheduler;
        this.submit = submit;
    }

    void changed(String value) {
        String query = value.trim();
        if (text.equals(query)) return;
        text = query;
        schedule();
    }

    void submit(String value) {
        cancel();
        text = value.trim();
        submitCurrent();
    }

    void schedule() {
        cancel();
        if (canSubmit()) scheduler.schedule(timeout, DELAY_MS);
    }

    void requestStarted(String query) {
        requested = query;
        if (text.equals(query)) cancel();
    }

    void invalidateRequest() {
        requested = null;
    }

    void cancel() {
        scheduler.cancel(timeout);
    }

    private boolean canSubmit() {
        return !text.isEmpty() && !text.equals(requested);
    }

    private void submitCurrent() {
        if (canSubmit()) {
            requested = text;
            submit.query(text);
        }
    }
}
