package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.leanback.widget.HorizontalGridView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class SearchTerminalTest {
    @Test public void headingHasSeparateCenteredDecorativeDivider() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        android.widget.LinearLayout root = new android.widget.LinearLayout(activity);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        EdifyRecentSearchShelf.addHeading(root, 20, "Recent Searches");
        TextView heading = (TextView) root.getChildAt(0);
        assertEquals(android.view.Gravity.CENTER, heading.getGravity());
        assertEquals(0, heading.getPaintFlags() & android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        View divider = root.getChildAt(1);
        android.widget.LinearLayout.LayoutParams bounds = (android.widget.LinearLayout.LayoutParams) divider.getLayoutParams();
        assertEquals(android.view.Gravity.CENTER_HORIZONTAL, bounds.gravity);
        assertTrue(bounds.width > bounds.height && bounds.height > 0 && bounds.topMargin > 0);
        assertFalse(divider.isFocusable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, divider.getImportantForAccessibility());
    }

    @Test public void integratedPillAndHaloFitAtFullZoomAndLeaveSettingsReachable() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        android.widget.RelativeLayout bar = new android.widget.RelativeLayout(activity);
        bar.setLayoutParams(new FrameLayout.LayoutParams(-1, 48));
        float dp = bar.getResources().getDisplayMetrics().density;
        View settings = new View(activity);
        settings.setId(com.liskovsoft.smartyoutubetv2.tv.R.id.search_settings_orb);
        bar.addView(settings, new android.widget.RelativeLayout.LayoutParams(Math.round(52 * dp), Math.round(52 * dp)));
        View submit = new View(activity);
        submit.setId(com.liskovsoft.smartyoutubetv2.tv.R.id.lb_search_bar_search_orb);
        bar.addView(submit);
        View pill = new View(activity);
        android.widget.RelativeLayout.LayoutParams field = new android.widget.RelativeLayout.LayoutParams(-1, -1);
        field.addRule(android.widget.RelativeLayout.CENTER_VERTICAL);
        bar.addView(pill, field);
        SearchTagsFragment.configurePillBounds(bar, pill, field, Math.round(48 * dp));
        int width = Math.round(960 * dp);
        bar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(bar.getLayoutParams().height, View.MeasureSpec.EXACTLY));
        bar.layout(0, 0, width, bar.getMeasuredHeight());
        assertNull(submit.getParent());
        assertSame(bar, settings.getParent());
        assertEquals(pill.getLeft(), width - pill.getRight(), 1);
        float halo = 5.2f * dp * 1.06f;
        assertTrue(pill.getTop() > .03f * pill.getHeight() + halo);
        assertTrue(bar.getHeight() - pill.getBottom() > .03f * pill.getHeight() + halo);
        assertTrue(settings.getLeft() - pill.getRight() > .03f * pill.getWidth() + halo);
    }

    @Test public void nativeEditorCentersHintAndKeepsLongQueryEditable() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        android.widget.EditText input = new android.widget.EditText(activity);
        input.setLayoutParams(new android.widget.RelativeLayout.LayoutParams(-1, -2));
        input.setSingleLine(true);
        input.setHint("Search");
        SearchTagsFragment.centerEditor(input);
        assertEquals(android.view.Gravity.CENTER, input.getGravity());
        assertEquals(View.TEXT_ALIGNMENT_CENTER, input.getTextAlignment());
        String query = new String(new char[200]).replace('\0', 'x');
        input.setText(query);
        input.setSelection(160, 180);
        input.getText().replace(input.getSelectionStart(), input.getSelectionEnd(), "new");
        assertEquals(query.substring(0, 160) + "new" + query.substring(180), input.getText().toString());
    }

    @Test public void focusedFieldZoomReversesWithoutChangingText() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        TextView input = new TextView(activity); input.setFocusable(true); input.setText("ambient");
        View secondary = new View(activity);
        root.addView(input); root.addView(secondary); activity.setContentView(root);
        SearchActivation activation = new SearchActivation(input, secondary);
        input.requestFocus();
        assertEquals(1, input.getScaleX(), 0);
        activation.setFocused(true);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(500, MILLISECONDS);
        assertEquals(1.06f, input.getScaleY(), .001f);
        assertEquals(.68f, secondary.getAlpha(), .001f);
        activation.setFocused(false);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(100, MILLISECONDS);
        float current = input.getScaleX();
        activation.setFocused(true);
        assertEquals(current, input.getScaleX(), .001f);
        activation.setFocused(false);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(500, MILLISECONDS);
        assertEquals(1, input.getScaleX(), .001f);
        assertEquals("ambient", input.getText().toString());
        activation.close();
        assertEquals(1, secondary.getAlpha(), 0);
    }

    @Test public void edgeItemsUseSameViewportCenterAsInteriorItems() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        HorizontalGridView grid = new HorizontalGridView(activity);
        EdifyRecentSearchShelf.centerSelection(grid);
        assertEquals(HorizontalGridView.WINDOW_ALIGN_NO_EDGE, grid.getWindowAlignment());
        assertEquals(50, grid.getWindowAlignmentOffsetPercent(), 0);
        assertEquals(50, grid.getItemAlignmentOffsetPercent(), 0);
        assertEquals(0, grid.getItemAlignmentOffset());
        assertEquals(0, grid.getWindowAlignmentOffset());
    }

    @Test public void enlargementFitsTheTightestClearance() {
        assertEquals(1f, SearchActivation.safeScale(600, -3), 0);
        assertEquals(1.02f, SearchActivation.safeScale(600, 6), .0001f);
        assertEquals(1.06f, SearchActivation.safeScale(600, 80), .0001f);
    }

    @Test public void concavePanoramaIsBoundedSymmetricAndViewportAnchored() {
        assertEquals(0, RecentSearchPanorama.position(400, 800), 0);
        assertEquals(-1, RecentSearchPanorama.position(-200, 800), 0);
        assertEquals(1, RecentSearchPanorama.position(1200, 800), 0);
        for (int i = 0; i <= 100; i++) {
            float p = i / 100f;
            assertEquals(RecentSearchPanorama.scale(p), RecentSearchPanorama.scale(-p), 0);
            assertTrue(RecentSearchPanorama.scale(p) >= .96f && RecentSearchPanorama.scale(p) <= 1.031f);
            assertEquals(-RecentSearchPanorama.rotation(p), RecentSearchPanorama.rotation(-p), 0);
        }
        assertTrue(RecentSearchPanorama.rotation(-1) > 0);
        assertTrue(RecentSearchPanorama.rotation(1) < 0);
        assertTrue(RecentSearchPanorama.scale(1) == RecentSearchPanorama.scale(0));
    }

    @Test public void recycledCardsLoseAllTransformsWithoutChangingIdentityOrFocus() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout card = new FrameLayout(activity);
        card.addView(new View(activity));
        card.setId(123); card.setFocusable(true); activity.setContentView(card); card.requestFocus();
        card.setScaleX(1.04f); card.setRotationY(13); card.setTranslationZ(3);
        card.getChildAt(0).setScaleY(1.035f);
        RecentSearchPanorama.reset(card);
        assertEquals(123, card.getId()); assertTrue(card.hasFocus());
        assertEquals(1, card.getScaleX(), 0); assertEquals(0, card.getRotationY(), 0);
        assertEquals(0, card.getTranslationZ(), 0); assertEquals(1, card.getChildAt(0).getScaleY(), 0);
    }

    @Test public void rowRemainsAtUnitScaleOnFocusEntryAndDeparture() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        HorizontalGridView grid = new HorizontalGridView(activity);
        View other = new View(activity); other.setFocusable(true);
        root.addView(grid); root.addView(other); activity.setContentView(root);
        RecentSearchPanorama panorama = new RecentSearchPanorama(grid);
        grid.setFocusable(true); grid.requestFocus();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(400, MILLISECONDS);
        assertEquals(1f, grid.getScaleX(), .001f);
        other.requestFocus();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(400, MILLISECONDS);
        assertEquals(1, grid.getScaleX(), .001f);
        panorama.close();
    }
}
