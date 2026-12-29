package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.fragment.app.Fragment;
import androidx.leanback.widget.VerticalGridView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.LocalPlaylistsFragment;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog.ErrorDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings.SettingsGridFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.LocalLikesFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.VideoRowsFragment;

import org.junit.Rule;
import org.junit.Test;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

public class EdifyBrowseAttachmentTest {
    @Rule
    public final ActivityTestRule<BrowseActivity> activity =
            new ActivityTestRule<>(BrowseActivity.class, false, false);

    @Test
    public void hiddenHeadersAttachRealPagesAndKeepTheDockBelowCenteredTabs() {
        BrowseActivity host = activity.launchActivity(null);
        BrowseFragment browse = onMain(() ->
                (BrowseFragment) host.getSupportFragmentManager().findFragmentById(R.id.main_frame));
        assertNotNull(browse);
        int boot = onMain(() -> SidebarService.instance(host).getBootSectionId());
        await("saved boot destination attached (Home on a fresh profile)",
                () -> hasAttachedPage(host, browse, boot, Fragment.class));
        onMain(() -> assertBounds(browse));

        selectTab(browse, MediaGroup.TYPE_HOME);
        await("Home page attached", () -> hasAttachedPage(host, browse, MediaGroup.TYPE_HOME, VideoRowsFragment.class));
        onMain(() -> {
            View inactiveTab = tab(browse, BrowseSection.ID_LOCAL_LIKES);
            assertTrue(inactiveTab.requestFocus());
            press(inactiveTab, KeyEvent.KEYCODE_DPAD_DOWN);
            assertFalse(inactiveTab.hasFocus());
        });
        assertTrue(onMain(() -> hasAttachedPage(host, browse, MediaGroup.TYPE_HOME, VideoRowsFragment.class)));
        onMain(() -> {
            View liked = tab(browse, BrowseSection.ID_LOCAL_LIKES);
            assertTrue(liked.requestFocus());
            press(liked, KeyEvent.KEYCODE_DPAD_CENTER);
        });
        await("Local library attached",
                () -> hasAttachedPage(host, browse, BrowseSection.ID_LOCAL_LIKES, LocalLikesFragment.class));
        onMain(() -> {
            View tab = tab(browse, BrowseSection.ID_LOCAL_LIKES);
            assertTrue(tab.requestFocus());
            press(tab, KeyEvent.KEYCODE_DPAD_UP);
            assertFalse(browse.getMainFragment().requireView().findViewById(R.id.edify_local_sort).hasFocus());
            assertTrue(tab.requestFocus());
            tab.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN));
        });
        await("First song or empty-library Sort by focused", () -> {
            View library = browse.getMainFragment().getView();
            if (library == null) return false;
            View focused = library.findFocus();
            if (focused == null) return false;
            if (library.findViewById(R.id.edify_local_empty).isShown()) {
                return focused.getId() == R.id.edify_local_sort;
            }
            return focused.getId() == R.id.edify_local_song
                    && ((VerticalGridView) library.findViewById(R.id.browse_grid))
                    .getSelectedPosition() == 0;
        });

        onMain(() -> {
            View library = browse.getMainFragment().requireView();
            View focused = library.findFocus();
            assertNotNull(focused);
            boolean empty = library.findViewById(R.id.edify_local_empty).isShown();
            if (empty) {
                assertFalse(library.findViewById(R.id.edify_likes_play).isEnabled());
                assertFalse(library.findViewById(R.id.edify_likes_shuffle).isEnabled());
                press(focused, KeyEvent.KEYCODE_DPAD_RIGHT);
                View search = library.findViewById(R.id.edify_local_empty_search);
                assertTrue(search.hasFocus());
                press(search, KeyEvent.KEYCODE_DPAD_UP);
            } else {
                View heart = focused.findViewById(R.id.edify_local_heart);
                press(focused, KeyEvent.KEYCODE_DPAD_RIGHT);
                assertTrue(heart.hasFocus());
                press(heart, KeyEvent.KEYCODE_DPAD_LEFT);
                assertTrue(focused.hasFocus());
                press(focused, KeyEvent.KEYCODE_DPAD_LEFT);
            }
            assertTrue(library.findViewById(R.id.edify_local_sort).hasFocus());
        });

        selectTab(browse, MediaGroup.TYPE_USER_PLAYLISTS);
        // Signed-out profiles can use the existing account/error destination in place of playlist rows.
        await("Playlists destination attached",
                () -> hasAttachedPage(host, browse, MediaGroup.TYPE_USER_PLAYLISTS, VideoRowsFragment.class));
        onMain(() -> assertBounds(browse));
        onMain(() -> {
            ViewGroup tabs = browse.requireView().findViewById(R.id.edify_navigation_tabs);
            assertEquals(4, tabs.getChildCount());
            View band = browse.requireView().findViewById(R.id.edify_header_band);
            View gear = band.findViewById(R.id.edify_settings_utility);
            View profile = band.findViewById(R.id.account_orb);
            assertEquals(gear.getWidth(), profile.getWidth());
            assertEquals(gear.getHeight(), profile.getHeight());
            assertTrue(gear.getRight() <= profile.getLeft());
            View edge = tabs.getChildAt(tabs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? 0 : 3);
            assertTrue(edge.requestFocus());
            press(edge, KeyEvent.KEYCODE_DPAD_RIGHT);
            assertTrue(gear.hasFocus());
            assertFalse(gear.isSelected());
            press(gear, KeyEvent.KEYCODE_DPAD_RIGHT);
            assertTrue(profile.hasFocus());
            press(profile, KeyEvent.KEYCODE_DPAD_LEFT);
            assertTrue(gear.hasFocus());
            press(gear, KeyEvent.KEYCODE_DPAD_LEFT);
            assertTrue(edge.hasFocus());
            assertNull(browse.getTitleView().findViewById(R.id.exit_pip));
            assertNull(browse.getTitleView().findViewById(R.id.pip_title));
            browse.getTitleView().onWindowFocusChanged(true);
            assertNull(browse.getTitleView().findViewById(R.id.exit_pip));
            browse.getTitleView().setVisibility(View.VISIBLE);
            assertEquals(View.GONE, browse.getTitleView().getVisibility());
            assertTrue(gear.requestFocus());
            press(gear, KeyEvent.KEYCODE_DPAD_CENTER);
        });
        await("Settings grid attached",
                () -> hasAttachedPage(host, browse, MediaGroup.TYPE_SETTINGS, SettingsGridFragment.class));
        onMain(() -> {
            assertBounds(browse);
            SettingsGridFragment settings = (SettingsGridFragment) browse.getMainFragment();
            assertTrue(settings.getBrowseGrid().getPaddingTop() > 0);
            View gear = browse.requireView().findViewById(R.id.edify_settings_utility);
            assertSame(gear, browse.activeNavigationTab());
            assertTrue(gear.isSelected());
            assertTrue(gear.requestFocus());
            press(gear, KeyEvent.KEYCODE_DPAD_DOWN);
            assertTrue(settings.requireView().hasFocus());
            assertSame(gear, settings.getBrowseGrid().findFocus().focusSearch(View.FOCUS_UP));
        });

        View sharedBand = onMain(() -> browse.requireView().findViewById(R.id.edify_header_band));
        selectTab(browse, EdifyHorizontalNavigation.SEARCH);
        await("Search shares the existing Browse header and has an active tab",
                () -> host.findViewById(R.id.edify_search_dock).isShown()
                        && tab(browse, EdifyHorizontalNavigation.SEARCH).isSelected());
        onMain(() -> {
            assertSame(sharedBand, browse.requireView().findViewById(R.id.edify_header_band));
            assertSearchBounds(host);
            View search = tab(browse, EdifyHorizontalNavigation.SEARCH);
            assertTrue(search.requestFocus());
            press(search, KeyEvent.KEYCODE_DPAD_DOWN);
            android.widget.EditText editor = host.findViewById(R.id.lb_search_text_editor);
            assertTrue(editor.hasFocus());
            assertEquals(View.GONE, host.findViewById(R.id.lb_search_bar_speech_orb).getVisibility());
            press(editor, KeyEvent.KEYCODE_DPAD_UP);
            assertTrue(search.hasFocus());
            String longQuery = new String(new char[200]).replace('\0', 'a');
            editor.setText(longQuery);
            editor.setSelection(160, 180);
            editor.getText().replace(160, 180, "edited");
            assertEquals(longQuery.substring(0, 160) + "edited" + longQuery.substring(180), editor.getText().toString());
            editor.setText("Test query");
            assertEquals(View.GONE, host.findViewById(R.id.edify_recent_search_shelf).getVisibility());
            editor.setText("");
            assertTrue(host.findViewById(R.id.edify_recent_search_shelf).isShown());
            host.onBackPressed();
        });
        await("Previous destination restored", () -> !host.findViewById(R.id.edify_search_dock).isShown()
                && browse.activeNavigationTab().hasFocus());
    }

    @Test
    public void changingModesFromHomeActivatesPlaylistsAndReusesThePage() {
        BrowseActivity host = activity.launchActivity(null);
        BrowseFragment browse = onMain(() ->
                (BrowseFragment) host.getSupportFragmentManager().findFragmentById(R.id.main_frame));
        LocalPlaylists.Mode original = onMain(() -> LocalPlaylists.Mode.read(host));
        try {
            selectTab(browse, MediaGroup.TYPE_HOME);
            await("Home attached", () -> hasAttachedPage(host, browse, MediaGroup.TYPE_HOME, VideoRowsFragment.class));
            onMain(() -> BrowsePresenter.instance(host).changePlaylistLibraryMode(LocalPlaylists.Mode.LOCAL));
            await("Playlists activated from Home", () ->
                    hasAttachedPage(host, browse, MediaGroup.TYPE_USER_PLAYLISTS, LocalPlaylistsFragment.class));
            Fragment page = onMain(browse::getMainFragment);
            for (LocalPlaylists.Mode mode : new LocalPlaylists.Mode[]{LocalPlaylists.Mode.ACCOUNT,
                    LocalPlaylists.Mode.MERGE, LocalPlaylists.Mode.LOCAL, LocalPlaylists.Mode.MERGE,
                    LocalPlaylists.Mode.ACCOUNT, LocalPlaylists.Mode.LOCAL}) {
                onMain(() -> BrowsePresenter.instance(host).changePlaylistLibraryMode(mode));
                assertTrue(onMain(() -> browse.getMainFragment() == page && LocalPlaylists.Mode.read(host) == mode));
            }
        } finally {
            onMain(() -> original.save(host));
        }
    }

    @Test
    public void savedSettingsCannotOverrideEdifyAudioBackgroundOrPurpleTheme() {
        BrowseActivity host = activity.launchActivity(null);
        onMain(() -> {
            com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData player =
                    com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData.instance(host);
            com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData general =
                    com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData.instance(host);
            com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData ui =
                    com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.instance(host);
            player.setFormat(com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem.VIDEO_AUTO);
            player.setTempVideoFormat(com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem.VIDEO_AUTO);
            assertSame(com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem.NO_VIDEO,
                    player.getFormat(com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem.TYPE_VIDEO));
            assertNull(player.getTempVideoFormat());
            player.setBackgroundMode(com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData.BACKGROUND_MODE_PIP);
            general.setBackgroundPlaybackShortcut(com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME);
            ui.setColorScheme(ui.getColorSchemes().get(1));
            assertEquals(com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData.BACKGROUND_MODE_SOUND, player.getBackgroundMode());
            assertEquals(com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK,
                    general.getBackgroundPlaybackShortcut());
            assertSame(ui.getColorSchemes().get(0), ui.getColorScheme());
        });
    }

    @Test
    public void centeredConfirmationOnlyCommitsOnItsConfirmButton() {
        BrowseActivity host = activity.launchActivity(null);
        java.util.concurrent.atomic.AtomicInteger clears = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger deletes = new java.util.concurrent.atomic.AtomicInteger();
        onMain(() -> {
            android.app.Dialog dialog = com.liskovsoft.smartyoutubetv2.common.utils.EdifyConfirmationDialog.show(
                    host, "Clear recent searches?", null, R.string.edify_recent_confirm_clear, clears::incrementAndGet);
            assertEquals(android.view.Gravity.CENTER, dialog.getWindow().getAttributes().gravity);
            assertTrue((dialog.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0);
            View undo = dialog.getWindow().getDecorView().findFocus();
            assertEquals("Undo", ((android.widget.Button) undo).getText().toString());
            undo.performClick();
            assertEquals(0, clears.get());

            dialog = com.liskovsoft.smartyoutubetv2.common.utils.EdifyConfirmationDialog.show(
                    host, "Delete playlist?", "Test playlist", android.R.string.ok, deletes::incrementAndGet);
            dialog.onBackPressed();
            assertEquals(0, deletes.get());

            dialog = com.liskovsoft.smartyoutubetv2.common.utils.EdifyConfirmationDialog.show(
                    host, "Clear recent searches?", null, R.string.edify_recent_confirm_clear, clears::incrementAndGet);
            View confirm = dialog.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT);
            assertNotNull(confirm);
            confirm.performClick();
            confirm.performClick();
            assertEquals(1, clears.get());
        });
    }

    @Test
    public void localCatalogHasNoStickyHeadingAfterModeChanges() {
        BrowseActivity host = activity.launchActivity(null);
        BrowseFragment browse = onMain(() ->
                (BrowseFragment) host.getSupportFragmentManager().findFragmentById(R.id.main_frame));
        LocalPlaylists.Mode original = onMain(() -> LocalPlaylists.Mode.read(host));
        LocalPlaylists store = LocalPlaylists.get(host);
        long playlist = store.create("Edify heading test " + SystemClock.uptimeMillis()).blockingGet();
        try {
            for (LocalPlaylists.Mode mode : new LocalPlaylists.Mode[]{
                    LocalPlaylists.Mode.LOCAL, LocalPlaylists.Mode.MERGE, LocalPlaylists.Mode.LOCAL}) {
                onMain(() -> BrowsePresenter.instance(host).changePlaylistLibraryMode(mode));
                await("local catalog attached without sticky heading", () ->
                        browse.getMainFragment() instanceof LocalPlaylistsFragment
                                && countShownLabels(browse.getMainFragment().getView(),
                                host.getString(R.string.edify_local_playlists)) == 0);
                onMain(() -> ((LocalPlaylistsFragment) browse.getMainFragment()).refreshMode(true));
                await("no sticky local heading after refresh", () -> countShownLabels(
                        browse.getMainFragment().getView(), host.getString(R.string.edify_local_playlists)) == 0);
            }
        } finally {
            store.delete(playlist).blockingGet();
            onMain(() -> original.save(host));
        }
    }

    private static int countShownLabels(View view, String text) {
        if (view == null || !view.isShown()) return 0;
        if (view instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView) view).getText())) {
            return 1;
        }
        if (!(view instanceof ViewGroup)) return 0;
        ViewGroup group = (ViewGroup) view;
        int count = 0;
        for (int i = 0; i < group.getChildCount(); i++) count += countShownLabels(group.getChildAt(i), text);
        return count;
    }

    private static boolean hasAttachedPage(BrowseActivity host, BrowseFragment browse, int id,
                                           Class<? extends Fragment> type) {
        BrowseSection section = BrowsePresenter.instance(host).getCurrentSection();
        Fragment attached = browse.getChildFragmentManager().findFragmentById(R.id.scale_frame);
        View view = attached == null ? null : attached.getView();
        return !browse.isShowingHeaders() && section != null && section.getId() == id
                && attached == browse.getMainFragment()
                && (type.isInstance(attached)
                    || ((id == MediaGroup.TYPE_USER_PLAYLISTS || id == MediaGroup.TYPE_HOME)
                        && attached instanceof ErrorDialogFragment))
                && view != null && view.isShown() && view.getWidth() > 0 && view.getHeight() > 0;
    }

    private static void assertBounds(BrowseFragment browse) {
        View root = browse.requireView();
        View strip = root.findViewById(R.id.edify_horizontal_navigation);
        View dock = root.findViewById(R.id.browse_container_dock);
        View band = root.findViewById(R.id.edify_header_band);
        assertEquals(View.GONE, root.findViewById(R.id.browse_headers_dock).getVisibility());
        assertTrue(band.getTop() < band.getBottom());
        assertEquals(band.getWidth(), strip.getLeft() + strip.getRight());
        int section = BrowsePresenter.instance(browse.requireContext()).getCurrentSection().getId();
        assertEquals(root.getResources().getDimensionPixelSize(BrowseFragment.contentGapResource(section)),
                dock.getTop() - band.getBottom());
        assertEquals(band.getWidth(), dock.getWidth());
        assertTrue(dock.getHeight() > strip.getHeight());
        ViewGroup tabs = root.findViewById(R.id.edify_navigation_tabs);
        View first = tabs.getChildAt(0);
        View last = first;
        for (int i = 1; i < tabs.getChildCount(); i++) {
            if (tabs.getChildAt(i).getVisibility() == View.VISIBLE) last = tabs.getChildAt(i);
        }
        int viewport = strip.getWidth() - strip.getPaddingLeft() - strip.getPaddingRight();
        if (tabs.getWidth() <= viewport) {
            int center = (Math.min(first.getLeft(), last.getLeft()) + Math.max(first.getRight(), last.getRight())) / 2;
            assertTrue(Math.abs(center - tabs.getWidth() / 2) <= 1);
        } else {
            assertTrue(strip.canScrollHorizontally(1) || strip.canScrollHorizontally(-1));
        }
    }

    private static void assertSearchBounds(android.app.Activity search) {
        View bar = search.findViewById(R.id.lb_search_bar);
        View field = search.findViewById(R.id.lb_search_bar_items);
        View settings = search.findViewById(R.id.search_settings_orb);
        View results = search.findViewById(R.id.lb_results_frame);
        float density = search.getResources().getDisplayMetrics().density;
        float halo = 5.2f * density * 1.06f;
        float horizontal = field.getWidth() * .03f + halo;
        float vertical = field.getHeight() * .03f + halo;
        assertTrue(field.getWidth() > 0);
        assertEquals(field.getLeft(), bar.getWidth() - field.getRight(), 1);
        assertTrue(field.getTop() >= vertical && bar.getHeight() - field.getBottom() >= vertical);
        assertTrue(settings.getLeft() >= field.getRight() + horizontal
                || settings.getRight() <= field.getLeft() - horizontal);
        assertNull(bar.findViewById(R.id.lb_search_bar_search_orb));
        android.widget.EditText editor = field.findViewById(R.id.lb_search_text_editor);
        assertEquals(View.TEXT_ALIGNMENT_CENTER, editor.getTextAlignment());
        assertEquals(android.view.Gravity.CENTER, editor.getGravity());
        android.widget.LinearLayout shelf = search.findViewById(R.id.edify_recent_search_shelf);
        assertEquals(android.view.Gravity.CENTER, ((android.widget.TextView) shelf.getChildAt(0)).getGravity());
        View line = shelf.getChildAt(1);
        assertFalse(line.isFocusable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, line.getImportantForAccessibility());
        View header = search.findViewById(R.id.edify_header_band);
        int[] headerPosition = new int[2];
        int[] fieldPosition = new int[2];
        header.getLocationOnScreen(headerPosition);
        field.getLocationOnScreen(fieldPosition);
        assertEquals(search.getResources().getDimensionPixelSize(R.dimen.edify_integrated_search_gap),
                fieldPosition[1] - headerPosition[1] - header.getHeight() - field.getTop());
        assertEquals(search.getResources().getDimensionPixelSize(R.dimen.edify_integrated_search_results_gap),
                results.getTop() - bar.getBottom());
    }

    private static View tab(BrowseFragment browse, int section) {
        ViewGroup tabs = browse.requireView().findViewById(R.id.edify_navigation_tabs);
        return tabs.findViewWithTag(section);
    }

    private static void press(View target, int key) {
        target.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
        target.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
    }

    private static void selectTab(BrowseFragment browse, int section) {
        onMain(() -> assertTrue(tab(browse, section).performClick()));
    }

    private interface Condition {
        boolean isTrue();
    }

    private static void await(String label, Condition condition) {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        do {
            if (onMain(condition::isTrue)) return;
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        fail(label);
    }

    private static void onMain(Runnable action) {
        onMain(() -> {
            action.run();
            return null;
        });
    }

    private static <T> T onMain(java.util.concurrent.Callable<T> action) {
        FutureTask<T> task = new FutureTask<>(action);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
        try {
            return task.get();
        } catch (ExecutionException e) {
            throw new AssertionError(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
