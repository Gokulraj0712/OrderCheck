package ca.gokul.ordercheck;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Watches the gig driver apps in {@link GigApps} (read-only): Uber Driver, Lyft, DoorDash,
 * Instacart and more. When an offer appears it reads the payout and distance and shows a
 * bubble on top: one glass card per offer, stacked when an app shows several at once.
 * It never taps, clicks or accepts anything.
 *
 * <p>Reading the other app's screen is slow (every node is a call into that app), so it runs
 * on a background thread: the main thread only draws the bubble and handles taps on it, and
 * stays free even while a busy screen is being read.
 */
public class OfferReaderService extends AccessibilityService {

    /** Shortest gap between the start of two reads; a burst of events gives one read now and one after. */
    private static final long SCAN_GAP_MS = 120;
    private static final long HIDE_AFTER_GONE_MS = 1500;
    /**
     * The gig app can't be read because system UI covers it (a heads-up notification, a chat
     * bubble): keep the bubble this long, so the offer doesn't vanish under a notification.
     */
    private static final long HIDE_WHEN_COVERED_MS = 8000;
    private static final long MAX_SHOW_MS = 45_000;
    /**
     * A closed offer stays closed until no offer has been read for this long. Long enough to
     * outlast a heads-up notification (5–8 s), during which the app can read as empty.
     */
    private static final long FORGET_CLOSED_MS = 15_000;
    /**
     * While the bubble is up, read the screen at least this often. Events only come from the
     * gig apps, so without this nothing would notice the driver going Home or to another app.
     */
    private static final long RECHECK_MS = 1000;
    /** How long an event's own text may stand in for the screen. */
    private static final long EVENT_FRESH_MS = 2000;
    /** Cards shown at once; closing one brings up the next. */
    private static final int MAX_CARDS = 3;

    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private LinearLayout stack;
    private WindowManager.LayoutParams lp;
    /** Reads the app's screen off the main thread. */
    private HandlerThread workThread;
    private Handler work;
    private final AtomicBoolean scanPosted = new AtomicBoolean();
    private volatile long lastScanStart;
    /** A copy of the latest event from a watched app, for the event-text fallback. */
    private volatile AccessibilityEvent lastEvent;
    /** What was last saved for Last screen read (worker thread only). */
    private String lastDebug = "";
    private long lastSeenOffer;
    private boolean forgetQueued, destroyed;
    /** How long with no offer read before {@link #hideIfGone} hides the bubble. */
    private long hideAfter = HIDE_AFTER_GONE_MS;
    /** Apps turned off on the Apps screen; kept up to date by {@link #prefsListener}. */
    private volatile java.util.Set<String> appsOff = new HashSet<>();
    /** The app the offers on screen came from. */
    private GigApps.App offerApp = GigApps.UBER;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> { if (Prefs.KEY_APPS_OFF.equals(key)) appsOff = Prefs.appsOff(this); };

    /** Offers on screen now that the driver hasn't closed, in screen order. */
    private List<OfferParser.Offer> open = new ArrayList<>();
    /** Keys of the cards in the bubble, to redraw only when the offers change. */
    private final List<String> shownKeys = new ArrayList<>();
    /** Offers closed with ✕ or a swipe (by {@link OfferParser.Offer#key()}). */
    private final Set<String> closed = new HashSet<>();
    /** Offers already put in History while they're on screen (by key). */
    private final Set<String> recorded = new HashSet<>();
    /** Cards opened up to show every number while several are stacked. */
    private final Set<String> expanded = new HashSet<>();

    private final Runnable hideIfGone = () -> {
        if (SystemClock.uptimeMillis() - lastSeenOffer >= hideAfter) hide();
    };
    /** Up too long: close what's showing so it doesn't come straight back. */
    private final Runnable hideAnyway = () -> { closed.addAll(shownKeys); hide(); };
    /** Offers gone for a while: a closed one may show again if it ever comes back. */
    private final Runnable forgetClosed = () -> {
        forgetQueued = false; closed.clear(); expanded.clear(); recorded.clear();
    };
    private final Runnable scanTask = () -> { scanPosted.set(false); scan(); };
    private final Runnable recheck = new Runnable() {
        @Override public void run() {
            if (destroyed || stack == null || !stack.isAttachedToWindow()) return;
            requestScan();
            main.postDelayed(this, RECHECK_MS);
        }
    };

