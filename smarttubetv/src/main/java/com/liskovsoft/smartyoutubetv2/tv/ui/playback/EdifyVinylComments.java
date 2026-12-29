package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.ServiceManager;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import io.reactivex.disposables.Disposable;

final class EdifyVinylComments extends LinearLayout {
    private static final int MAX_COMMENTS = 120;
    private static final int MAX_PAGES = 6;
    private final RecyclerView list;
    private final LinearLayoutManager layout;
    private final TextView status;
    private final View exit;
    private final View leftExit;
    private final Adapter adapter = new Adapter();
    private final List<CommentItem> items = new ArrayList<>();
    private final ServiceManager service = YouTubeServiceManager.instance();
    private final Set<String> reactions = new HashSet<>();
    private final java.util.Map<String, CommentItem> confirmedReactions = new java.util.HashMap<>();
    private Integer accountId;
    private long interaction;
    private final Set<String> requested = new HashSet<>();
    private long generation;
    private String video;
    private String initialKey;
    private String next;
    private Disposable request;
    private boolean playingScreen;
    private boolean loading;
    private boolean shown;
    private boolean readingReady;
    private int cursor;
    private int heldKey = KeyEvent.KEYCODE_UNKNOWN;
    private Runnable hold;
    private final Runnable scroll = new Runnable() {
        @Override public void run() {
            if (!shown || !playingScreen || !isShown() || !isAttachedToWindow()) return;
            if (readingReady && !hasFocus() && !loading && items.size() > 1
                    && hasWindowFocus() && !AppDialogPresenter.instance(getContext()).isDialogShown()) {
                if (list.canScrollVertically(1)) list.scrollBy(0, 1);
                else load(next);
            }
            postDelayed(this, 70);
        }
    };

