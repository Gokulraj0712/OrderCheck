package ca.gokul.ordercheck;

import android.accessibilityservice.AccessibilityService;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Watches the Uber Driver app (read-only). When a delivery offer appears it reads
 * the payout and distance and shows a coloured Accept / Decline bubble on top.
 * It never taps, clicks or accepts anything.
 */
public class OfferReaderService extends AccessibilityService {

    static final String UBER_DRIVER = "com.ubercab.driver";

    private static final long SCAN_THROTTLE_MS = 300;
    private static final long HIDE_AFTER_GONE_MS = 1500;
    private static final long MAX_SHOW_MS = 45_000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private LinearLayout bubble;
    private TextView bubbleTitle, bubbleSub, bubbleClose, statPayout, statKm, statMin, statGas, statLeft, statHour;
    private ImageView bubbleIcon;
    private final List<GradientDrawable> statTiles = new ArrayList<>();
    private WindowManager.LayoutParams lp;
    private long lastScan;
    private long lastSeenOffer;
    private String shownSignature;
    private String dismissedSignature;
    private boolean scanQueued;
    private ValueAnimator swipeAnim;
    private final List<String> eventLines = new ArrayList<>();

    private final Runnable hideIfGone = () -> {
        if (SystemClock.uptimeMillis() - lastSeenOffer >= HIDE_AFTER_GONE_MS) hide();
    };
    private final Runnable hideAnyway = this::hide;
    private final Runnable queuedScan = () -> { scanQueued = false; scan(); };

    /** Whether the driver has turned this service on in accessibility settings. */
    static boolean isOn(android.content.Context c) {
        String enabled = android.provider.Settings.Secure.getString(c.getContentResolver(),
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null || enabled.isEmpty()) return false;
        String me = new android.content.ComponentName(c, OfferReaderService.class).flattenToString();
        for (String s : enabled.split(":")) if (s.equalsIgnoreCase(me)) return true;
        return false;
    }