    /** Whether the driver has turned this service on in accessibility settings. */
    static boolean isOn(android.content.Context c) {
        String enabled = android.provider.Settings.Secure.getString(c.getContentResolver(),
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null || enabled.isEmpty()) return false;
        // Compare as components: the setting may hold "pkg/.Class" or "pkg/pkg.Class".
        android.content.ComponentName me = new android.content.ComponentName(c, OfferReaderService.class);
        for (String s : enabled.split(":")) {
            if (me.equals(android.content.ComponentName.unflattenFromString(s))) return true;
        }
        return false;
    }

    @Override
    protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        appsOff = Prefs.appsOff(this);
        Prefs.get(this).registerOnSharedPreferenceChangeListener(prefsListener);
        workThread = new HandlerThread("offer-reader");
        workThread.start();
        work = new Handler(workThread.getLooper());
    }

    /** The app if it's one we read and the driver hasn't turned it off, else null. */
    private GigApps.App watched(CharSequence pkg) {
        GigApps.App a = GigApps.byPackage(pkg);
        return a == null || appsOff.contains(a.pkg) ? null : a;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        CharSequence pkg = event.getPackageName();
        if (pkg != null && watched(pkg) == null) return;
        // Keep a copy (the system reuses the event) for the event-text fallback; it's read later.
        if (pkg != null) lastEvent = copy(event);
        requestScan();
    }

    @SuppressWarnings("deprecation")
    private static AccessibilityEvent copy(AccessibilityEvent e) {
        return Build.VERSION.SDK_INT >= 33 ? new AccessibilityEvent(e) : AccessibilityEvent.obtain(e);
    }

    /** Reads the screen now, or right after the read in progress, never more than one queued. */
    private void requestScan() {
        if (work == null || !scanPosted.compareAndSet(false, true)) return;
        long wait = lastScanStart + SCAN_GAP_MS - SystemClock.uptimeMillis();
        work.postDelayed(scanTask, Math.max(0, wait));
    }

    /** Worker thread: reads every window of the gig app, finds offers, hands them to the main thread. */
    private void scan() {
        lastScanStart = SystemClock.uptimeMillis();
        List<String> lines = new ArrayList<>();
        StringBuilder diag = new StringBuilder();
        GigApps.App seen = null;
        boolean otherApp = false; // another app's screen is in front (the driver left the gig app)

        // The offer card can be its own window, so read every window of a gig app on screen.
        List<AccessibilityWindowInfo> windows = getWindows();
        diag.append("windows: ").append(windows == null ? "null" : windows.size()).append('\n');
        if (windows != null) {
            for (AccessibilityWindowInfo w : windows) {
                AccessibilityNodeInfo root = w.getRoot();
                CharSequence p = root == null ? null : root.getPackageName();
                diag.append(" - type ").append(w.getType()).append(' ')
                        .append(p == null ? "(no root)" : p);
                GigApps.App app = watched(p);
                if (app == null && p != null && w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                        && (w.isActive() || w.isFocused()) && !getPackageName().contentEquals(p)) {
                    otherApp = true;
                }
                if (app != null && (seen == null || seen == app)) {
                    seen = app;
                    int before = lines.size();
                    collect(root, lines, 0);
                    diag.append(" → ").append(lines.size() - before).append(" lines");
                }
                diag.append('\n');
            }
        }
        if (seen == null) {
            // Android can still call a gig app the active window after the driver went Home, and
            // hand back a cached copy of its screen: read it fresh, and only if it's on screen.
            AccessibilityNodeInfo root = getRootInActiveWindow();
            GigApps.App app = root == null ? null : watched(root.getPackageName());
            if (app != null && (!root.refresh() || !root.isVisibleToUser())) {
                otherApp = true;
                app = null;
            }
            if (app != null) {
                seen = app;
                collect(root, lines, 0);
                diag.append("active window: ").append(app.name).append(" → ").append(lines.size()).append(" lines\n");
            }
        }
        // The latest event's own text, only while it's fresh (it's kept after the app goes away).
        AccessibilityEvent ev = lastEvent;
        GigApps.App evApp = ev == null || otherApp
                || SystemClock.uptimeMillis() - ev.getEventTime() > EVENT_FRESH_MS ? null : watched(ev.getPackageName());
        if (lines.isEmpty() && evApp != null) {
            for (CharSequence t : ev.getText()) if (t != null && t.length() > 0) lines.add(t.toString());
            if (ev.getContentDescription() != null) lines.add(ev.getContentDescription().toString());
            collect(ev.getSource(), lines, 0);
            if (!lines.isEmpty()) {
                seen = evApp;
                diag.append("used event text → ").append(lines.size()).append(" lines\n");
            }
        }
        if (seen == null) {
            // Not readable: another app is in front, or system UI covers the gig app.
            long after = otherApp ? HIDE_AFTER_GONE_MS : HIDE_WHEN_COVERED_MS;
            main.post(() -> scheduleHide(after));
            return;
        }
        diag.insert(0, "app: " + seen.name + "\n");

        List<OfferParser.Offer> offers = OfferParser.parseAll(lines);
        saveDebug(diag, lines, offers);
        GigApps.App app = seen;
        main.post(() -> show(app, offers));
    }

    /** Main thread: shows the offers just read, minus the ones the driver closed. */
    private void show(GigApps.App seen, List<OfferParser.Offer> offers) {
        if (destroyed) return;
        if (offers.isEmpty()) {
            // Empty reads happen all the time while an app redraws or a notification is up:
            // only forget closed offers when no offer is read again for a while.
            if (!forgetQueued) { forgetQueued = true; main.postDelayed(forgetClosed, FORGET_CLOSED_MS); }
            scheduleHide();
            return;
        }
        main.removeCallbacks(forgetClosed);
        forgetQueued = false;
        lastSeenOffer = SystemClock.uptimeMillis();
        if (seen != offerApp) { offerApp = seen; shownKeys.clear(); } // redraw with the app's name
        record(offers);
        List<OfferParser.Offer> still = new ArrayList<>();
        for (OfferParser.Offer o : offers) if (!closed.contains(o.key())) still.add(o);
        open = still;
        render(false);
    }

    /** Adds offers seen for the first time to History, with the verdict they got now (saved off the main thread). */
    private void record(List<OfferParser.Offer> offers) {
        List<OfferParser.Offer> fresh = new ArrayList<>();
        for (OfferParser.Offer o : offers) if (recorded.add(o.key())) fresh.add(o);
        if (fresh.isEmpty() || work == null) return;
        String pkg = offerApp.pkg;
        work.post(() -> saveToHistory(fresh, pkg));
    }

    private void saveToHistory(List<OfferParser.Offer> fresh, String pkg) {
        Rules rules = Prefs.loadRules(this);
        List<History.Entry> history = Prefs.loadHistory(this);
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (OfferParser.Offer o : fresh) {
            Verdict v = Verdict.of(o.payout, o.km, o.minutes, rules);
            if (v != null) changed |= History.add(history, History.Entry.of(now, v, pkg));
        }
        if (changed) Prefs.saveHistory(this, history);
    }

    private void collect(AccessibilityNodeInfo node, List<String> out, int depth) {
        if (node == null || depth > 80 || out.size() > 1500) return;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        if (t != null && t.length() > 0) out.add(t.toString());
        if (d != null && d.length() > 0 && (t == null || !d.toString().contentEquals(t))) out.add(d.toString());
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    private void saveDebug(StringBuilder diag, List<String> lines, List<OfferParser.Offer> offers) {
        StringBuilder sb = new StringBuilder(diag).append("---\n");
        if (lines.isEmpty()) sb.append("(the app gave no readable text)\n");
        for (String l : lines) { if (sb.length() > 3000) break; sb.append(l.replace('\n', ' ')).append('\n'); }
        StringBuilder result = new StringBuilder();
        if (offers.isEmpty()) result.append("No offer recognised on this screen");
        else {
            result.append("Read: ");
            if (offers.size() > 1) result.append(offers.size()).append(" offers. ");
            for (int i = 0; i < offers.size(); i++) {
                OfferParser.Offer o = offers.get(i);
                if (i > 0) result.append("; ");
                result.append(Fmt.money(o.payout)).append(", ").append(Fmt.km(o.km))
                        .append(", ").append(Fmt.minutes(o.minutes));
            }
        }
        // Only write when something changed: reads come several times a second.
        String text = sb.toString(), res = result.toString();
        String now = diagFree(text) + '\u0000' + res;
        if (now.equals(lastDebug)) return;
        lastDebug = now;
        Prefs.get(this).edit()
                .putString(Prefs.KEY_LAST_TEXT, text)
                .putString(Prefs.KEY_LAST_RESULT, res)
                .putLong(Prefs.KEY_LAST_TIME, System.currentTimeMillis())
                .apply();
    }

    /** The read text without the window list, which changes with every notification. */
    private static String diagFree(String text) {
        int i = text.indexOf("---\n");
        return i < 0 ? text : text.substring(i);
    }

    // ---------- bubble: one glass card per offer, stacked ----------

    /** Draws the cards for {@link #open}, only when the offers change (or {@code force}). */
    private void render(boolean force) {
        if (wm == null) return;
        if (open.isEmpty()) { hide(); return; }
        List<String> keys = new ArrayList<>();
        for (OfferParser.Offer o : open) keys.add(o.key());
        boolean attached = stack != null && stack.isAttachedToWindow();
        if (!force && attached && keys.equals(shownKeys)) return;

        Rules rules = Prefs.loadRules(this);
        if (stack == null) createStack();
        List<String> before = new ArrayList<>(shownKeys);
        stack.removeAllViews();

        int count = open.size(), shown = Math.min(count, MAX_CARDS), best = -1;
        List<Verdict> verdicts = new ArrayList<>();
        for (OfferParser.Offer o : open) verdicts.add(Verdict.of(o.payout, o.km, o.minutes, rules));
        if (count > 1) {
            for (int i = 0; i < count; i++) {
                Verdict v = verdicts.get(i);
                if (v != null && (best < 0 || v.perKm > verdicts.get(best).perKm)) best = i;
            }
        }
        for (int i = 0; i < shown; i++) {
            Verdict v = verdicts.get(i);
            if (v == null) continue;
            String key = keys.get(i);
            boolean compact = count > 1 && !expanded.contains(key);
            View card = card(v, rules, key, i, count, i == best, compact);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (stack.getChildCount() > 0) clp.topMargin = dp(8);
            stack.addView(card, clp);
            if (!before.contains(key)) {
                card.setAlpha(0f);
                card.setTranslationY(-dp(12));
                card.animate().alpha(1f).translationY(0).setStartDelay(60L * i).setDuration(220).start();
            }
        }
        if (count > shown) stack.addView(morePill(count - shown), morePillParams());

        shownKeys.clear();
        shownKeys.addAll(keys);
        if (!stack.isAttachedToWindow()) {
            try { wm.addView(stack, lp); } catch (Exception ignored) { shownKeys.clear(); return; }
            main.removeCallbacks(recheck);
            main.postDelayed(recheck, RECHECK_MS);
        }
        main.removeCallbacks(hideIfGone);
        main.removeCallbacks(hideAnyway);
        main.postDelayed(hideAnyway, MAX_SHOW_MS);
    }

    private void scheduleHide() {
        scheduleHide(HIDE_AFTER_GONE_MS);
    }

    /**
     * Hides the bubble once no offer has been read for {@code after} ms. Counted from the last
     * offer read, so reads that keep coming (once a second while it's up) don't push it back.
     */
    private void scheduleHide(long after) {
        if (stack == null || !stack.isAttachedToWindow()) return;
        hideAfter = after;
        main.removeCallbacks(hideIfGone);
        main.postDelayed(hideIfGone, Math.max(0, after - (SystemClock.uptimeMillis() - lastSeenOffer)));
    }

    private void hide() {
        main.removeCallbacks(recheck);
        main.removeCallbacks(hideAnyway);
        main.removeCallbacks(hideIfGone);
        shownKeys.clear();
        if (stack != null && stack.isAttachedToWindow()) {
            try { wm.removeView(stack); } catch (Exception ignored) { }
        }
    }

    /** Closed by the driver: this offer stays closed while it's on screen. */
    private void close(String key) {
        closed.add(key);
        expanded.remove(key);
        List<OfferParser.Offer> still = new ArrayList<>();
        for (OfferParser.Offer o : open) if (!o.key().equals(key)) still.add(o);
        open = still;
        render(true);
    }

    private void createStack() {
        stack = new LinearLayout(this);
        stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(0, dp(4), 0, dp(12)); // room for the cards' shadow
        lp = new WindowManager.LayoutParams(
                getResources().getDisplayMetrics().widthPixels - dp(20),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = Prefs.get(this).getInt(Prefs.KEY_BUBBLE_Y, dp(90));
    }

    /**
     * One offer: a dark glass card with a header in the verdict colour (verdict, $/km, ✕), then
     * the money left (big), the numbers, the rule scale and how far it is from the next verdict. Compact (no numbers or scale) while several are stacked; tap to open.
     */
    @SuppressLint({"ClickableViewAccessibility", "SetTextI18n"})
    private View card(Verdict v, Rules rules, String key, int index, int count, boolean best, boolean compact) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setColor(0xF20D1813);
        bg.setStroke(dp(1), 0x29FFFFFF);
        card.setBackground(bg);
        card.setClipToOutline(true);
        card.setElevation(dp(6));

        // Coloured header: the verdict and $/km, readable at a glance.
        LinearLayout head = row();
        head.setBackgroundColor(v.color());
        head.setPadding(dp(14), dp(compact ? 6 : 8), dp(8), dp(compact ? 6 : 8));
        ImageView icon = new ImageView(this);
        icon.setImageResource(v.call == Verdict.Call.ACCEPT ? R.drawable.ic_verdict_accept
                : v.call == Verdict.Call.OK ? R.drawable.ic_verdict_ok : R.drawable.ic_verdict_decline);
        icon.setColorFilter(v.onColor());
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(22), dp(22));
        ilp.setMarginEnd(dp(8));
        head.addView(icon, ilp);
        head.addView(text(v.label(), compact ? 19 : 22, v.onColor(), true));
        {
            String where = offerApp.shortName + (count > 1 ? " · " + (index + 1) + " of " + count : "");
            TextView of = text(where, 12, (0xB3 << 24) | (v.onColor() & 0xFFFFFF), false);
            of.setPadding(dp(8), 0, 0, 0);
            head.addView(of);
        }
        if (best) {
            TextView b = text("Best", 12, v.onColor(), true);
            GradientDrawable bb = new GradientDrawable();
            bb.setCornerRadius(dp(99));
            bb.setColor(0x26000000);
            b.setBackground(bb);
            b.setPadding(dp(8), dp(2), dp(8), dp(2));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.setMarginStart(dp(8));
            head.addView(b, blp);
        }
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView perKm = text(Fmt.perKm(v.perKm), compact ? 18 : 20, v.onColor(), true);
        perKm.setPadding(dp(8), 0, dp(8), 0);
        head.addView(perKm);
        TextView x = text("✕", 16, v.onColor(), true);
        x.setGravity(Gravity.CENTER);
        x.setContentDescription("Close this offer");
        GradientDrawable xb = new GradientDrawable();
        xb.setShape(GradientDrawable.OVAL);
        xb.setColor(0x26000000);
        x.setBackground(xb);
        x.setOnClickListener(c -> close(key));
        head.addView(x, new LinearLayout.LayoutParams(dp(40), dp(40)));
        card.addView(head, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Dark body: money left (big), then the numbers.
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(compact ? 8 : 10), dp(14), dp(compact ? 10 : 14));
        card.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout money = row();
        money.setGravity(Gravity.BOTTOM);
        money.addView(text(Fmt.money(v.profit), compact ? 26 : 32, 0xFFFFFFFF, true));
        TextView left = text("left after gas", 14, 0xFF8FA89D, false);
        left.setPadding(dp(6), 0, 0, dp(compact ? 4 : 6));
        money.addView(left);
        body.addView(money);

        if (compact) {
            TextView line = text(Fmt.money(v.payout) + " · " + Fmt.km(v.km) + " · " + Fmt.minutes(v.minutes)
                    + " · gas " + Fmt.money(v.gas), 13, 0xFFB8C7C0, false);
            body.addView(line);
        } else {
            LinearLayout stats = row();
            stats.setPadding(0, dp(8), 0, 0);
            stat(stats, "Payout", Fmt.money(v.payout));
            stat(stats, "Gas", Fmt.money(v.gas));
            stat(stats, "Distance", Fmt.km(v.km));
            stat(stats, "Time", Fmt.minutes(v.minutes));
            stat(stats, "Per hour", Fmt.perHour(v.perHour));
            body.addView(stats);

            BubbleScale scale = new BubbleScale(this);
            scale.set(rules, v.perKm, v.color());
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(10);
            body.addView(scale, slp);
        }

        TextView hint = text(OfferHint.of(v, rules), 13, v.color(), true);
        hint.setPadding(0, dp(compact ? 4 : 8), 0, 0);
        body.addView(hint);

        card.setContentDescription(v.label() + ". " + Fmt.money(v.profit) + " left, "
                + Fmt.perKm(v.perKm) + ". " + OfferHint.of(v, rules));
        card.setOnTouchListener(new CardTouch(card, key, count > 1));
        return card;
    }

    /**
     * Drag a card up or down to move the bubble; swipe it sideways to close that offer;
     * tap it (when several are stacked) to show or hide its numbers.
     */
    private final class CardTouch implements View.OnTouchListener {
        private static final int NONE = 0, VERTICAL = 1, HORIZONTAL = 2;
        private final View card;
        private final String key;
        private final boolean canExpand;
        private float startRawX, startRawY;
        private int startY, dir;

        CardTouch(View card, String key, boolean canExpand) {
            this.card = card; this.key = key; this.canExpand = canExpand;
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouch(View view, MotionEvent e) {
            float dx = e.getRawX() - startRawX, dy = e.getRawY() - startRawY;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    card.animate().cancel();
                    startRawX = e.getRawX(); startRawY = e.getRawY(); startY = lp.y; dir = NONE;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dir == NONE && Math.hypot(dx, dy) > dp(8)) {
                        dir = Math.abs(dx) > Math.abs(dy) ? HORIZONTAL : VERTICAL;
                    }
                    if (dir == VERTICAL) {
                        lp.y = Math.max(0, startY + (int) dy);
                        try { wm.updateViewLayout(stack, lp); } catch (Exception ignored) { }
                    } else if (dir == HORIZONTAL) {
                        card.setTranslationX(dx);
                        card.setAlpha(Math.max(0.2f, 1f - Math.abs(dx) / Math.max(1f, card.getWidth())));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dir == VERTICAL) {
                        Prefs.get(OfferReaderService.this).edit().putInt(Prefs.KEY_BUBBLE_Y, lp.y).apply();
                    } else if (dir == HORIZONTAL) {
                        if (Math.abs(dx) > card.getWidth() / 3f) {
                            card.animate().translationX(Math.signum(dx) * card.getWidth()).alpha(0f)
                                    .setDuration(150).withEndAction(() -> close(key)).start();
                        } else {
                            card.animate().translationX(0).alpha(1f).setDuration(150).start();
                        }
                    } else if (canExpand && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        if (!expanded.remove(key)) expanded.add(key);
                        render(true);
                    }
                    return true;
            }
            return false;
        }
    }

    private TextView morePill(int more) {
        TextView t = text("+" + more + (more == 1 ? " more offer" : " more offers") + " · close one to see it",
                12, 0xFFB8C7C0, false);
        GradientDrawable b = new GradientDrawable();
        b.setCornerRadius(dp(99));
        b.setColor(0xE60D1813);
        b.setStroke(dp(1), 0x29FFFFFF);
        t.setBackground(b);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        return t;
    }

    private LinearLayout.LayoutParams morePillParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = dp(8);
        return p;
    }

    /** One number: small label over a bold value. */
    private void stat(LinearLayout row, String label, String value) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.addView(text(label, 11, 0xFF8FA89D, false));
        TextView v = text(value, 15, 0xFFFFFFFF, true);
        v.setMaxLines(1);
        cell.addView(v);
        row.addView(cell, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onDestroy() {
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(prefsListener);
        destroyed = true;
        main.removeCallbacksAndMessages(null);
        if (workThread != null) workThread.quitSafely();
        work = null;
        hide();
        super.onDestroy();
    }
}