    EdifyVinylComments(Context context, View exit, View leftExit) {
        super(context);
        this.exit = exit;
        this.leftExit = leftExit;
        setOrientation(VERTICAL);
        status = new TextView(context);
        status.setTextColor(0xffaeb7c9);
        status.setPadding(0, dp(8), 0, dp(6));
        addView(status, new LayoutParams(-1, -2));

        list = new RecyclerView(context);
        layout = new LinearLayoutManager(context);
        list.setLayoutManager(layout);
        list.setAdapter(adapter);
        list.setItemAnimator(null);
        list.setFocusable(false);
        list.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (!isFocused() || items.isEmpty() || b <= t) return;
            if (layout.findViewByPosition(cursor) == null) layout.scrollToPosition(cursor);
            markCursor();
        });
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        setOnFocusChangeListener((v, focused) -> {
            if (!focused) {
                cancelHold();
                setFocusable(false);
            }
            markCursor();
        });
        addView(list, new LayoutParams(-1, 0, 1));
        setVisibility(GONE);
    }

    void show(boolean visible) {
        shown = visible;
        interaction++;
        setVisibility(visible ? VISIBLE : GONE);
        if (visible) activate();
        else {
            removeCallbacks(scroll);
            cancelHold();
        }
    }

    void setForeground(boolean foreground) {
        playingScreen = foreground;
        if (!foreground) interaction++;
        if (foreground) activate();
        else {
            removeCallbacks(scroll);
            cancelHold();
        }
    }

    void bind(String id, String key) {
        Account account = service.getSignInService().getSelectedAccount();
        Integer selectedAccount = account != null ? account.getId() : null;
        if (!Objects.equals(id, video) || !Objects.equals(accountId, selectedAccount)) {
            reset();
            video = id;
            accountId = selectedAccount;
        }
        if (!Objects.equals(initialKey, key) && (key != null || initialKey == null)) {
            reset();
            initialKey = key;
            if (shown) activate();
        }
    }

    private void activate() {
        if (!shown || !playingScreen) return;
        if (requested.isEmpty()) {
            status.setText(R.string.edify_vinyl_comments_unavailable);
            load(initialKey);
        }
        removeCallbacks(scroll);
        post(scroll);
    }

    void setReadingReady(boolean ready) {
        readingReady = ready;
    }

    // Keep Android focus on the permanent viewport. A recycled card never owns focus,
    // including while a page is inserted or RecyclerView is between layout passes.
    void enterManual() {
        if (!shown || !readingReady || !isShown() || items.isEmpty()) return;
        cursor = Math.max(0, layout.findFirstVisibleItemPosition());
        setFocusable(true);
        if (!requestFocus()) setFocusable(false);
    }

    private void markCursor() {
        for (int i = 0; i < list.getChildCount(); i++) {
            View card = list.getChildAt(i);
            card.setActivated(isFocused() && list.getChildAdapterPosition(card) == cursor);
        }
    }

    private void cancelHold() {
        if (hold != null) removeCallbacks(hold);
        hold = null;
        heldKey = KeyEvent.KEYCODE_UNKNOWN;
    }

    boolean exitManual() {
        if (!isFocused()) return false;
        leftExit.requestFocus();
        return true;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (!isFocused()) return super.dispatchKeyEvent(event);
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (down) (key == KeyEvent.KEYCODE_DPAD_LEFT ? leftExit : exit).requestFocus();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (down) moveCursor(key == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
                return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                if (!down && heldKey == key) cancelHold();
                if (down && event.getRepeatCount() == 0 && hold == null && cursor < items.size()
                        && layout.findViewByPosition(cursor) != null) {
                    heldKey = key;
                    CommentItem item = items.get(cursor);
                    long revision = interaction;
                    hold = () -> {
                        if (isFocused() && cursor < items.size() && items.get(cursor) == item) react(item, revision);
                    };
                    postDelayed(hold, 1000);
                }
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }

    private void moveCursor(int step) {
        cancelHold();
        if (items.isEmpty()) return;
        View current = layout.findViewByPosition(cursor);
        if (current == null) layout.scrollToPosition(cursor);
        else {
            int overflow = step > 0 ? current.getBottom() - list.getHeight() : -current.getTop();
            if (overflow > 0) {
                list.scrollBy(0, step * Math.min(dp(48), overflow));
                return;
            }
        }
        int target = cursor + step;
        if (target < 0) return;
        if (target >= items.size()) {
            load(next);
            return;
        }
        cursor = target;
        View card = layout.findViewByPosition(cursor);
        if (card == null) {
            layout.scrollToPosition(cursor);
        } else {
            int top = card.getTop(), bottom = card.getBottom() - list.getHeight();
            if (bottom > 0 && step > 0) list.scrollBy(0, Math.min(top, bottom));
            if (top < 0 && step < 0) list.scrollBy(0, Math.max(top, bottom));
        }
        markCursor();
    }

    void reset() {
        generation++;
        interaction++;
        cancelHold();
        if (request != null) request.dispose();
        request = null;
        loading = false;
        requested.clear();
        confirmedReactions.clear();
        initialKey = null;
        next = null;
        cursor = 0;
        items.clear();
        adapter.notifyDataSetChanged();
        layout.scrollToPosition(0);
        status.setText(R.string.edify_vinyl_comments_unavailable);
        status.setVisibility(VISIBLE);
    }

    private void load(String key) {
        if (key == null || loading || items.size() >= MAX_COMMENTS
                || requested.size() >= MAX_PAGES || !requested.add(key)) return;
        long revision = generation;
        loading = true;
        if (items.isEmpty()) status.setText(R.string.edify_vinyl_comments_loading);
        request = service.getCommentsService().getCommentsObserve(key)
                .observeOn(io.reactivex.android.schedulers.AndroidSchedulers.mainThread())
                .subscribe(group -> append(revision, group), error -> loadEnded(revision), () -> loadEnded(revision));
    }

    private void append(long revision, CommentGroup group) {
        if (revision != generation) return;
        int start = items.size();
        if (group.getComments() != null) {
            for (CommentItem item : group.getComments()) {
                if (items.size() == MAX_COMMENTS) break;
                if (item != null && (item.getId() != null || item.getMessage() != null)) items.add(item);
            }
        }
        next = group.getNextCommentsKey();
        adapter.notifyItemRangeInserted(start, items.size() - start);
        loadEnded(revision);
    }

    private void loadEnded(long revision) {
        if (revision != generation) return;
        loading = false;
        status.setText(R.string.edify_vinyl_comments_unavailable);
        status.setVisibility(items.isEmpty() ? VISIBLE : GONE);
    }

    private void react(CommentItem item, long revision) {
        if (!shown || !playingScreen || revision != interaction || !hasWindowFocus()
                || AppDialogPresenter.instance(getContext()).isDialogShown()) return;
        Account account = service.getSignInService().getSelectedAccount();
        if (account == null || !service.getSignInService().isSigned()) {
            notice(R.string.edify_vinyl_comment_sign_in);
            return;
        }
        if (!Objects.equals(accountId, account.getId())) return;
        String id = item.getId();
        String key = item.getNestedCommentsKey();
        CommentItem known = confirmedReactions.get(id);
        Boolean liked = (known != null ? known : item).getPersonalLikeState();
        if (id == null || key == null || liked == null) {
            notice(R.string.edify_vinyl_comment_like_failed);
            return;
        }
        String binding = accountId + ":" + video + ":" + id;
        if (!reactions.add(binding)) return;
        long requestGeneration = generation;
        service.getCommentsService().setCommentLikeObserve(key, id, account.getId(), !liked)
                .observeOn(io.reactivex.android.schedulers.AndroidSchedulers.mainThread())
                .doFinally(() -> reactions.remove(binding))
                .subscribe(confirmed -> {
                    Account selected = service.getSignInService().getSelectedAccount();
                    if (requestGeneration != generation
                            || selected == null || selected.getId() != account.getId() || !id.equals(confirmed.getId())
                            || !Boolean.valueOf(!liked).equals(confirmed.getPersonalLikeState())) return;
                    for (int position = 0; position < items.size(); position++) {
                        if (id.equals(items.get(position).getId())) {
                            confirmedReactions.put(id, confirmed);
                            adapter.notifyItemChanged(position);
                            break;
                        }
                    }
                }, error -> {
                    if (revision == interaction && requestGeneration == generation && shown) {
                        notice(R.string.edify_vinyl_comment_like_failed);
                    }
                });
    }

    private void notice(int message) {
        android.widget.Toast.makeText(getContext(), message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(scroll);
        reset();
        super.onDetachedFromWindow();
    }

    private final class Adapter extends RecyclerView.Adapter<Row> {
        @Override public int getItemCount() {
            return items.size();
        }

        @Override public Row onCreateViewHolder(ViewGroup parent, int type) {
            return new Row(parent.getContext());
        }

        @Override public void onBindViewHolder(Row row, int position) {
            CommentItem item = items.get(position);
            row.itemView.setActivated(isFocused() && position == cursor);
            row.author.setText(item.getAuthorName());
            row.date.setText(item.getPublishedDate());
            row.message.setText(item.getMessage());
            CommentItem confirmed = confirmedReactions.get(item.getId());
            String count = confirmed != null ? confirmed.getLikeCount() : item.getLikeCount();
            row.likes.setText(count);
            row.likes.setVisibility(count == null || count.isEmpty() ? GONE : VISIBLE);
            row.reaction.setVisibility(accountId != null && Boolean.TRUE.equals((confirmed != null ? confirmed : item).getPersonalLikeState()) ? VISIBLE : GONE);
            if (item.getAuthorPhoto() == null) {
                Glide.with(getContext().getApplicationContext()).clear(row.photo);
                row.photo.setVisibility(GONE);
            } else {
                row.photo.setVisibility(VISIBLE);
                Glide.with(getContext().getApplicationContext()).load(item.getAuthorPhoto())
                        .override(dp(28)).circleCrop().into(row.photo);
            }
        }

        @Override public void onViewAttachedToWindow(Row row) {
            row.itemView.setActivated(isFocused() && row.getAdapterPosition() == cursor);
        }

        @Override public void onViewRecycled(Row row) {
            row.itemView.setActivated(false);
            Glide.with(getContext().getApplicationContext()).clear(row.photo);
        }
    }

    private final class Row extends RecyclerView.ViewHolder {
        final ImageView photo;
        final TextView author;
        final TextView date;
        final TextView message;
        final TextView likes;
        final ImageView reaction;
        Row(Context context) {
            super(new LinearLayout(context));
            LinearLayout card = (LinearLayout) itemView;
            card.setOrientation(VERTICAL);
            card.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            card.setPadding(dp(10), dp(8), dp(12), dp(8));
            card.setBackgroundResource(R.drawable.edify_vinyl_comment_row);
            LinearLayout byline = new LinearLayout(context);
            byline.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(byline, new LayoutParams(-1, -2));
            photo = new ImageView(context);
            LayoutParams avatar = new LayoutParams(dp(28), dp(28));
            avatar.rightMargin = dp(8);
            byline.addView(photo, avatar);
            author = label(context, 13, 0xffe8ebf1);
            author.setSingleLine(true);
            author.setEllipsize(android.text.TextUtils.TruncateAt.END);
            byline.addView(author, new LayoutParams(0, -2, 1));
            date = label(context, 11, 0xffaeb7c9);
            byline.addView(date);
            message = label(context, 14, Color.WHITE);
            message.setPadding(0, dp(4), 0, dp(4));
            card.addView(message);
            LinearLayout reactions = new LinearLayout(context);
            reactions.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(reactions);
            likes = label(context, 11, 0xffbfc4ce);
            likes.setCompoundDrawablesWithIntrinsicBounds(R.drawable.edify_comment_like_count, 0, 0, 0);
            likes.setCompoundDrawablePadding(dp(4));
            reactions.addView(likes);
            reaction = new ImageView(context);
            reaction.setImageResource(R.drawable.edify_comment_personal_like);
            reaction.setContentDescription(context.getString(R.string.edify_vinyl_comment_liked));
            LayoutParams reactionParams = new LayoutParams(dp(20), dp(20));
            reactionParams.leftMargin = dp(8);
            reactions.addView(reaction, reactionParams);
        }
    }

    private TextView label(Context context, int size, int color) {
        TextView label = new TextView(context);
        label.setTextSize(size);
        label.setTextColor(color);
        return label;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
