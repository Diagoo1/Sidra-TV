package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * SIDRA Floating Cards Overlay Service (TV-native, lightweight, zero-interference).
 *
 * - Uses official WindowManager + TYPE_APPLICATION_OVERLAY (Settings.canDrawOverlays).
 * - Non-focusable, non-touchable (FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_NOT_TOUCH_MODAL | FLAG_LAYOUT_IN_SCREEN)
 *   so remote D-pad, touch, audio focus, and video playback are NEVER intercepted.
 * - Zero Root, zero Accessibility abuse, zero permanent WakeLock, zero 60fps loop!
 * - Shares TV's existing PrayerTimes, Place, Dates, Weather, DeviceStatus, Content, and Glass data.
 * - Supports OLED burn-in protection (optional micro pixel-shift, periodic rest-hide, dimming).
 * - Tears down all overlay windows, cancels all timers, and calls stopSelf() immediately when disabled.
 */
public final class FloatingCardsService extends Service {
    static volatile boolean running = false;
    static volatile int activeWindowCount = 0;

    private static final String CH_ID = "floating_cards";
    private static final int NOTIF_ID = 19;
    private static final String ACTION_SYNC = "sync";
    private static final String ACTION_SHOW_NOW = "show_now";
    private static final String ACTION_HIDE_NOW = "hide_now";
    private static final String ACTION_STOP = "stop";

    // Subtle 8-point OLED orbital shift table (in dp)
    private static final int[][] OLED_ORBIT_DP = {
        {0, 0}, {4, 0}, {4, 4}, {0, 4}, {-4, 4}, {-4, 0}, {-4, -4}, {0, -4}
    };

    private final Handler main = new Handler(Looper.getMainLooper());
    private ExecutorService bg;
    private WindowManager wm;
    private FloatingCardsConfig cfg = FloatingCardsConfig.defaults();
    private final Map<String, android.widget.FrameLayout> windows = new HashMap<>();
    private final Map<String, WindowManager.LayoutParams> windowParams = new HashMap<>();

    private Content.Verse[] cachedVerses;
    private Content.Dhikr[] cachedAdhkar;
    private int contentRotIdx = 0;
    private int oledPhase = 0;
    private long lastOledStepMs = 0L;
    private long serviceStartMs = 0L;
    private long onDemandUntilMs = 0L;
    private String onDemandCardId = null;
    private boolean forceHidden = false;
    private DeviceStatus.Snap cachedDeviceSnap;
    private long lastDeviceReadMs = 0L;

    // Main thread only. Preview is transient and never writes the profile on arrow presses.
    private static FloatingCardsService instance;
    private static FloatingCardsConfig.CardSpec draft;

    static void previewPosition(Context ctx, FloatingCardsConfig.CardSpec card) {
        draft = card;
        startCompat(ctx, new Intent(ctx, FloatingCardsService.class).setAction(ACTION_SYNC));
    }

    static void endPosition(Context ctx) {
        draft = null;
        sync(ctx);
    }

    static void movePreview() {
        FloatingCardsService service = instance;
        if (service == null || draft == null) return;
        View view = service.windows.get(draft.id);
        WindowManager.LayoutParams lp = service.windowParams.get(draft.id);
        if (view == null || lp == null || !view.isAttachedToWindow()) return;
        position(lp, draft, service.getResources().getDisplayMetrics(), 0, 0);
        try { service.wm.updateViewLayout(view, lp); }
        catch (IllegalArgumentException detached) { /* Overlay permission changed during editing. */ }
    }

    static void sync(Context ctx) {
        FloatingCardsConfig c = FloatingCardsConfig.load(ctx);
        if (!c.enabled || !FloatingCardsConfig.canDrawOverlays(ctx)) {
            stop(ctx);
            return;
        }
        Intent i = new Intent(ctx, FloatingCardsService.class).setAction(ACTION_SYNC);
        startCompat(ctx, i);
    }

    static void showOnDemand(Context ctx, String cardId, int seconds) {
        if (!FloatingCardsConfig.canDrawOverlays(ctx)) return;
        Intent i = new Intent(ctx, FloatingCardsService.class)
            .setAction(ACTION_SHOW_NOW)
            .putExtra("card_id", cardId == null ? "" : cardId)
            .putExtra("sec", FloatingCardsConfig.clampInt(seconds, 5, 180));
        startCompat(ctx, i);
    }

    static void hideNow(Context ctx) {
        if (!running) return;
        Intent i = new Intent(ctx, FloatingCardsService.class).setAction(ACTION_HIDE_NOW);
        try { ctx.startService(i); } catch (RuntimeException ignored) {}
    }

    static void stop(Context ctx) {
        try {
            ctx.stopService(new Intent(ctx, FloatingCardsService.class));
        } catch (RuntimeException ignored) {}
        running = false;
        activeWindowCount = 0;
    }

