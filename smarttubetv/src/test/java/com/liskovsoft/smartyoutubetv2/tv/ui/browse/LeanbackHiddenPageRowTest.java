package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import androidx.fragment.app.Fragment;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.app.RowsSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.PageRow;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class LeanbackHiddenPageRowTest {
    @Test
    public void hiddenHeadersResolveTheBootRowAndOnlySwapWhenThePageChanges() {
        BrowseSupportFragment browse = new BrowseSupportFragment();
        browse.setHeadersState(BrowseSupportFragment.HEADERS_HIDDEN);
        List<PageRow> selected = registerRecordingFactory(browse);
        ArrayObjectAdapter pages = pages();

        assertTrue(createMainFragment(browse, pages, 1));
        Fragment bootPage = browse.getMainFragment();
        assertFalse(createMainFragment(browse, pages, 1));
        assertSame(bootPage, browse.getMainFragment());
        assertTrue(createMainFragment(browse, pages, 0));
        assertNotSame(bootPage, browse.getMainFragment());
        assertEquals(Arrays.asList(pages.get(1), pages.get(0)), selected);
    }

    @Test
    public void disabledHeadersReproduceTheEmptyRowsFallbackWithoutCallingThePageFactory() {
        BrowseSupportFragment browse = new BrowseSupportFragment();
        browse.setHeadersState(BrowseSupportFragment.HEADERS_DISABLED);
        List<PageRow> selected = registerRecordingFactory(browse);
        ArrayObjectAdapter pages = pages();

        assertTrue(createMainFragment(browse, pages, 0));
        assertTrue(browse.getMainFragment() instanceof RowsSupportFragment);
        assertFalse(createMainFragment(browse, pages, 1));
        assertTrue(selected.isEmpty());
    }

    private static List<PageRow> registerRecordingFactory(BrowseSupportFragment browse) {
        List<PageRow> selected = new ArrayList<>();
        browse.getMainFragmentRegistry().registerFragment(PageRow.class,
                new BrowseSupportFragment.FragmentFactory<Fragment>() {
                    @Override
                    public Fragment createFragment(Object row) {
                        selected.add((PageRow) row);
                        return new RowsSupportFragment();
                    }
                });
        return selected;
    }

    private static ArrayObjectAdapter pages() {
        ArrayObjectAdapter adapter = new ArrayObjectAdapter(new ListRowPresenter());
        adapter.add(new PageRow(new HeaderItem(1, "Home")));
        adapter.add(new PageRow(new HeaderItem(2, "Settings")));
        return adapter;
    }

    private static boolean createMainFragment(BrowseSupportFragment browse, ObjectAdapter pages, int position) {
        return ReflectionHelpers.callInstanceMethod(browse, "createMainFragment",
                from(ObjectAdapter.class, pages), from(int.class, position));
    }
}
