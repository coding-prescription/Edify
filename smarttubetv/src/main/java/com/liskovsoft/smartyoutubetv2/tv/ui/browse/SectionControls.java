package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.widget.Button;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.SectionMenuPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;

/** Both headers build the same drawer using the held button's window and section identity. */
final class SectionControls {
    enum SlotAction { PLAYLISTS, TIKTOK, INBOX, SHARE }
    interface Route { void run(SlotAction action); }

    static boolean show(EdifyHorizontalNavigation navigation, int tab, BrowseSection section,
                        Route route, Runnable restore) {
        Button anchor = (Button) navigation.buttonFor(tab);
        Context context = anchor.getContext();
        SectionDrawer drawer = new SectionDrawer(anchor);
        boolean playlist = tab == MediaGroup.TYPE_USER_PLAYLISTS;
        boolean tikTok = playlist && TikTokDestination.replacesPlaylists(context);
        Runnable actions = () -> {
            if (tikTok) {
                option(drawer, context, R.string.edify_tiktok_replace_playlists, () -> route.run(SlotAction.PLAYLISTS));
                option(drawer, context, R.string.edify_tiktok_open_inbox, () -> route.run(SlotAction.INBOX));
                option(drawer, context, R.string.edify_tiktok_share_setup, () -> route.run(SlotAction.SHARE));
            } else if (playlist) {
                mode(drawer, context, R.string.edify_playlist_mode_local, LocalPlaylists.Mode.LOCAL);
                mode(drawer, context, R.string.edify_playlist_mode_account, LocalPlaylists.Mode.ACCOUNT);
                mode(drawer, context, R.string.edify_playlist_mode_merge, LocalPlaylists.Mode.MERGE);
                option(drawer, context, R.string.edify_tiktok_replace_tiktoks, () -> route.run(SlotAction.TIKTOK));
            }
            if (navigation.canMove(tab, false))
                option(drawer, context, R.string.edify_move_section_left, () -> navigation.move(tab, false));
            if (navigation.canMove(tab, true))
                option(drawer, context, R.string.edify_move_section_right, () -> navigation.move(tab, true));
        };
        if (section != null && !tikTok) {
            new SectionMenuPresenter(context, drawer).showMenu(section, actions, restore);
        } else {
            actions.run();
            if (drawer.isEmpty()) return false;
            drawer.showDialog(anchor.getText(), restore);
        }
        return true;
    }

    private static void mode(SectionDrawer drawer, Context context, int label, LocalPlaylists.Mode mode) {
        option(drawer, context, label, () -> BrowsePresenter.instance(context).changePlaylistLibraryMode(mode));
    }

    private static void option(SectionDrawer drawer, Context context, int label, Runnable action) {
        drawer.appendSingleButton(UiOptionItem.from(context.getText(label), ignored -> action.run()));
    }
}