    private static void startCompat(Context ctx, Intent i) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (RuntimeException ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        bg = Executors.newSingleThreadExecutor();
        // The periodic cards count from when they were first put up, not from each time the service starts: a television that
        // force stops us for every video would otherwise show one over each of them. A restart of the television starts afresh.
        long now = System.currentTimeMillis(), booted = now - android.os.SystemClock.elapsedRealtime();
        android.content.SharedPreferences kept = getSharedPreferences("sidra_floating", MODE_PRIVATE);
        serviceStartMs = kept.getLong("since", 0);
        if (serviceStartMs < booted || serviceStartMs > now) kept.edit().putLong("since", serviceStartMs = now).apply();
        lastOledStepMs = now;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startAsForeground();
        String act = intent != null ? intent.getAction() : ACTION_SYNC;
        cfg = FloatingCardsConfig.load(this);

        if (ACTION_STOP.equals(act) || !FloatingCardsConfig.canDrawOverlays(this)) {
            teardownAndStop();
            return START_NOT_STICKY;
        }
        if (ACTION_SHOW_NOW.equals(act)) {
            int sec = intent.getIntExtra("sec", 25);
            String cid = intent.getStringExtra("card_id");
            onDemandCardId = (cid != null && !cid.isEmpty()) ? cid : null;
            onDemandUntilMs = System.currentTimeMillis() + sec * 1000L;
            forceHidden = false;
        } else if (ACTION_HIDE_NOW.equals(act)) {
            forceHidden = true;
            onDemandUntilMs = 0L;
            removeAllWindows();
            if (!cfg.enabled && draft == null) {
                teardownAndStop();
                return START_NOT_STICKY;
            }
            return START_NOT_STICKY;
        } else {
            forceHidden = false;
            if (!cfg.enabled && draft == null) {
                teardownAndStop();
                return START_NOT_STICKY;
            }
        }

        running = true;
        main.removeCallbacks(tickTask);
        tickTask.run();
        return START_NOT_STICKY;
    }

    private void startAsForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CH_ID, "Sidra Floating Cards", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(this, CH_ID)
            : new Notification.Builder(this);
        Notification n = nb.setSmallIcon(R.drawable.ic_h_layout)
            .setContentTitle(L.ar(this) ? "كروت سِدرة العائمة" : "Sidra Floating Cards")
            .setOngoing(true)
            .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    private final Runnable tickTask = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            cfg = FloatingCardsConfig.load(FloatingCardsService.this);
            long now = System.currentTimeMillis();
            if (draft != null && FloatingCardsConfig.canDrawOverlays(FloatingCardsService.this)) {
                renderCardsNow(now);
                return;
            }
            boolean onDemandActive = now < onDemandUntilMs;

            if ((!cfg.enabled && !onDemandActive) || !FloatingCardsConfig.canDrawOverlays(FloatingCardsService.this)) {
                teardownAndStop();
                return;
            }
            if (forceHidden) {
                removeAllWindows();
                return;
            }

            // OLED periodic rest-hide check (25s rest every oledHideEveryMin minutes)
            if (cfg.oledHideEveryMin > 0 && !onDemandActive) {
                long periodMs = cfg.oledHideEveryMin * 60_000L;
                long elapsed = (now - serviceStartMs) % periodMs;
                if (elapsed > periodMs - 25_000L) {
                    removeAllWindows();
                    main.postDelayed(this, 10_000L);
                    return;
                }
            }

            // Optional App Rules check (ONLY when official PACKAGE_USAGE_STATS is granted!)
            if (!FloatingCardsConfig.RULE_ALL.equals(cfg.appRuleMode) && !cfg.appRulePackages.isEmpty()
                && FloatingCardsConfig.hasUsageStatsPermission(FloatingCardsService.this)) {
                String fg = currentForegroundPackage();
                if (fg != null && !fg.isEmpty()) {
                    boolean inList = cfg.appRulePackages.contains(fg);
                    if ((FloatingCardsConfig.RULE_EXCLUDE.equals(cfg.appRuleMode) && inList)
                        || (FloatingCardsConfig.RULE_ONLY.equals(cfg.appRuleMode) && !inList)) {
                        removeAllWindows();
                        main.postDelayed(this, 10_000L);
                        return;
                    }
                }
            }

            // Advance OLED micro-shift every 3 minutes
            if (cfg.oledShift && (now - lastOledStepMs) >= 180_000L) {
                oledPhase = (oledPhase + 1) % OLED_ORBIT_DP.length;
                lastOledStepMs = now;
            }
            contentRotIdx++;

