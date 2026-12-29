package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

/** Tracks the artwork requested for the active media item on the main thread. */
final class PlaybackArtwork<T> {
    private Request request;
    private T bitmap;

    boolean select(String mediaId, String url) {
        if (request == null ? mediaId == null : request.matches(mediaId, url)) {
            return false;
        }

        request = mediaId == null ? null : new Request(mediaId, url);
        bitmap = null;
        return true;
    }

    Request request() {
        return request;
    }

    boolean isCurrent(Request candidate) {
        return candidate != null && candidate == request;
    }

    void complete(Request candidate, T result) {
        if (isCurrent(candidate)) {
            bitmap = result;
        }
    }

    T get(String mediaId, String url) {
        return request != null && request.matches(mediaId, url) ? bitmap : null;
    }

    static final class Request {
        private final String mediaId;
        final String url;

        private Request(String mediaId, String url) {
            this.mediaId = mediaId;
            this.url = url;
        }

        private boolean matches(String mediaId, String url) {
            return this.mediaId.equals(mediaId) && this.url.equals(url);
        }
    }
}
