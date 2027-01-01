package com.afifi.fifataiwan;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Original procedural football artwork for FIFA Taiwan Edition. */
public final class GameArtView extends View {
    public static final int STADIUM = 0, PITCH = 1, PLAYER = 2;
    private final int mode;
    private final Paint p = new Paint(3);

    public GameArtView(Context c, int mode) {
        super(c);
        this.mode = mode;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private void fill(Canvas c, int color) { p.setColor(color); p.setStyle(Paint.Style.FILL); }
    private void line(Canvas c, int color, float width) { p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        if (mode == STADIUM) stadium(c, w, h);
        else if (mode == PITCH) pitch(c, w, h);
        else player(c, w, h);
    }

    private void stadium(Canvas c, float w, float h) {
        fill(c, Color.rgb(7, 15, 29)); c.drawRect(0,0,w,h,p);
        p.setShader(new android.graphics.LinearGradient(0,0,0,h,Color.rgb(34,68,93),Color.rgb(9,20,34),android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p); p.setShader(null);
        fill(c, Color.rgb(20,35,53));
        Path stand = new Path(); stand.moveTo(0,h*.18f); stand.lineTo(w,h*.18f); stand.lineTo(w,h*.65f); stand.lineTo(0,h*.65f); stand.close(); c.drawPath(stand,p);
        for(int i=0;i<14;i++){ float x=w*i/13f; line(c, i%2==0?Color.rgb(76,108,132):Color.rgb(46,75,99),1); c.drawLine(x,h*.22f,x,h*.58f,p); }
        fill(c,Color.rgb(42,118,82)); Path grass=new Path(); grass.moveTo(w*.08f,h*.62f); grass.lineTo(w*.92f,h*.62f); grass.lineTo(w,h); grass.lineTo(0,h); grass.close(); c.drawPath(grass,p);
        line(c,Color.argb(210,235,245,230),2); c.drawLine(w*.08f,h*.62f,w*.92f,h*.62f,p); c.drawOval(new RectF(w*.43f,h*.68f,w*.57f,h*.94f),p);
        fill(c,Color.rgb(245,190,76)); c.drawCircle(w*.13f,h*.14f,4,p); c.drawCircle(w*.87f,h*.14f,4,p);
        for(int i=0;i<5;i++){fill(c,Color.argb(24,255,255,255)); c.drawCircle(w*(.2f+i*.15f),h*.78f,16+i*5,p);}
    }

    private void pitch(Canvas c, float w, float h) {
        fill(c,Color.rgb(20,91,65)); c.drawRoundRect(new RectF(0,0,w,h),18,18,p);
        for(int i=0;i<8;i++){fill(c,i%2==0?Color.rgb(27,105,72):Color.rgb(23,96,66)); c.drawRect(0,h*i/8f,w,h*(i+1)/8f,p);}
        line(c,Color.argb(220,240,248,230),2);
        c.drawRoundRect(new RectF(8,8,w-8,h-8),8,8,p);
        c.drawLine(8,h*.5f,w-8,h*.5f,p); c.drawCircle(w*.5f,h*.5f,Math.min(w,h)*.12f,p);
        c.drawRect(w*.29f,8,w*.71f,h*.22f,p); c.drawRect(w*.29f,h*.78f,w*.71f,h-8,p);
        String[] names={"LW","ST","RW","CM","CM","CM","LB","CB","CB","RB","GK"};
        float[][] pos={{.22f,.29f},{.5f,.23f},{.78f,.29f},{.34f,.45f},{.5f,.42f},{.66f,.45f},{.18f,.69f},{.39f,.72f},{.61f,.72f},{.82f,.69f},{.5f,.88f}};
        for(int i=0;i<names.length;i++){float x=w*pos[i][0],y=h*pos[i][1]; fill(c,Color.rgb(240,190,75)); c.drawCircle(x,y,Math.min(w,h)*.047f,p); line(c,Color.WHITE,1.5f); c.drawCircle(x,y,Math.min(w,h)*.047f,p); p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(w,h)*.034f); p.setColor(Color.rgb(15,28,38)); c.drawText(names[i],x,y+Math.min(w,h)*.012f,p);}
    }

    private void player(Canvas c, float w, float h) {
        fill(c,Color.rgb(23,38,58)); c.drawRoundRect(new RectF(0,0,w,h),14,14,p);
        p.setShader(new android.graphics.LinearGradient(0,0,w,h,Color.rgb(41,91,105),Color.rgb(20,34,52),android.graphics.Shader.TileMode.CLAMP)); c.drawRoundRect(new RectF(0,0,w,h),14,14,p); p.setShader(null);
        fill(c,Color.rgb(242,190,75)); c.drawCircle(w*.5f,h*.25f,Math.min(w,h)*.12f,p);
        fill(c,Color.rgb(40,132,126)); Path shirt=new Path(); shirt.moveTo(w*.34f,h*.43f); shirt.lineTo(w*.66f,h*.43f); shirt.lineTo(w*.78f,h*.82f); shirt.lineTo(w*.22f,h*.82f); shirt.close(); c.drawPath(shirt,p);
        line(c,Color.argb(180,255,255,255),2); c.drawLine(w*.5f,h*.46f,w*.5f,h*.78f,p);
        fill(c,Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(w,h)*.12f); c.drawText("TW",w*.5f,h*.68f,p);
    }
}