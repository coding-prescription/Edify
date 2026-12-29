package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;

import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;

import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EdifySearchReturnFocusTest {
    @Rule public final ActivityTestRule<BrowseActivity> activity =
            new ActivityTestRule<>(BrowseActivity.class, false, false);

    @Test public void focusesInputAboveCompactResultsAndRejectsAnInvalidatedReturn() {
        verifiesReturn(false);
    }

    @Test public void focusesInputAboveRecentSearchAndRejectsAnInvalidatedReturn() {
        verifiesReturn(true);
    }

    private void verifiesReturn(boolean horizontal) {
        BrowseActivity host = activity.launchActivity(null);
        android.util.Pair<BaseGridView, Button> views = onMain(() -> setup(host, horizontal));
        BaseGridView grid = views.first;
        Button input = views.second;
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        onMain(() -> grid.setSelectedPosition(12));
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        onMain(() -> {
            View row = grid.findViewHolderForAdapterPosition(12).itemView;
            assertTrue(row.requestFocus());
            EdifySearchReturnFocus.focusInput(input, () -> false);
            assertTrue(row.hasFocus());
            EdifySearchReturnFocus.focusInput(input, () -> true);
            assertTrue(input.hasFocus());
            assertEquals(12, grid.getSelectedPosition());
        });
    }

    private static android.util.Pair<BaseGridView, Button> setup(BrowseActivity host, boolean horizontal) {
        BaseGridView grid = horizontal ? new HorizontalGridView(host) : new VerticalGridView(host);
        Button input = new Button(host);
        FrameLayout root = new FrameLayout(host);
        FrameLayout.LayoutParams gridBounds = new FrameLayout.LayoutParams(-1, -1);
        gridBounds.topMargin = 72;
        root.addView(grid, gridBounds);
        root.addView(input, new FrameLayout.LayoutParams(180, 72));
        host.setContentView(root);
        grid.setAdapter(new Rows(horizontal));
        input.requestFocus();
        return android.util.Pair.create(grid, input);
    }

    private static <T> T onMain(java.util.concurrent.Callable<T> action) {
        java.util.concurrent.FutureTask<T> task = new java.util.concurrent.FutureTask<>(action);
        onMain(task);
        try {
            return task.get();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AssertionError(error);
        } catch (java.util.concurrent.ExecutionException error) {
            throw new AssertionError(error.getCause());
        }
    }

    private static void onMain(Runnable action) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
    }

    private static final class Rows extends RecyclerView.Adapter<Rows.Holder> {
        private final boolean horizontal;

        Rows(boolean horizontal) {
            this.horizontal = horizontal;
        }

        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            Button card = new Button(parent.getContext());
            card.setLayoutParams(new RecyclerView.LayoutParams(horizontal ? 160 : -1, 80));
            return new Holder(card);
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            ((Button) holder.itemView).setText(Integer.toString(position));
        }

        @Override public int getItemCount() {
            return 20;
        }

        static final class Holder extends RecyclerView.ViewHolder {
            Holder(View item) {
                super(item);
            }
        }
    }
}
