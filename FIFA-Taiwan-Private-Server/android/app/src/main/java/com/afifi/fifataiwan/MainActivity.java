package com.afifi.fifataiwan;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Native Android opening cinematic and menu. No WebView or HTML is used. */
public class MainActivity extends Activity {
    private final Handler handler = new Handler();
    private Runnable showMenu;
    private int gold = Color.rgb(238, 190, 78);
    private int cyan = Color.rgb(75, 216, 204);
    private int bg = Color.rgb(5, 13, 24);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        showIntro();
    }

    private void showIntro() {
        setContentView(new IntroView());
        showMenu = this::showHome;
        handler.postDelayed(showMenu, 4200L);
    }

    private void showHome() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(26), dp(22), dp(24));
        root.setBackgroundColor(bg);

        TextView brand = label("FIFA  TAIWAN", 17, gold);
        brand.setLetterSpacing(0.12f);
        root.addView(brand);

        TextView hero = label("BUILD YOUR\nLEGACY.", 38, Color.WHITE);
        hero.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(54);
        root.addView(hero, hp);

        TextView sub = label("BANGUN KLUB. KUMPULKAN PEMAIN. MENANGKAN MUSIM.", 13,
                Color.rgb(164, 184, 202));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(14);
        root.addView(sub, sp);

        TextView version = label("V2 BETA  •  0.2.0", 12, cyan);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(36);
        root.addView(version, vp);

        addMenuButton(root, "TRANSFER MARKET", () -> showSection("TRANSFER MARKET",
                "Katalog pemain fiksi akan dihubungkan pada pembaruan berikutnya."));
        addMenuButton(root, "MY SQUAD  •  4-3-3", () -> showSection("MY SQUAD",
                "Susunan tim 4-3-3\n\nLW             ST             RW\n\n\nCM           CM           CDM\n\n\nLB       CB       CB       RB\n\n\n                 GK"));
        addMenuButton(root, "GAME MODES", () -> showSection("GAME MODES",
                "QUICK MATCH\n\nTRAINING\n\nCAREER"));
        TextView foot = label("INDEPENDENT FAN PROJECT  •  NOT AFFILIATED WITH EA", 10,
                Color.rgb(112, 132, 151));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = dp(28);
        root.addView(foot, fp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void showSection(String title, String body) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(22));
        root.setBackgroundColor(bg);
        root.addView(label("FIFA  TAIWAN", 16, gold));
        TextView heading = label(title, 29, Color.WHITE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(45);
        root.addView(heading, p);
        TextView content = label(body, 16, Color.rgb(204, 216, 228));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(25);
        root.addView(content, cp);
        Button back = makeButton("BACK TO HOME");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(54));
        bp.topMargin = dp(35);
        root.addView(back, bp);
        back.setOnClickListener(v -> showHome());
        setContentView(root);
    }

    private void addMenuButton(LinearLayout root, String text, Runnable action) {
        Button b = makeButton(text);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(58));
        p.topMargin = dp(13);
        root.addView(b, p);
        b.setOnClickListener(v -> action.run());
    }

    private Button makeButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(14);
        b.setTextColor(Color.rgb(23, 21, 15));
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(gold));
        return b;
    }

    private TextView label(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.START);
        return t;
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Original 4.2-second football-inspired geometric intro animation. */
    private final class IntroView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long started = System.currentTimeMillis();
        private final Handler frameHandler = new Handler();
        private final Runnable frame = new Runnable() {
            @Override public void run() {
                invalidate();
                if (System.currentTimeMillis() - started < 4300L) {
                    frameHandler.postDelayed(this, 16L);
                }
            }
        };

        IntroView() {
            super(MainActivity.this);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            frameHandler.post(frame);
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            float t = Math.min(1f, (System.currentTimeMillis() - started) / 4200f);
            c.drawColor(Color.rgb(3, 8, 16));

            paint.setShader(new android.graphics.RadialGradient(w*.5f, h*.44f,
                    Math.max(w,h)*.65f, new int[]{Color.rgb(28,57,76),
                    Color.rgb(7,17,29), Color.BLACK}, null,
                    android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,h,paint);
            paint.setShader(null);

            float cx=w*.5f, cy=h*.43f;
            c.save();
            c.rotate(t*260f, cx, cy);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(cyan);
            c.drawCircle(cx,cy,dp(105),paint);
            paint.setColor(gold);
            c.drawCircle(cx,cy,dp(132),paint);
            Path polygon=new Path();
            for(int i=0;i<6;i++){
                double a=Math.PI*2*i/6;
                float x=cx+(float)Math.cos(a)*dp(150);
                float y=cy+(float)Math.sin(a)*dp(150);
                if(i==0)polygon.moveTo(x,y);else polygon.lineTo(x,y);
            }
            polygon.close();
            paint.setColor(Color.argb(100,75,216,204));
            paint.setStrokeWidth(dp(1));
            c.drawPath(polygon,paint);
            c.restore();

            float ballR=dp(48);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(236,241,242));
            c.drawCircle(cx,cy,ballR,paint);
            c.save();
            c.rotate(t*540f,cx,cy);
            paint.setColor(Color.rgb(15,25,36));
            Path pent=new Path();
            for(int i=0;i<5;i++){
                double a=-Math.PI/2+i*Math.PI*2/5;
                float x=cx+(float)Math.cos(a)*ballR*.38f;
                float y=cy+(float)Math.sin(a)*ballR*.38f;
                if(i==0)pent.moveTo(x,y);else pent.lineTo(x,y);
            }
            pent.close(); c.drawPath(pent,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(Color.rgb(15,25,36));
            c.drawCircle(cx,cy,ballR*.78f,paint);
            c.restore();
            paint.setStyle(Paint.Style.FILL);

            float alpha=Math.max(0f,Math.min(1f,(t-.38f)*3.2f));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));
            paint.setTextSize(dp(28));
            paint.setColor(Color.argb((int)(255*alpha),255,255,255));
            c.drawText("FIFA",cx,h*.73f,paint);
            paint.setTextSize(dp(15));
            paint.setColor(Color.argb((int)(255*alpha),238,190,78));
            c.drawText("TAIWAN EDITION",cx,h*.73f+dp(28),paint);

            paint.setTextSize(dp(10));
            paint.setColor(Color.argb((int)(190*alpha),170,190,205));
            c.drawText("V2 BETA",cx,h*.73f+dp(55),paint);
        }
    }
}
