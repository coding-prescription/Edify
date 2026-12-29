package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import io.reactivex.Observable;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.Assert.assertSame;

public class EdifyMusicHomeTest {
    @Test
    public void usesTheExistingMusicStreamForEdifyHome() {
        assertHomeSource(true, "getMusicObserve");
    }

    @Test
    public void keepsTheExistingHomeStreamForOtherVariants() {
        assertHomeSource(false, "getHomeObserve");
    }

    private void assertHomeSource(boolean musicHome, String expectedMethod) {
        Observable<List<MediaGroup>> feed = Observable.empty();
        ContentService service = (ContentService) Proxy.newProxyInstance(
                ContentService.class.getClassLoader(),
                new Class<?>[] {ContentService.class},
                (proxy, method, args) -> {
                    if (!expectedMethod.equals(method.getName())) {
                        throw new AssertionError(method.getName());
                    }
                    return feed;
                });
        assertSame(feed, BrowsePresenter.homeRows(service, musicHome));
    }
}