            // Refresh device status off main thread if any active card needs it (at most every 25s)
            boolean needsDevice = false;
            boolean needsContent = false;
            for (FloatingCardsConfig.CardSpec s : cfg.cards) {
                if (cardUsesType(s, FloatingCardsConfig.TYPE_DEVICE_STATUS)) needsDevice = true;
                if (cardUsesType(s, FloatingCardsConfig.TYPE_ADHKAR_VERSE)) needsContent = true;
            }
            if ((needsDevice && (now - lastDeviceReadMs) >= 25_000L) || (needsContent && cachedAdhkar == null)) {
                final boolean doDev = needsDevice;
                final boolean doCnt = needsContent && cachedAdhkar == null;
                bg.execute(() -> {
                    if (doDev) {
                        cachedDeviceSnap = DeviceStatus.read(FloatingCardsService.this);
                        lastDeviceReadMs = System.currentTimeMillis();
                    }
                    if (doCnt) {
                        cachedVerses = Content.verses(FloatingCardsService.this);
                        cachedAdhkar = Content.adhkar(FloatingCardsService.this);
                    }
                    main.post(() -> {
                        if (running) renderCardsNow(System.currentTimeMillis());
                    });
                });
            } else {
                renderCardsNow(now);
            }

            // Smart low-frequency interval (NEVER 60fps!): 10s if periodic/on-demand, else 20-30s
            long nextMs = onDemandActive ? 5_000L : (hasFastSchedule(cfg) ? 10_000L : 30_000L);
            nextMs = Math.min(nextMs, 60_200L - System.currentTimeMillis() % 60_000L);   // a clock on a card turns with the minute
            main.postDelayed(this, nextMs);
        }
    };

    private boolean hasFastSchedule(FloatingCardsConfig c) {
        for (FloatingCardsConfig.CardSpec s : c.cards) {
            if (FloatingCardsConfig.SCHED_PERIODIC.equals(s.scheduleMode)
                || FloatingCardsConfig.SCHED_ON_DEMAND.equals(s.scheduleMode)
                || cardUsesType(s, FloatingCardsConfig.TYPE_DEVICE_STATUS)) return true;
        }
        return false;
    }

    private static boolean cardUsesType(FloatingCardsConfig.CardSpec s, String type) {
        if (type.equals(s.type)) return true;
        return FloatingCardsConfig.TYPE_COMPOSITE.equals(s.type) && s.elements.contains(type);
    }

    private void renderCardsNow(long now) {
        if (wm == null) return;
        Glass.paint(this);
        Context c = L.wrap(this);
        boolean ar = L.ar(c);
        boolean blurOn = GlassCard.blurOn(c);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenW = dm.widthPixels;
        int screenH = dm.heightPixels;
        float dens = dm.density;
        float u = screenW / 1920f;
        float shiftX = cfg.oledShift ? OLED_ORBIT_DP[oledPhase][0] * dens : 0f;
        float shiftY = cfg.oledShift ? OLED_ORBIT_DP[oledPhase][1] * dens : 0f;
        float dimMul = cfg.oledDimPct / 100f;
        MainActivity home = MainActivity.front;
        Backdrop homeBackdrop = (blurOn && home != null && !home.isFinishing() && !home.isDestroyed()) ? home.backdrop : null;


        List<String> keepIds = new ArrayList<>();
        int shown = 0;

        for (FloatingCardsConfig.CardSpec spec : draft == null ? cfg.cards : java.util.Collections.singletonList(draft)) {
            if (shown >= FloatingCardsConfig.MAX_CARDS) break;
            if (draft == null && !shouldShowCardNow(c, spec, now)) continue;

            keepIds.add(spec.id);
            View cardView = buildCardView(c, ar, spec, dens, blurOn, homeBackdrop);
            cardView.setAlpha((spec.opacity / 100f) * dimMul);
            // Anchor the window itself, including OLED motion, so its contents never clip.
            int inset = Math.round(4 * u);
            int roomW = Math.max(1, screenW - 2 * inset);
            int roomH = Math.max(1, screenH - 2 * inset);
            cardView.measure(View.MeasureSpec.makeMeasureSpec(roomW, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(roomH, View.MeasureSpec.AT_MOST));
            if (spec.framePct > 0) fit((LinearLayout) cardView, spec, dens);
            int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE,
                flags,
                PixelFormat.TRANSLUCENT
            );
            lp.width = cardView.getMeasuredWidth();
            lp.height = cardView.getMeasuredHeight();
            position(lp, spec, dm, draft == null ? Math.round(shiftX) : 0, draft == null ? Math.round(shiftY) : 0);
            // Keep the same overlay surface while time/content changes over video.
            android.widget.FrameLayout host = windows.get(spec.id);
            try {
                if (host == null || !host.isAttachedToWindow()) {
                    host = new android.widget.FrameLayout(c);
                    host.addView(cardView, -1, -1);
                    wm.addView(host, lp);
                    windows.put(spec.id, host);
                    windowParams.put(spec.id, lp);
                } else {
                    host.removeAllViews();
                    host.addView(cardView, -1, -1);
                    WindowManager.LayoutParams old = windowParams.get(spec.id);
                    if (old.width != lp.width || old.height != lp.height || old.gravity != lp.gravity
                            || old.x != lp.x || old.y != lp.y) {
                        wm.updateViewLayout(host, lp);
                        windowParams.put(spec.id, lp);
                    }
                }
                shown++;
            } catch (RuntimeException ignored) {}
        }
        // Remove any card windows no longer visible
        List<String> stale = new ArrayList<>();
        for (String id : windows.keySet()) {
            if (!keepIds.contains(id)) stale.add(id);
        }
        for (String id : stale) {
            View v = windows.remove(id);
            windowParams.remove(id);
            if (v != null) {
                try { wm.removeViewImmediate(v); } catch (RuntimeException ignored) {}
            }
        }
        activeWindowCount = windows.size();
    }

    private static void position(WindowManager.LayoutParams lp, FloatingCardsConfig.CardSpec spec,
                                 DisplayMetrics dm, int dx, int dy) {
        int inset = Math.round(dm.widthPixels / 480f);
        int roomW = Math.max(1, dm.widthPixels - 2 * inset);
        int roomH = Math.max(1, dm.heightPixels - 2 * inset);
        int xPx = inset + Math.round((roomW - lp.width) * spec.xPct / 100f) + dx;
        int yPx = inset + Math.round((roomH - lp.height) * spec.yPct / 100f) + dy;
        // Physical screen edges stay the same in RTL and LTR, even as text changes width.
        int horizontal = Gravity.LEFT, vertical = Gravity.TOP;
        if (spec.xPct == 100) { horizontal = Gravity.RIGHT; xPx = inset - dx; }
        else if (spec.xPct == 50) { horizontal = Gravity.CENTER_HORIZONTAL; xPx = dx; }
        if (spec.yPct == 100) { vertical = Gravity.BOTTOM; yPx = inset - dy; }
        lp.gravity = vertical | horizontal;
        lp.x = xPx;
        lp.y = yPx;
    }

    private boolean shouldShowCardNow(Context c, FloatingCardsConfig.CardSpec spec, long now) {
        boolean onDemandMatch = now < onDemandUntilMs && (onDemandCardId == null || onDemandCardId.equals(spec.id));
        if (onDemandMatch) return true;
        if (!spec.enabled) return false;

        switch (spec.scheduleMode) {
            case FloatingCardsConfig.SCHED_ALWAYS:
                return true;
            case FloatingCardsConfig.SCHED_ON_DEMAND:
                return false;
            case FloatingCardsConfig.SCHED_BEFORE_PRAYER: {
                int minsLeft = minutesUntilNextPrayer(c);
                return minsLeft >= 0 && minsLeft <= spec.beforePrayerMin;
            }
            case FloatingCardsConfig.SCHED_PERIODIC: {
                long cycleMs = spec.periodicEveryMin * 60_000L;
                long showMs = spec.periodicShowSec * 1000L;
                long pos = (now - serviceStartMs) % Math.max(cycleMs, showMs + 1000L);
                return pos < showMs;
            }
            case FloatingCardsConfig.SCHED_SCHEDULED: {
                Calendar cal = Place.calendar(c);
                int curMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
                if (spec.schedStartMin <= spec.schedEndMin) {
                    return curMin >= spec.schedStartMin && curMin <= spec.schedEndMin;
                } else {
                    return curMin >= spec.schedStartMin || curMin <= spec.schedEndMin;
                }
            }
            default:
                return true;
        }
    }

    // Never blur the window behind an overlay. External video stays untouched.
    private View buildCardView(Context c, boolean ar, FloatingCardsConfig.CardSpec spec,
                               float dens, boolean blurOn, Backdrop homeBackdrop) {
        float radiusPx = spec.cornerDp * dens * spec.scale;
        LinearLayout box;
        if (spec.backing >= 0) {
            box = new LinearLayout(c);
            if (spec.backing > 0) {
                int alpha = Math.round(255f * spec.backing / 100f);
                box.setBackground(Glass.fill((alpha << 24) | 0x001A1C24, radiusPx));
            }
        } else {
            GlassCard glass = new GlassCard(c, radiusPx);
            glass.photo = false;
            if ("minimal".equals(spec.bgStyle)) glass.tintColor = 0x261A1C24;
            else if ("solid".equals(spec.bgStyle)) glass.tintColor = 0xCC1A1C24;
            else if (blurOn && homeBackdrop != null) {
                glass.source = homeBackdrop;
                glass.photo = true;
                glass.even = true;
            } else glass.tintColor = 0xE61A1C24;   // over another app there is no photo to blur, and it may be white: dark enough to read on
            box = glass;
        }
        final LinearLayout card = box;
        if (spec.framePct > 0) {   // a fixed card: what is in it is one piece, sized apart from the card
            box = new LinearLayout(c);
            card.setClipToPadding(false);
            card.setClipChildren(false);
            card.addView(box);
        }
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int pad = Math.round(spec.paddingDp * dens * spec.scale);
        card.setPadding(pad, Math.round(pad * 0.78f), pad, Math.round(pad * 0.78f));
        int accentColor = resolveAccent(spec);
        int textColor = resolveText(spec);

        if (FloatingCardsConfig.TYPE_COMPOSITE.equals(spec.type)) {
            for (int i = 0; i < spec.elements.size(); i++) {
                if (i > 0) {
                    View div = new android.widget.FrameLayout(c);   // a bare View asks for all the room there is, and the card grew as wide as the screen
                    div.setBackgroundColor(0x26FFFFFF);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(dens)));
                    dlp.topMargin = Math.round(6 * dens * spec.scale);
                    dlp.bottomMargin = Math.round(6 * dens * spec.scale);
                    if (spec.backing != 0) box.addView(div, dlp);
                }
                appendElementContent(c, ar, box, spec.elements.get(i), spec, dens, accentColor, textColor);
            }
        } else {
            appendElementContent(c, ar, box, spec.type, spec, dens, accentColor, textColor);
        }
        if (spec.gapPct != 0) space(box, spec.gapPct / 100f);
        return card;
    }

    /** the text of a fixed card at the size asked for, or the largest that stays inside the card */
    private static void fit(LinearLayout card, FloatingCardsConfig.CardSpec spec, float dens) {
        View in = card.getChildAt(0);
        float edge = 2 * 5 * dens * spec.scale;
        float k = Math.min(spec.textBase * spec.textPct / (spec.scale * spec.framePct),
                Math.min((card.getMeasuredWidth() - edge) / Math.max(1, in.getMeasuredWidth()), (card.getMeasuredHeight() - edge) / Math.max(1, in.getMeasuredHeight())));
        in.setPivotX(in.getMeasuredWidth() / 2f);
        in.setPivotY(in.getMeasuredHeight() / 2f);
        in.setScaleX(k);
        in.setScaleY(k);
    }

    /** Draws the lines of a card closer together or farther apart. */
    private static void space(LinearLayout box, float gap) {
        for (int i = 0; i < box.getChildCount(); i++) {
            View v = box.getChildAt(i);
            if (v instanceof TextView) ((TextView) v).setLineSpacing(0f, 1f + gap);
            else if (v instanceof LinearLayout) space((LinearLayout) v, gap);
            float size = textSizeIn(v);
            if (box.getOrientation() == LinearLayout.VERTICAL && i > 0 && size > 0)
                ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin = Math.round(gap * size);
        }
    }

    private static float textSizeIn(View v) {
        if (v instanceof TextView) return ((TextView) v).getTextSize();
        if (v instanceof LinearLayout)
            for (int i = 0; i < ((LinearLayout) v).getChildCount(); i++) {
                float size = textSizeIn(((LinearLayout) v).getChildAt(i));
                if (size > 0) return size;
            }
        return 0;
    }

    private static int resolveAccent(FloatingCardsConfig.CardSpec spec) {
        // Default accent follows global SIDRA TV theme (Glass.GOLD: gold / silver / emerald / rose)
        return (spec.accentColor == 0xFFD9B25F) ? Glass.GOLD : spec.accentColor;
    }

    private static int resolveText(FloatingCardsConfig.CardSpec spec) {
        return (spec.textColor == 0xFFF5F1E8) ? Glass.TEXT : spec.textColor;
    }

    private void appendElementContent(Context c, boolean ar, LinearLayout box, String type,
                                      FloatingCardsConfig.CardSpec spec, float dens,
                                      int accentColor, int textColor) {
        float text = (spec.framePct > 0 ? spec.framePct : spec.textPct) / 100f;
        float fs = spec.scale * spec.fontScale * Fonts.k * text;
        int subColor = (textColor == Glass.TEXT) ? Glass.SUB : ((0xB3 << 24) | (textColor & 0xFFFFFF));
        int maxW = Math.round(360 * dens * spec.scale * Math.max(1f, text));
        switch (type) {
            case FloatingCardsConfig.TYPE_NEXT_PRAYER: {
                addNextPrayer(c, ar, box, fs, accentColor, textColor, subColor, maxW);
                break;
            }
            case FloatingCardsConfig.TYPE_PRAYER_TIMES: {
                String[][] five = computeFivePrayers(c);
                addLine(c, box, (ar ? "مواقيت الصلاة · " : "Prayer Times · ") + Place.name(c), 10.5f * fs, accentColor, Fonts.medium(c), maxW);
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                for (int i = 0; i < 5; i++) {
                    LinearLayout col = new LinearLayout(c);
                    col.setOrientation(LinearLayout.VERTICAL);
                    col.setGravity(Gravity.CENTER_HORIZONTAL);
                    int hp = Math.round(6 * dens * spec.scale);
                    col.setPadding(hp, Math.round(3 * dens), hp, 0);
                    TextView n = mkTv(c, five[i][0], 10f * fs, subColor, Fonts.regular(c));
                    TextView t = mkTv(c, five[i][1], 11f * fs, textColor, Fonts.bold(c));
                    col.addView(n);
                    col.addView(t);
                    row.addView(col);
                }
                box.addView(row);
                break;
            }
            case FloatingCardsConfig.TYPE_CLOCK_DATE: {
                Calendar now = Place.calendar(c);
                String[] clk = Dates.clock(c, now);
                String clockLine = clk[0] + (clk[1].isEmpty() ? "" : (" " + clk[1]));
                addLine(c, box, clockLine, 21f * fs, textColor, Fonts.bold(c), maxW);
                boolean g = Dates.gregFirst(c);
                boolean same = Dates.alike(c);
                addLine(c, box, g ? Dates.gregorian(c, now) : Dates.hijri(c, now), 11f * fs, accentColor, Fonts.bold(c), maxW);
                addLine(c, box, g ? Dates.hijri(c, now) : Dates.gregorian(c, now), (same ? 11f : 10f) * fs, same ? accentColor : subColor, same ? Fonts.bold(c) : Fonts.regular(c), maxW);
                break;
            }
            case FloatingCardsConfig.TYPE_ADHKAR_VERSE: {
                String head, body, ref;
                boolean isQuranVerse = false, numbers = false;
                boolean showVerse = (contentRotIdx % 2 == 0) && cachedVerses != null && cachedVerses.length > 0;
                if (showVerse) {
                    Content.Verse v = cachedVerses[Math.abs(contentRotIdx) % cachedVerses.length];
                    head = ar ? "آية" : "Verse";
                    body = v.text;
                    ref = v.surah;
                    isQuranVerse = true;
                } else if (cachedAdhkar != null && cachedAdhkar.length > 0) {
                    Content.Dhikr d = cachedAdhkar[Math.abs(contentRotIdx) % cachedAdhkar.length];
                    head = ar ? "ذكر" : "Dhikr";
                    body = d.text;
                    ref = d.source;
                    isQuranVerse = numbers = d.quran;
                } else {
                    head = ar ? "ذكر" : "Dhikr";
                    body = ar ? "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ" : "SubhanAllah wa bihamdihi, SubhanAllahil Adheem";
                    ref = "";
                }
                addLine(c, box, head, 10.5f * fs, accentColor, Fonts.medium(c), maxW);
                addLine(c, box, Content.numbered(c, body, numbers), 12.5f * fs, textColor, isQuranVerse ? Fonts.quran(c) : Fonts.regular(c), maxW);
                if (ref != null && !ref.isEmpty()) {
                    addLine(c, box, ref, 10f * fs, subColor, Fonts.regular(c), maxW);
                }
                break;
            }
            case FloatingCardsConfig.TYPE_WEATHER: {
                Weather.Now wx = Weather.cached(c);
                String temp = wx != null ? L.digits(c, wx.temp + "°") : L.digits(c, "28°");
                String desc = wx != null ? Weather.describe(c, wx.code) : (ar ? "صافي" : "Clear");
                addLine(c, box, Place.name(c), 10.5f * fs, accentColor, Fonts.medium(c), maxW);
                addLine(c, box, temp + " · " + desc, 14.5f * fs, textColor, Fonts.bold(c), maxW);
                break;
            }
            case FloatingCardsConfig.TYPE_DEVICE_STATUS: {
                DeviceStatus.Snap s = cachedDeviceSnap;
                String ram = s != null
                    ? L.digits(c, String.format("%.1f / %.1f GB", s.ramUsed, s.ramTotal))
                    : "—";
                String disk = s != null
                    ? L.digits(c, String.format("%.1f / %.1f GB", s.diskUsed, s.diskTotal))
                    : "—";
                String cpu = (s != null && s.cpu >= 0) ? L.digits(c, s.cpu + "%") : "—";
                addLine(c, box, ar ? "حالة الجهاز" : "Device Status", 10.5f * fs, accentColor, Fonts.medium(c), maxW);
                addLine(c, box, (ar ? "الذاكرة: " : "RAM: ") + ram + " · " + (ar ? "المعالج: " : "CPU: ") + cpu, 11.5f * fs, textColor, Fonts.regular(c), maxW);
                addLine(c, box, (ar ? "المساحة: " : "Storage: ") + disk, 10.5f * fs, subColor, Fonts.regular(c), maxW);
                break;
            }
            case FloatingCardsConfig.TYPE_CUSTOM_TEXT: {
                String title = spec.customTitle.isEmpty() ? (ar ? "تذكير سِدرة" : "Sidra Note") : spec.customTitle;
                String body = spec.customBody.isEmpty() ? (ar ? "أهلاً بكم في البيت" : "Welcome home") : spec.customBody;
                addLine(c, box, title, 11.5f * fs, accentColor, Fonts.bold(c), maxW);
                addLine(c, box, body, 13f * fs, textColor, Fonts.regular(c), maxW);
                break;
            }
        }
    }

    private static TextView mkTv(Context c, CharSequence txt, float sp, int color, Typeface face) {
        TextView tv = new TextView(c);
        tv.setText(txt);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(face);
        tv.setIncludeFontPadding(false);
        Glass.readable(tv);
        return tv;
    }

    private static void addLine(Context c, LinearLayout box, CharSequence txt, float sp, int color, Typeface face, int maxW) {
        TextView tv = mkTv(c, txt, sp, color, face);
        tv.setMaxWidth(maxW);
        tv.setMaxLines(3);
        box.addView(tv);
    }

    private String currentForegroundPackage() {
        try {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return null;
            long end = System.currentTimeMillis();
            UsageEvents ev = usm.queryEvents(end - 15_000L, end);
            if (ev == null) return null;
            UsageEvents.Event e = new UsageEvents.Event();
            String last = null;
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND
                    || (Build.VERSION.SDK_INT >= 29 && e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED)) {
                    last = e.getPackageName();
                }
            }
            return last;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void removeAllWindows() {
        if (wm != null) {
            for (View v : windows.values()) {
                try { wm.removeViewImmediate(v); } catch (RuntimeException ignored) {}
            }
        }
        windows.clear();
        windowParams.clear();
        activeWindowCount = 0;
    }

    private void teardownAndStop() {
        getSharedPreferences("sidra_floating", MODE_PRIVATE).edit().remove("since").apply();   // turned off: next time counts from then
        running = false;
        main.removeCallbacksAndMessages(null);
        removeAllWindows();
        try { stopForeground(true); } catch (RuntimeException ignored) {}
        stopSelf();
    }

    @Override
    public void onDestroy() {
        running = false;
        main.removeCallbacksAndMessages(null);
        removeAllWindows();
        if (bg != null) {
            bg.shutdownNow();
            bg = null;
        }
        if (instance == this) instance = null;
        super.onDestroy();
    }

    // ---- Shared live data computation helpers (also used by PhoneControl domain=floating preview!) ----

    static final class NextPrayerInfo {
        String name, timeStr, remainingStr;
        int minutesLeft;
    }

    static double[] todayFiveHours(Context c) {
        Calendar cal = Place.calendar(c);
        LocalDate d = LocalDate.of(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        double[] six = Place.times(c, d);   // the same times as the home and the adhan, adjustments included
        int[] idx = {0, 2, 3, 4, 5}; // Fajr, Dhuhr, Asr, Maghrib, Isha
        double[] five = new double[5];
        for (int i = 0; i < 5; i++) {
            five[i] = six[idx[i]];
        }
        return five;
    }

    static String[][] computeFivePrayers(Context c) {
        boolean ar = L.ar(c);
        String[] names = ar ? PrayerAlarm.AR : PrayerAlarm.EN;
        double[] hrs = todayFiveHours(c);
        String[][] out = new String[5][2];
        for (int i = 0; i < 5; i++) {
            out[i][0] = names[i];
            out[i][1] = Dates.hm(c, hrs[i]);
        }
        return out;
    }

    /**
     * The next prayer in three short lines: its name with the time now opposite, what is left in large figures, and when the
     * adhan and the iqama are. Between an adhan and its iqama it stays on that prayer and counts down to the iqama.
     */
    private static void addNextPrayer(Context c, boolean ar, LinearLayout box, float fs, int accent, int text, int sub, int maxW) {
        double[] hrs = todayFiveHours(c);
        Calendar cal = Place.calendar(c);
        double now = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0;
        int[] six = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        NextPrayerInfo np = computeNextPrayer(c);
        String name = np.name, left = np.remainingStr;
        double adhan = -1;
        for (int i = 0; i < 5; i++) {
            double iqama = hrs[i] + PrayerAlarm.iqamaAfter(c, six[i]) / 60.0;
            if (now >= hrs[i] && now < iqama) {
                int m = Math.max(1, (int) Math.round((iqama - now) * 60));
                name = (ar ? PrayerAlarm.AR : PrayerAlarm.EN)[i];
                left = L.digits(c, ar ? "الإقامة بعد " + m + " د" : "Iqama in " + m + "m");
                adhan = hrs[i];
            }
        }
        if (adhan < 0) for (int i = 0; i < 5; i++) if ((ar ? PrayerAlarm.AR : PrayerAlarm.EN)[i].equals(name)) adhan = hrs[i];
        int which = java.util.Arrays.asList(ar ? PrayerAlarm.AR : PrayerAlarm.EN).indexOf(name);

        String[] clock = Dates.clock(c, cal);
        TextView title = mkTv(c, name, 15f * fs, text, Fonts.bold(c));
        TextView time = mkTv(c, clock[0] + (clock[1].isEmpty() ? "" : " " + clock[1]), 17f * fs, accent, Fonts.bold(c));
        TextView big = mkTv(c, left, 19f * fs, text, Fonts.bold(c));
        String when = (ar ? "الأذان " : "Adhan ") + Dates.hm(c, adhan)
                + (which < 0 ? "" : (ar ? "  ·  الإقامة " : "  ·  Iqama ") + Dates.hm(c, adhan + PrayerAlarm.iqamaAfter(c, six[which]) / 60.0));
        TextView times = mkTv(c, when, 11.5f * fs, text, Fonts.medium(c));

        // the card is as wide as its longest line; the time now is pushed to the far end of the first one
        for (TextView v : new TextView[]{title, time, big, times}) v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int room = Math.max(big.getMeasuredWidth(), times.getMeasuredWidth()) - title.getMeasuredWidth() - time.getMeasuredWidth();
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(title);
        top.addView(new View(c), new LinearLayout.LayoutParams(Math.max(room, Math.round(22 * c.getResources().getDisplayMetrics().density * fs)), 1));
        top.addView(time);
        box.addView(top);
        box.addView(big);
        box.addView(times);
    }

    static NextPrayerInfo computeNextPrayer(Context c) {
        boolean ar = L.ar(c);
        String[] names = ar ? PrayerAlarm.AR : PrayerAlarm.EN;
        double[] hrs = todayFiveHours(c);
        Calendar cal = Place.calendar(c);
        double nowH = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0;
        int next = 0;
        double diffH = -1;
        for (int i = 0; i < 5; i++) {
            if (hrs[i] > nowH) {
                next = i;
                diffH = hrs[i] - nowH;
                break;
            }
        }
        if (diffH < 0) {
            next = 0;
            diffH = (24.0 - nowH) + hrs[0];
        }
        int mins = Math.max(1, (int) Math.round(diffH * 60.0));
        NextPrayerInfo info = new NextPrayerInfo();
        info.name = names[next];
        info.timeStr = Dates.hm(c, hrs[next]);
        info.minutesLeft = mins;
        int h = mins / 60, m = mins % 60;
        if (ar) {
            info.remainingStr = L.digits(c, h > 0 ? ("بعد " + h + " س و " + m + " د") : ("بعد " + m + " د"));
        } else {
            info.remainingStr = h > 0 ? ("in " + h + "h " + m + "m") : ("in " + m + "m");
        }
        return info;
    }

    static int minutesUntilNextPrayer(Context c) {
        return computeNextPrayer(c).minutesLeft;
    }

    static JSONObject buildLivePreviewData(Context c) {
        JSONObject out = new JSONObject();
        try {
            Context w = L.wrap(c);
            NextPrayerInfo np = computeNextPrayer(w);
            out.put("next_prayer_name", np.name)
               .put("next_prayer_time", np.timeStr)
               .put("next_prayer_rem", np.remainingStr);
            String[][] five = computeFivePrayers(w);
            JSONArray pArr = new JSONArray();
            for (int i = 0; i < 5; i++) {
                pArr.put(new JSONObject().put("n", five[i][0]).put("t", five[i][1]));
            }
            out.put("prayers", pArr);
            Calendar cal = Place.calendar(w);
            String[] clk = Dates.clock(w, cal);
            out.put("clock", clk[0] + (clk[1].isEmpty() ? "" : (" " + clk[1])))
               .put("hijri", Dates.hijri(w, cal))
               .put("gregorian", Dates.gregorian(w, cal))
               .put("place", Place.name(w));
            Weather.Now wx = Weather.cached(w);
            if (wx != null) {
                out.put("temp", L.digits(w, wx.temp + "°")).put("weather_desc", Weather.describe(w, wx.code));
            }
            DeviceStatus.Snap ds = DeviceStatus.read(w);
            out.put("ram", L.digits(w, String.format("%.1f/%.1f GB", ds.ramUsed, ds.ramTotal)))
               .put("disk", L.digits(w, String.format("%.1f/%.1f GB", ds.diskUsed, ds.diskTotal)))
               .put("cpu", ds.cpu >= 0 ? L.digits(w, ds.cpu + "%") : "—");
        } catch (Exception ignored) {}
        return out;
    }
}
