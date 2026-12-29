package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;

public final class EdifyPlaylistDialogs {
    private EdifyPlaylistDialogs() {}

    public static void addToPlaylist(Context context, Video video, VideoMenuCallback callback) {
        addToPlaylist(context, video, () -> AppDialogUtil.showAccountAddToPlaylistDialog(context, video, callback), null);
    }

    static void addToPlaylist(Context context, Video video, Runnable openAccount, Runnable onFinish) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        AppDialogView originDialog = dialog.getView();
        ViewManager views = ViewManager.instance(context);
        Class<?> origin = views.getTopView();
        LocalPlaylists.get(context).playlists().subscribe(entries -> {
            if (views.getTopView() != origin || (originDialog != null
                    && (originDialog != dialog.getView() || !dialog.isDialogShown()))) return;
            dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.edify_local_playlists_create), option -> {
                dialog.closeDialog();
                create(context, video);
            }));
            for (LocalPlaylists.Entry entry : entries) {
                String label = context.getString(R.string.edify_local_playlists) + " · " + entry.name;
                dialog.appendSingleButton(UiOptionItem.from(label, option -> {
                    dialog.closeDialog();
                    addTrack(context, entry.id, video);
                }));
            }
            MediaServiceManager.instance().authCheck(() -> dialog.appendSingleButton(
                    UiOptionItem.from(context.getString(R.string.edify_account_playlists),
                            option -> openAccount.run())), null);
            dialog.showDialog(context.getString(R.string.edify_add_to_playlist), onFinish);
        }, error -> reportError(context));
    }

    public static void create(Context context, Video video) {
        SimpleEditDialog.show(context, context.getString(R.string.edify_local_playlists_create), null, name -> {
            if (name.trim().isEmpty()) return false;
            LocalPlaylists.get(context).create(name).subscribe(id -> {
                if (video != null) addTrack(context, id, video);
            }, error -> reportError(context));
            return true;
        });
    }

    public static void rename(Context context, LocalPlaylists.Entry entry) {
        SimpleEditDialog.show(context, context.getString(R.string.edify_local_playlists_rename), entry.name, name -> {
            if (name.trim().isEmpty()) return false;
            LocalPlaylists.get(context).rename(entry.id, name).subscribe(changed -> {}, error -> reportError(context));
            return true;
        });
    }

    public static void delete(Context context, LocalPlaylists.Entry entry) {
        Runnable delete = () -> LocalPlaylists.get(context).delete(entry.id)
                .subscribe(changed -> {}, error -> reportError(context));
        if (LocalFavorites.isEnabled(context)) {
            EdifyConfirmationDialog.show(context, context.getString(R.string.edify_confirmation_delete_playlist),
                    entry.name, R.string.edify_confirmation_delete, delete);
        } else {
            AppDialogUtil.showConfirmationDialog(context,
                    context.getString(R.string.edify_local_playlists_delete_confirm, entry.name), delete);
        }
    }

    private static void addTrack(Context context, long id, Video video) {
        LocalPlaylists.get(context).add(id, video).subscribe(added ->
                MessageHelpers.showMessage(context, added ? R.string.edify_local_playlist_added
                        : R.string.edify_local_playlist_duplicate), error -> reportError(context));
    }

    public static void reportError(Context context) {
        MessageHelpers.showMessage(context, R.string.edify_local_playlists_error);
    }
}