    @Override
    protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        CharSequence pkg = event.getPackageName();
        if (pkg != null && !UBER_DRIVER.contentEquals(pkg)) return;
        // Text carried by the event itself, kept as a fallback in case the window tree is empty.
        if (pkg != null) {
            eventLines.clear();
            for (CharSequence t : event.getText()) if (t != null && t.length() > 0) eventLines.add(t.toString());
            if (event.getContentDescription() != null) eventLines.add(event.getContentDescription().toString());
            AccessibilityNodeInfo src = event.getSource();
            if (src != null) collect(src, eventLines, 0);
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastScan < SCAN_THROTTLE_MS) {
            // Make sure the final state of a burst of changes still gets read.
            if (!scanQueued) { scanQueued = true; main.postDelayed(queuedScan, SCAN_THROTTLE_MS); }
            return;
        }
        scan();
    }

    private void scan() {
        lastScan = SystemClock.uptimeMillis();
        List<String> lines = new ArrayList<>();
        StringBuilder diag = new StringBuilder();
        boolean sawUber = false;

        // The offer card can be its own window, so read every Uber window on screen.
        List<AccessibilityWindowInfo> windows = getWindows();
        diag.append("windows: ").append(windows == null ? "null" : windows.size()).append('\n');
        if (windows != null) {
            for (AccessibilityWindowInfo w : windows) {
                AccessibilityNodeInfo root = w.getRoot();
                CharSequence p = root == null ? null : root.getPackageName();
                diag.append(" - type ").append(w.getType()).append(' ')
                        .append(p == null ? "(no root)" : p);
                if (p != null && UBER_DRIVER.contentEquals(p)) {
                    sawUber = true;
                    int before = lines.size();
                    collect(root, lines, 0);
                    diag.append(" → ").append(lines.size() - before).append(" lines");
                }
                diag.append('\n');
            }
        }
        if (!sawUber) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null
                    && UBER_DRIVER.contentEquals(root.getPackageName())) {
                sawUber = true;
                collect(root, lines, 0);
                diag.append("active window: Uber → ").append(lines.size()).append(" lines\n");
            }
        }
        if (lines.isEmpty() && !eventLines.isEmpty()) {
            lines.addAll(eventLines);
            sawUber = true;
            diag.append("used event text → ").append(lines.size()).append(" lines\n");
        }
        if (!sawUber) { scheduleHide(); return; }

        OfferParser.Offer offer = OfferParser.parse(lines);
        saveDebug(diag, lines, offer);

        if (offer == null) { dismissedSignature = null; scheduleHide(); return; }

        lastSeenOffer = SystemClock.uptimeMillis();
        if (offer.signature().equals(dismissedSignature)) return; // you tapped it away
        Verdict v = Verdict.of(offer.payout, offer.km, offer.minutes, Prefs.loadRules(this));
        if (v == null) return;
        if (!offer.signature().equals(shownSignature) || bubble == null) {
            shownSignature = offer.signature();
            show(v);
        }
    }

    private void collect(AccessibilityNodeInfo node, List<String> out, int depth) {
        if (node == null || depth > 80 || out.size() > 1500) return;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        if (t != null && t.length() > 0) out.add(t.toString());
        if (d != null && d.length() > 0 && (t == null || !d.toString().contentEquals(t))) out.add(d.toString());
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    private void saveDebug(StringBuilder diag, List<String> lines, OfferParser.Offer offer) {
        StringBuilder sb = new StringBuilder(diag).append("---\n");
        if (lines.isEmpty()) sb.append("(Uber gave no readable text)\n");
        for (String l : lines) { if (sb.length() > 3000) break; sb.append(l.replace('\n', ' ')).append('\n'); }
        String result = offer == null ? "No offer recognised on this screen"
                : "Read: " + Fmt.money(offer.payout) + ", " + Fmt.km(offer.km) + ", " + Fmt.minutes(offer.minutes);
        Prefs.get(this).edit()
                .putString(Prefs.KEY_LAST_TEXT, sb.toString())
                .putString(Prefs.KEY_LAST_RESULT, result)
                .putLong(Prefs.KEY_LAST_TIME, System.currentTimeMillis())
                .apply();
    }

    // ---------- bubble ----------

    private void show(Verdict v) {
        if (wm == null) return;
        if (bubble == null) createBubble();
        bubbleTitle.setText(v.label());
        bubbleSub.setText(Fmt.money(v.perKm) + " per km");
        statPayout.setText(Fmt.money(v.payout));
        statKm.setText(Fmt.km(v.km));
        statMin.setText(Fmt.minutes(v.minutes));
        statGas.setText(Fmt.money(v.gas));
        statLeft.setText(Fmt.money(v.profit));
        statHour.setText(Fmt.perHour(v.perHour));
        // Night drive: solid verdict colour, dark text and icon on it, darker tiles for the numbers.
        ((GradientDrawable) bubble.getBackground()).setColor(v.color());
        bubbleTitle.setTextColor(v.onColor());
        bubbleSub.setTextColor(v.onColor());
        bubbleClose.setTextColor(v.onColor());
        bubbleIcon.setImageResource(v.call == Verdict.Call.ACCEPT ? R.drawable.ic_verdict_accept
                : v.call == Verdict.Call.OK ? R.drawable.ic_verdict_ok : R.drawable.ic_verdict_decline);
        for (GradientDrawable tile : statTiles) tile.setColor(v.innerColor());
        if (!bubble.isAttachedToWindow()) {
            try { wm.addView(bubble, lp); } catch (Exception ignored) { return; }
        }
        main.removeCallbacks(hideAnyway);
        main.postDelayed(hideAnyway, MAX_SHOW_MS);
    }

    private void scheduleHide() {
        if (bubble == null) return;
        main.removeCallbacks(hideIfGone);
        main.postDelayed(hideIfGone, HIDE_AFTER_GONE_MS);
    }

    private void hide() {
        main.removeCallbacks(hideAnyway);
        shownSignature = null;
        if (bubble != null && bubble.isAttachedToWindow()) {
            try { wm.removeView(bubble); } catch (Exception ignored) { }
        }
        if (bubble != null) {
            // Reset any swipe so the next offer's bubble shows in place.
            if (swipeAnim != null) { swipeAnim.removeAllListeners(); swipeAnim.cancel(); swipeAnim = null; }
            lp.x = 0;
            bubble.setAlpha(1f);
        }
    }

    /** Moves the bubble sideways during a swipe, fading it as it goes. */
    private void slideTo(int x) {
        if (bubble == null || !bubble.isAttachedToWindow()) return;
        lp.x = x;
        bubble.setAlpha(Math.max(0.2f, 1f - Math.abs(x) / (float) Math.max(1, bubble.getWidth())));
        try { wm.updateViewLayout(bubble, lp); } catch (Exception ignored) { }
    }

    private LinearLayout statRow(int marginTop) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = marginTop;
        rowLp.setMarginEnd(dp(4));
        bubble.addView(row, rowLp);
        return row;
    }

    /** One tile: small label over a big number. Returns the number's view. */
    private TextView addStat(LinearLayout row, String label) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable cellBg = new GradientDrawable();
        cellBg.setCornerRadius(dp(12));
        cellBg.setColor(0xFF0A3A1C);
        cell.setBackground(cellBg);
        statTiles.add(cellBg);

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(0xCCFFFFFF);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        TextView value = new TextView(this);
        value.setTextColor(0xFFFFFFFF);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        value.setMaxLines(1);
        cell.addView(name);
        cell.addView(value);

        LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (row.getChildCount() > 0) cellLp.setMarginStart(dp(8));
        row.addView(cell, cellLp);
        return value;
    }

    /** Closed by the driver: keep it hidden for this offer. */
    private void dismissBubble() {
        dismissedSignature = shownSignature;
        hide();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void createBubble() {
        // Card layout: header (verdict, $/km, close) then two rows of three numbers.
        bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(16), dp(14), dp(12), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        bg.setColor(0xFF22C55E);
        bubble.setBackground(bg);
        bubble.setElevation(dp(8));

        bubbleTitle = new TextView(this);
        bubbleTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        bubbleTitle.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        bubbleSub = new TextView(this);
        bubbleSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        bubbleSub.setTypeface(Typeface.DEFAULT_BOLD);
        bubbleIcon = new ImageView(this);
        bubbleIcon.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        iconLp.setMarginEnd(dp(8));
        titleRow.addView(bubbleIcon, iconLp);
        titleRow.addView(bubbleTitle);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(titleRow);
        titles.addView(bubbleSub);

        // Close button: big enough to hit while driving.
        TextView close = bubbleClose = new TextView(this);
        close.setText("✕");
        close.setContentDescription("Close");
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        close.setGravity(Gravity.CENTER);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setShape(GradientDrawable.OVAL);
        closeBg.setColor(0x26000000);
        close.setBackground(closeBg);
        close.setOnClickListener(v -> dismissBubble());

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(titles, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        closeLp.setMarginStart(dp(12));
        header.addView(close, closeLp);
        bubble.addView(header);

        LinearLayout row1 = statRow(dp(12));
        statPayout = addStat(row1, "Payout");
        statKm = addStat(row1, "Distance");
        statMin = addStat(row1, "Time");
        LinearLayout row2 = statRow(dp(8));
        statGas = addStat(row2, "Gas");
        statLeft = addStat(row2, "Left");
        statHour = addStat(row2, "Per hour");

        lp = new WindowManager.LayoutParams(
                getResources().getDisplayMetrics().widthPixels - dp(24),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, // lets a swipe slide it off screen
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = Prefs.get(this).getInt(Prefs.KEY_BUBBLE_Y, dp(90));

        // Drag up/down to move it out of the way; swipe left/right or ✕ to close.
        bubble.setOnTouchListener(new android.view.View.OnTouchListener() {
            static final int NONE = 0, VERTICAL = 1, HORIZONTAL = 2;
            float startRawX, startRawY; int startY; int dir;
            @Override public boolean onTouch(android.view.View view, MotionEvent e) {
                float dx = e.getRawX() - startRawX, dy = e.getRawY() - startRawY;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (swipeAnim != null) { swipeAnim.cancel(); swipeAnim = null; slideTo(0); }
                        startRawX = e.getRawX(); startRawY = e.getRawY(); startY = lp.y; dir = NONE;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (dir == NONE && Math.hypot(dx, dy) > dp(8)) {
                            dir = Math.abs(dx) > Math.abs(dy) ? HORIZONTAL : VERTICAL;
                        }
                        if (dir == VERTICAL) {
                            lp.y = Math.max(0, startY + (int) dy);
                            try { wm.updateViewLayout(bubble, lp); } catch (Exception ignored) { }
                        } else if (dir == HORIZONTAL) {
                            slideTo((int) dx);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dir == VERTICAL) {
                            Prefs.get(OfferReaderService.this).edit().putInt(Prefs.KEY_BUBBLE_Y, lp.y).apply();
                        } else if (dir == HORIZONTAL) {
                            boolean away = Math.abs(dx) > bubble.getWidth() / 3f;
                            int end = away ? (int) Math.signum(dx) * getResources().getDisplayMetrics().widthPixels : 0;
                            swipeAnim = ValueAnimator.ofInt(lp.x, end).setDuration(150);
                            swipeAnim.addUpdateListener(a -> slideTo((int) a.getAnimatedValue()));
                            if (away) swipeAnim.addListener(new AnimatorListenerAdapter() {
                                @Override public void onAnimationEnd(Animator a) { dismissBubble(); }
                            });
                            swipeAnim.start();
                        } // a plain tap does nothing: close with ✕ or a swipe
                        return true;
                }
                return false;
            }
        });
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onDestroy() {
        hide();
        super.onDestroy();
    }
}
