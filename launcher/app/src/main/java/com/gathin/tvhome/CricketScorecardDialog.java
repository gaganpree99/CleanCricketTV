package com.gathin.tvhome;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import java.util.List;

/**
 * Full-screen Material 3 Forest Sage live cricket scorecard modal for TV D-pad use.
 * Left/Right switches innings tabs; Up/Down scrolls the scorecard; Back closes.
 */
public final class CricketScorecardDialog {

    private static final long REFRESH_MS = 15_000L;

    private final Context ctx;
    private final CricketClient.Match match;
    private final Dialog dialog;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Typeface fontRegular;
    private final Typeface fontMedium;

    private TextView metaView;
    private TextView venueView;
    private TextView statusView;
    private TextView hintView;
    private LinearLayout tabsRow;
    private ScrollView scrollView;
    private LinearLayout battingCol;
    private LinearLayout bowlingCol;
    private TextView emptyView;
    private View columnsRow;

    private CricketClient.Scorecard currentScorecard;
    private int selectedInningsIdx = -1;
    private boolean dismissed = false;

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            if (dismissed || !dialog.isShowing()) return;
            loadScorecard();
            if (match.isLive) {
                handler.postDelayed(this, REFRESH_MS);
            }
        }
    };

    public static void show(Context context, CricketClient.Match match) {
        if (context == null || match == null) return;
        new CricketScorecardDialog(context, match).open();
    }

    private CricketScorecardDialog(Context context, CricketClient.Match match) {
        this.ctx = context;
        this.match = match;
        this.fontRegular = ResourcesCompat.getFont(context, R.font.outfit_regular);
        this.fontMedium = ResourcesCompat.getFont(context, R.font.outfit_medium);

        this.dialog = new Dialog(context) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    int code = event.getKeyCode();
                    if (code == KeyEvent.KEYCODE_DPAD_DOWN && scrollView != null) {
                        scrollView.smoothScrollBy(0, dp(120));
                        return true;
                    }
                    if (code == KeyEvent.KEYCODE_DPAD_UP && scrollView != null) {
                        scrollView.smoothScrollBy(0, -dp(120));
                        return true;
                    }
                }
                return super.dispatchKeyEvent(event);
            }
        };
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(buildContent());
        dialog.setOnDismissListener(d -> {
            dismissed = true;
            handler.removeCallbacks(refreshTask);
        });
    }

    private void open() {
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = (int) (dm.widthPixels * 0.88f);
            lp.height = (int) (dm.heightPixels * 0.84f);
            lp.dimAmount = 0.72f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        loadScorecard();
        if (match.isLive) {
            handler.postDelayed(refreshTask, REFRESH_MS);
        }
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28), dp(22), dp(28), dp(20));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFC131915);
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), 0x33E2E6E3);
        root.setBackground(bg);

        // Top metadata line: Badge · Series  |  Venue
        LinearLayout metaRow = new LinearLayout(ctx);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);

        metaView = text(match.badge + (match.series.isEmpty() ? "" : "  ·  " + match.series), 12.5f,
                match.isLive ? 0xFFA6D4B4 : 0xFFB2BDB5, false);
        metaView.setSingleLine(true);
        metaView.setEllipsize(TextUtils.TruncateAt.END);
        metaRow.addView(metaView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        venueView = text("", 12f, 0x8CE2E6E3, false);
        venueView.setSingleLine(true);
        venueView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.setMarginStart(dp(16));
        metaRow.addView(venueView, vlp);
        root.addView(metaRow, matchWrap());

        // Main headline row: Teams  |  Live status
        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trLp = matchWrap();
        trLp.topMargin = dp(6);

        String teamsTitle = match.team1.replace("  ", " ") + "  vs  " + match.team2.replace("  ", " ");
        TextView titleView = text(teamsTitle, 20f, 0xFFE2E6E3, true);
        titleView.setSingleLine(true);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusView = text(match.status, 14f, match.status.startsWith("Starts") ? 0xFFB2BDB5 : 0xFFA6D4B4, true);
        statusView.setSingleLine(true);
        statusView.setEllipsize(TextUtils.TruncateAt.END);
        statusView.setGravity(Gravity.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(dp(16));
        titleRow.addView(statusView, slp);
        root.addView(titleRow, trLp);

        // Tabs + Controls bar
        LinearLayout barRow = new LinearLayout(ctx);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = matchWrap();
        brLp.topMargin = dp(14);

        tabsRow = new LinearLayout(ctx);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        barRow.addView(tabsRow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        hintView = text(match.isLive ? "Live · Auto-refresh 15s  ·  ↑↓ Scroll  ·  Back to close" : "↑↓ Scroll  ·  Back to close",
                11.5f, 0x80E2E6E3, false);
        hintView.setSingleLine(true);
        barRow.addView(hintView, wrapWrap());
        root.addView(barRow, brLp);

        // Divider
        View div = new View(ctx);
        div.setBackgroundColor(0x1FE2E6E3);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(12);
        dlp.bottomMargin = dp(10);
        root.addView(div, dlp);

        // Loading / Empty message
        emptyView = text("Loading live scorecard…", 14f, 0xFFB2BDB5, false);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(0, dp(48), 0, dp(48));
        root.addView(emptyView, matchWrap());

        // Scrollable 2-column scorecard body
        scrollView = new ScrollView(ctx);
        scrollView.setVerticalScrollBarEnabled(true);
        scrollView.setFocusable(false);
        scrollView.setVisibility(View.GONE);

        LinearLayout cols = new LinearLayout(ctx);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        cols.setBaselineAligned(false);
        columnsRow = cols;

        battingCol = new LinearLayout(ctx);
        battingCol.setOrientation(LinearLayout.VERTICAL);
        cols.addView(battingCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.42f));

        View vDiv = new View(ctx);
        vDiv.setBackgroundColor(0x1FE2E6E3);
        LinearLayout.LayoutParams vdlp = new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT);
        vdlp.setMarginStart(dp(18));
        vdlp.setMarginEnd(dp(18));
        cols.addView(vDiv, vdlp);

        bowlingCol = new LinearLayout(ctx);
        bowlingCol.setOrientation(LinearLayout.VERTICAL);
        cols.addView(bowlingCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        scrollView.addView(cols, matchWrap());
        root.addView(scrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        return root;
    }

    private void loadScorecard() {
        CricketClient.fetchScorecard(match.matchId, sc -> {
            if (dismissed || !dialog.isShowing()) return;
            if (sc == null) {
                if (currentScorecard == null) {
                    emptyView.setVisibility(View.VISIBLE);
                    scrollView.setVisibility(View.GONE);
                    emptyView.setText("Scorecard unavailable right now.\nPress Back to return.");
                }
                return;
            }
            currentScorecard = sc;
            if (!sc.status.isEmpty()) {
                statusView.setText(sc.status);
                statusView.setTextColor(sc.status.startsWith("Starts") ? 0xFFB2BDB5 : 0xFFA6D4B4);
            }
            if (!sc.venue.isEmpty()) {
                venueView.setText(sc.venue);
            }
            if (sc.innings.isEmpty()) {
                emptyView.setVisibility(View.VISIBLE);
                scrollView.setVisibility(View.GONE);
                emptyView.setText(match.status.startsWith("Starts")
                        ? ("Match hasn't started yet · " + match.status)
                        : "Waiting for innings data…");
                return;
            }
            emptyView.setVisibility(View.GONE);
            scrollView.setVisibility(View.VISIBLE);

            if (selectedInningsIdx < 0 || selectedInningsIdx >= sc.innings.size()) {
                selectedInningsIdx = sc.innings.size() - 1; // default to latest/active innings
            }
            rebuildTabs(sc.innings);
            renderInnings(sc.innings.get(selectedInningsIdx));
        });
    }

    private void rebuildTabs(List<CricketClient.Innings> list) {
        int focusedIdx = -1;
        for (int i = 0; i < tabsRow.getChildCount(); i++) {
            if (tabsRow.getChildAt(i).hasFocus()) {
                focusedIdx = i;
                break;
            }
        }
        tabsRow.removeAllViews();
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            CricketClient.Innings inn = list.get(i);
            String label = inn.teamShort + "  " + inn.headlineScore();
            TextView tab = new TextView(ctx);
            tab.setText(label);
            tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tab.setTypeface(fontMedium);
            tab.setFontFeatureSettings("tnum");
            tab.setSingleLine(true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(16), dp(6), dp(16), dp(6));
            tab.setFocusable(true);
            tab.setClickable(true);
            styleTab(tab, idx == selectedInningsIdx, false);

            tab.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus && selectedInningsIdx != idx && currentScorecard != null && idx < currentScorecard.innings.size()) {
                    selectedInningsIdx = idx;
                    renderInnings(currentScorecard.innings.get(idx));
                    scrollView.scrollTo(0, 0);
                }
                refreshTabStyles();
            });
            tab.setOnClickListener(v -> {
                if (currentScorecard != null && idx < currentScorecard.innings.size()) {
                    selectedInningsIdx = idx;
                    renderInnings(currentScorecard.innings.get(idx));
                    scrollView.scrollTo(0, 0);
                    refreshTabStyles();
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            if (i > 0) lp.setMarginStart(dp(8));
            tabsRow.addView(tab, lp);
        }
        int targetFocus = focusedIdx >= 0 && focusedIdx < tabsRow.getChildCount() ? focusedIdx : selectedInningsIdx;
        if (targetFocus >= 0 && targetFocus < tabsRow.getChildCount()) {
            View t = tabsRow.getChildAt(targetFocus);
            t.requestFocus();
            refreshTabStyles();
        }
    }

    private void refreshTabStyles() {
        for (int i = 0; i < tabsRow.getChildCount(); i++) {
            View child = tabsRow.getChildAt(i);
            if (child instanceof TextView) {
                styleTab((TextView) child, i == selectedInningsIdx, child.hasFocus());
            }
        }
    }

    private void styleTab(TextView tab, boolean selected, boolean focused) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        if (focused) {
            bg.setColor(0xFFA6D4B4);
            tab.setTextColor(0xFF0B331C);
        } else if (selected) {
            bg.setColor(0x33A6D4B4);
            bg.setStroke(dp(1), 0x80A6D4B4);
            tab.setTextColor(0xFFA6D4B4);
        } else {
            bg.setColor(0xFF1B211D);
            tab.setTextColor(0xFFB2BDB5);
        }
        tab.setBackground(bg);
    }

    private void renderInnings(CricketClient.Innings inn) {
        battingCol.removeAllViews();
        bowlingCol.removeAllViews();

        // Batting header
        battingCol.addView(buildBattingRow("Batter", "", "R", "B", "4s", "6s", "SR", true, false), matchWrap());
        battingCol.addView(hairline(dp(6), dp(6)));

        if (inn.batters.isEmpty()) {
            TextView none = text("No batting data yet", 13f, 0x80E2E6E3, false);
            none.setPadding(0, dp(10), 0, dp(10));
            battingCol.addView(none, matchWrap());
        } else {
            for (CricketClient.Batter b : inn.batters) {
                String name = b.isNotOut ? (b.name + " *") : b.name;
                battingCol.addView(buildBattingRow(
                        name,
                        b.outDesc,
                        String.valueOf(b.runs),
                        String.valueOf(b.balls),
                        String.valueOf(b.fours),
                        String.valueOf(b.sixes),
                        b.sr,
                        false,
                        b.isNotOut
                ), matchWrap());
            }
        }

        // Extras & CRR footer
        battingCol.addView(hairline(dp(8), dp(8)));
        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        TextView exTv = text(inn.extrasText, 12f, 0xFFB2BDB5, false);
        exTv.setSingleLine(true);
        exTv.setEllipsize(TextUtils.TruncateAt.END);
        foot.addView(exTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!inn.runRate.isEmpty()) {
            TextView rrTv = text("CRR " + inn.runRate, 12.5f, 0xFFA6D4B4, true);
            rrTv.setFontFeatureSettings("tnum");
            foot.addView(rrTv, wrapWrap());
        }
        battingCol.addView(foot, matchWrap());

        // Bowling header
        bowlingCol.addView(buildBowlingRow("Bowler", "O", "M", "R", "W", "Econ", true, false), matchWrap());
        bowlingCol.addView(hairline(dp(6), dp(6)));

        if (inn.bowlers.isEmpty()) {
            TextView none = text("No bowling data yet", 13f, 0x80E2E6E3, false);
            none.setPadding(0, dp(10), 0, dp(10));
            bowlingCol.addView(none, matchWrap());
        } else {
            for (CricketClient.Bowler bw : inn.bowlers) {
                bowlingCol.addView(buildBowlingRow(
                        bw.name,
                        bw.overs,
                        String.valueOf(bw.maidens),
                        String.valueOf(bw.runs),
                        String.valueOf(bw.wickets),
                        bw.econ,
                        false,
                        bw.wickets > 0
                ), matchWrap());
            }
        }
    }

    private View buildBattingRow(String name, String outDesc, String r, String b, String f4, String s6, String sr,
                                 boolean header, boolean highlight) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(header ? 2 : 5), 0, dp(header ? 2 : 5));

        LinearLayout nameBox = new LinearLayout(ctx);
        nameBox.setOrientation(LinearLayout.VERTICAL);

        int nameColor = header ? 0xFFB2BDB5 : (highlight ? 0xFFA6D4B4 : 0xFFE2E6E3);
        TextView nameTv = text(name, header ? 12f : 13.5f, nameColor, highlight || header);
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        nameBox.addView(nameTv, matchWrap());

        if (!header && !outDesc.isEmpty()) {
            TextView outTv = text(outDesc, 11f, highlight ? 0xB3A6D4B4 : 0x80E2E6E3, false);
            outTv.setSingleLine(true);
            outTv.setEllipsize(TextUtils.TruncateAt.END);
            nameBox.addView(outTv, matchWrap());
        }
        row.addView(nameBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int statColor = header ? 0xFFB2BDB5 : 0xFFB2BDB5;
        int runsColor = header ? 0xFFB2BDB5 : (highlight ? 0xFFA6D4B4 : 0xFFE2E6E3);
        row.addView(statCell(r, 38, runsColor, !header, header ? 12f : 13.5f));
        row.addView(statCell(b, 36, statColor, false, header ? 12f : 13f));
        row.addView(statCell(f4, 30, statColor, false, header ? 12f : 13f));
        row.addView(statCell(s6, 30, statColor, false, header ? 12f : 13f));
        row.addView(statCell(sr, 48, statColor, false, header ? 12f : 12.5f));
        return row;
    }

    private View buildBowlingRow(String name, String o, String m, String r, String w, String econ,
                                 boolean header, boolean hasWkts) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(header ? 2 : 6), 0, dp(header ? 2 : 6));

        TextView nameTv = text(name, header ? 12f : 13.5f, header ? 0xFFB2BDB5 : 0xFFE2E6E3, header);
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int statColor = 0xFFB2BDB5;
        int wktColor = header ? 0xFFB2BDB5 : (hasWkts ? 0xFFA6D4B4 : 0xFFE2E6E3);
        row.addView(statCell(o, 38, statColor, false, header ? 12f : 13f));
        row.addView(statCell(m, 28, statColor, false, header ? 12f : 13f));
        row.addView(statCell(r, 34, statColor, false, header ? 12f : 13f));
        row.addView(statCell(w, 30, wktColor, !header && hasWkts, header ? 12f : 13.5f));
        row.addView(statCell(econ, 44, statColor, false, header ? 12f : 12.5f));
        return row;
    }

    private TextView statCell(String value, int widthDp, int color, boolean bold, float sizeSp) {
        TextView tv = text(value, sizeSp, color, bold);
        tv.setGravity(Gravity.END);
        tv.setSingleLine(true);
        tv.setFontFeatureSettings("tnum");
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        return tv;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(bold ? fontMedium : fontRegular);
        return tv;
    }

    private View hairline(int topPx, int bottomPx) {
        View v = new View(ctx);
        v.setBackgroundColor(0x1AE2E6E3);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = topPx;
        lp.bottomMargin = bottomPx;
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}
