package com.afifi.fifataiwan;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ProgressBar;

/** Original native football-game UI. No WebView and no copied EA artwork/code. */
public class MainActivity extends Activity {
    private final int bg = Color.rgb(7, 13, 24);
    private final int panel = Color.rgb(17, 29, 46);
    private final int panel2 = Color.rgb(25, 42, 63);
    private final int gold = Color.rgb(241, 190, 75);
    private final int teal = Color.rgb(65, 211, 194);
    private LinearLayout root;
    private LinearLayout content;
    private String active = "HOME";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(0);
        showLoading();
    }

    private void showLoading() {
        root = column();
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(bg);
        TextView logo = text("FIFA MOBILE", 30, gold, true);
        logo.setGravity(Gravity.CENTER);
        root.addView(logo, new LinearLayout.LayoutParams(-1, -2));
        TextView edition = text("REBORN PROJECT  •  FAN-MADE", 10, teal, true);
        edition.setGravity(Gravity.CENTER);
        root.addView(edition);
        gap(root, 28);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(190), dp(4));
        root.addView(progress, pp);
        gap(root, 12);
        TextView loading = text("LOADING CLUB DATA...", 10, Color.rgb(164,181,201), true);
        loading.setGravity(Gravity.CENTER);
        root.addView(loading);
        setContentView(root);
        root.postDelayed(() -> show("HOME"), 1400);
    }

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + .5f);
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif" : "sans-serif-light",
                bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void gap(LinearLayout parent, int height) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private void show(String page) {
        active = page;
        root = column();
        root.setBackgroundColor(bg);
        root.setPadding(dp(16), dp(14), dp(16), dp(10));

        LinearLayout header = row();
        TextView brand = text("FIFA MOBILE  /  REBORN", 13, gold, true);
        brand.setLetterSpacing(.08f);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView wallet = text("◈  100,000", 13, teal, true);
        header.addView(wallet);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        content = column();
        content.setPadding(0, dp(18), 0, dp(18));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        if ("HOME".equals(page)) home();
        else if ("SQUAD".equals(page)) squad();
        else if ("STORE".equals(page)) store();
        else if ("PLAY".equals(page)) play();
        else settings();

        root.addView(bottomNav());
        setContentView(root);
    }

    private void title(String eyebrow, String heading, String detail) {
        content.addView(text(eyebrow, 11, teal, true));
        gap(content, 5);
        content.addView(text(heading, 30, Color.WHITE, true));
        if (detail != null) {
            gap(content, 5);
            content.addView(text(detail, 13, Color.rgb(164, 181, 201), false));
        }
        gap(content, 18);
    }

    private void home() {
        title("SEASON 01  •  WORLD LEAGUE", "MY CLUB", "Your club. Your decisions. Your season.");
        LinearLayout hero = column();
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable heroBackground = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(32, 76, 91), Color.rgb(16, 34, 55), Color.rgb(20, 27, 45)});
        heroBackground.setCornerRadius(dp(18));
        hero.setBackground(heroBackground);
        hero.addView(new GameArtView(this, GameArtView.STADIUM), new LinearLayout.LayoutParams(-1, dp(112)));
        gap(hero, 12);
        hero.addView(text("THE ROAD TO GLORY", 11, gold, true));
        gap(hero, 8);
        hero.addView(text("AFIFI UNITED", 27, Color.WHITE, true));
        gap(hero, 8);
        hero.addView(text("Manage your squad and take on the next challenge.", 13,
                Color.rgb(208, 221, 232), false));
        gap(hero, 14);
        Button start = actionButton("ENTER MATCH CENTER", gold);
        hero.addView(start, new LinearLayout.LayoutParams(-1, dp(48)));
        start.setOnClickListener(v -> show("PLAY"));
        content.addView(hero);
        gap(content, 20);
        sectionHeading("YOUR CLUB", "PROFILE");
        LinearLayout stats = row();
        stats.addView(stat("OVR", "72"), new LinearLayout.LayoutParams(0, dp(82), 1));
        stats.addView(stat("CHEMISTRY", "85"), new LinearLayout.LayoutParams(0, dp(82), 1));
        stats.addView(stat("DIVISION", "III"), new LinearLayout.LayoutParams(0, dp(82), 1));
        content.addView(stats);
        gap(content, 20);
        sectionHeading("FEATURED", "CLUB ACTIVITIES");
        horizontalCards(new String[]{"DAILY TRAINING", "SQUAD BUILDING", "PLAYER STORE"},
                new String[]{"Improve your team", "Set your starting XI", "Find new talent"});
        gap(content, 20);
        sectionHeading("NEXT FIXTURE", "MATCH DAY");
        infoCard("WORLD LEAGUE", "AFIFI UNITED     VS     HARBOR CITY", "Friendly  •  Ready to play");
    }

    private void squad() {
        title("TEAM MANAGEMENT", "MY SQUAD", "Formation 4-3-3  •  Squad rating 72");
        content.addView(new GameArtView(this, GameArtView.PITCH),
                new LinearLayout.LayoutParams(-1, dp(300)));
        gap(content, 16);
        sectionHeading("STARTING XI", "PLAYER SLOTS");
        String[] positions = {"GK  •  Lin Wei", "RB  •  Chen Bo", "CB  •  Huang Jun",
                "CB  •  Wu Kai", "LB  •  Liu An", "CM  •  Zhang Yu",
                "CM  •  Wang Lei", "CM  •  Xu Ming", "RW  •  Li Hao",
                "ST  •  Chen Rui", "LW  •  Yang Fan"};
        for (String p : positions) infoCard(p, "Fictional player  •  Rating 70–74", "Tap a slot in a future squad editor");
    }

    private void market() {
        title("PLAYER COLLECTION", "STORE", "Discover players and build your ultimate squad.");
        LinearLayout search = row();
        search.setPadding(dp(12), dp(12), dp(12), dp(12));
        search.setBackground(shape(panel2, 12, 0));
        search.addView(text("⌕   Search players, positions or clubs", 13,
                Color.rgb(185, 199, 215), false));
        content.addView(search);
        gap(content, 14);
        sectionHeading("AVAILABLE", "FEATURED PLAYERS");
        String[] players = {"A. Nakamura  •  ST  •  84", "M. Chen  •  CAM  •  82",
                "J. Lin  •  CB  •  80", "K. Huang  •  RW  •  79",
                "D. Wu  •  GK  •  78", "R. Wang  •  CM  •  77"};
        for (String p : players) playerCard(p);
    }

    private void store() { market(); }

    private void play() {
        title("MATCH CENTER", "CHOOSE A MODE", "Select a mode to continue.");
        modeCard("QUICK MATCH", "Play a friendly match against a local opponent.");
        modeCard("SEASON", "Progress through a fictional league campaign.");
        modeCard("TRAINING", "Practice passing, shooting and team movement.");
        modeCard("SKILL CHALLENGE", "Complete short football objectives.");
    }

    private void settings() {
        title("PREFERENCES", "SETTINGS", "Configure this independent prototype.");
        infoCard("LANGUAGE", "Traditional Chinese / English / Indonesian", "Language selection placeholder");
        infoCard("AUDIO", "Music and sound effects", "Audio controls placeholder");
        infoCard("GRAPHICS", "Performance / Balanced / Quality", "Graphics controls placeholder");
        infoCard("ABOUT", "FIFA Mobile Reborn  •  v0.3 Beta", "Independent fan-made prototype. Not affiliated with EA.");
    }

    private View stat(String label, String value) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(5), dp(10), dp(5), dp(10));
        box.setBackground(shape(panel, 12, 0));
        box.addView(text(value, 21, Color.WHITE, true));
        box.addView(text(label, 9, teal, true));
        return box;
    }

    private void sectionHeading(String small, String heading) {
        content.addView(text(small, 10, teal, true));
        gap(content, 3);
        content.addView(text(heading, 18, Color.WHITE, true));
        gap(content, 10);
    }

    private void horizontalCards(String[] names, String[] desc) {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout items = row();
        for (int i = 0; i < names.length; i++) {
            LinearLayout card = column();
            card.setPadding(dp(14), dp(14), dp(14), dp(14));
            card.setBackground(shape(panel2, 14, 0));
            card.addView(text(names[i], 12, gold, true));
            gap(card, 8);
            card.addView(text(desc[i], 12, Color.WHITE, false));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(210), dp(100));
            cp.rightMargin = dp(10);
            items.addView(card, cp);
        }
        hsv.addView(items);
        content.addView(hsv);
    }

    private void infoCard(String heading, String detail, String footer) {
        LinearLayout card = column();
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(shape(panel, 13, Color.rgb(35, 53, 74)));
        card.addView(text(heading, 14, Color.WHITE, true));
        gap(card, 5);
        card.addView(text(detail, 12, Color.rgb(174, 192, 211), false));
        gap(card, 5);
        card.addView(text(footer, 10, teal, false));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(9);
        content.addView(card, p);
    }

    private void playerCard(String heading) {
        LinearLayout card = row();
        card.setPadding(dp(10), dp(10), dp(12), dp(10));
        card.setBackground(shape(panel, 13, Color.rgb(35, 53, 74)));
        GameArtView art = new GameArtView(this, GameArtView.PLAYER);
        card.addView(art, new LinearLayout.LayoutParams(dp(76), dp(92)));
        LinearLayout details = column();
        details.setPadding(dp(12), 0, 0, 0);
        details.addView(text(heading, 14, Color.WHITE, true));
        gap(details, 6);
        details.addView(text("World League  •  Fictional player", 11, Color.rgb(174,192,211), false));
        gap(details, 5);
        details.addView(text("OVR 84   •   SKILL MOVES 4★", 10, gold, true));
        gap(details, 5);\n        details.addView(text("FICTIONAL PLAYER CARD", 9, teal, true));
        card.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        content.addView(card, lp);
    }

    private void modeCard(String heading, String detail) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(15), dp(16), dp(15));
        card.setBackground(shape(panel2, 15, 0));
        card.addView(text(heading, 16, gold, true));
        gap(card, 6);
        card.addView(text(detail, 12, Color.rgb(198, 211, 225), false));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        content.addView(card, p);
    }

    private Button actionButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setTextColor(Color.rgb(16, 24, 34));
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }

    private LinearLayout bottomNav() {
        LinearLayout nav = row();
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(0, dp(7), 0, dp(4));
        nav.setBackground(shape(panel, 16, 0));
        String[] labels = {"HOME", "SQUAD", "STORE", "PLAY", "SETTINGS"};
        for (String item : labels) {
            TextView tab = text(item, 9, active.equals(item) ? gold :
                    Color.rgb(151, 168, 188), true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(4), dp(12), dp(4), dp(12));
            tab.setOnClickListener(v -> show(item));
            nav.addView(tab, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return nav;
    }

    @Override public void onBackPressed() {
        if (!"HOME".equals(active)) show("HOME");
        else super.onBackPressed();
    }
}
