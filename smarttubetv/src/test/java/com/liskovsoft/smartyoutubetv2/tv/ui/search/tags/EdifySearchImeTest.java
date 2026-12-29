package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowLooper;
import static java.util.concurrent.TimeUnit.MILLISECONDS;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class EdifySearchImeTest {
    @Test public void centeredSearchControlsKeepFocusedSurfacesInsideBar() {
        int fieldHeight = 48;
        for (int orbHeight : new int[]{48, 52}) {
            int diameter = SearchTagsFragment.searchControlDiameter(52, orbHeight,
                    (fieldHeight - orbHeight) / 2, 1.2f, 3);
            assertTrue(diameter >= 34);
            assertTrue(diameter * 1.2f + 6 <= fieldHeight);
        }
    }


    @Test
    public void composingEditorSubmitsSettledTextWithoutLosingFocusOrEndingComposition() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        EditText input = new EditText(activity);
        activity.setContentView(input);
        assertTrue(input.requestFocus());
        Handler handler = new Handler(Looper.getMainLooper());
        List<String> submitted = new ArrayList<>();
        EdifySearchDebounce debounce = new EdifySearchDebounce(new EdifySearchDebounce.Scheduler() {
            @Override public void schedule(Runnable task, long delay) { handler.postDelayed(task, delay); }
            @Override public void cancel(Runnable task) { handler.removeCallbacks(task); }
        }, submitted::add);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { debounce.changed(s.toString()); }
        });
        ShadowLooper looper = Shadow.extract(Looper.getMainLooper());
        InputConnection ime = input.onCreateInputConnection(new EditorInfo());
        assertNotNull(ime);
        assertTrue(ime.setComposingText("am", 1));
        looper.idleFor(2400, MILLISECONDS);
        assertTrue(ime.setComposingText("ambient", 1));
        looper.idleFor(2999, MILLISECONDS);
        assertTrue(submitted.isEmpty());
        looper.idleFor(1, MILLISECONDS);
        assertEquals(Collections.singletonList("ambient"), submitted);
        assertTrue(input.hasFocus());
        assertTrue(BaseInputConnection.getComposingSpanStart(input.getText()) >= 0);
    }
}
