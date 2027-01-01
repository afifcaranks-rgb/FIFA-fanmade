package com.afifi.fifataiwan;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.view.View;

/** Original football artwork inspired by modern football-game presentation.
 * All shapes, player art and stadium visuals are generated locally; no EA assets are copied.
 */
public final class GameArtView extends View {
    public static final int STADIUM = 0, PITCH = 1, PLAYER = 2;
    private final int mode;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GameArtView(Context c, int mode) {
        super(c);
        this.mode = mode;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private void paint(Canvas c, int color) { p.setColor(color); p.setStyle(Paint.Style.FILL); p.setShader(null); }
    private void stroke(int color, float width) { p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); p.setShader(null); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(), h=getHeight();
        if (mode==STADIUM) stadium(c,w,h);
        else if (mode==PITCH) pitch(c,w,h);
        else player(c,w,h);
    }

    private void stadium(Canvas c,float w,float h) {
        p.setShader(new LinearGradient(0,0,w,h,Color.rgb(8,18,39),Color.rgb(22,64,76),Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p); p.setShader(null);
        // Floodlights and beams
        for(int side=0;side<2;side++) {
            float x=side==0?w*.10f:w*.90f;
            p.setShader(new LinearGradient(x,0,x,h,Color.argb(70,180,230,255),Color.TRANSPARENT,Shader.TileMode.CLAMP));
            Path beam=new Path(); beam.moveTo(x-5, h*.12f); beam.lineTo(x+5,h*.12f); beam.lineTo(w*.58f,h); beam.lineTo(w*.42f,h); beam.close(); c.drawPath(beam,p); p.setShader(null);
            paint(c,Color.rgb(235,245,255)); c.drawRoundRect(x-12,h*.08f,x+12,h*.13f,4,4,p);
        }
        // Tiered stands
        paint(c,Color.rgb(14,27,48)); c.drawRect(0,h*.20f,w,h*.70f,p);
        for(int tier=0;tier<5;tier++) {
            int col=Color.rgb(24+tier*3,42+tier*4,65+tier*4);
            paint(c,col); c.drawRect(0,h*(.25f+tier*.075f),w,h*(.29f+tier*.075f),p);
        }
        // Crowd lights
        for(int i=0;i<180;i++) {
            float x=(i*47%997)/997f*w;
            float y=h*(.27f+(i*29%390)/1000f);
            int[] colors={Color.rgb(235,190,93),Color.rgb(100,190,205),Color.rgb(220,230,239)};
            paint(c,colors[i%3]); c.drawCircle(x,y,1.1f+(i%3)*.35f,p);
        }
        // Pitch perspective
        Path field=new Path(); field.moveTo(w*.17f,h*.67f); field.lineTo(w*.83f,h*.67f); field.lineTo(w*1.04f,h); field.lineTo(w*-.04f,h); field.close();
        p.setShader(new LinearGradient(0,h*.65f,0,h,Color.rgb(45,139,91),Color.rgb(17,83,59),Shader.TileMode.CLAMP)); c.drawPath(field,p); p.setShader(null);
        stroke(Color.argb(210,235,245,230),1.6f); c.drawLine(w*.17f,h*.67f,w*.83f,h*.67f,p); c.drawOval(new RectF(w*.43f,h*.70f,w*.57f,h*.91f),p);
        // Event strip
        paint(c,Color.argb(220,7,16,30)); c.drawRoundRect(w*.29f,h*.08f,w*.71f,h*.17f,8,8,p);
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(w,h)*.075f); p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",1)); p.setColor(Color.rgb(244,196,91)); c.drawText("TAIWAN PREMIER",w*.5f,h*.145f,p);
    }

    private void pitch(Canvas c,float w,float h) {
        paint(c,Color.rgb(15,79,56)); c.drawRoundRect(new RectF(0,0,w,h),18,18,p);
        for(int i=0;i<10;i++){paint(c,i%2==0?Color.rgb(28,111,72):Color.rgb(21,94,63)); c.drawRect(0,h*i/10f,w,h*(i+1)/10f,p);}
        stroke(Color.argb(230,245,249,231),2); c.drawRoundRect(new RectF(8,8,w-8,h-8),10,10,p);
        c.drawLine(8,h*.5f,w-8,h*.5f,p); c.drawCircle(w*.5f,h*.5f,Math.min(w,h)*.12f,p);
        c.drawRect(w*.29f,8,w*.71f,h*.19f,p); c.drawRect(w*.29f,h*.81f,w*.71f,h-8,p);
        c.drawRect(w*.40f,8,w*.60f,h*.07f,p); c.drawRect(w*.40f,h*.93f,w*.60f,h-8,p);
        String[] names={"LW","ST","RW","CM","CM","CM","LB","CB","CB","RB","GK"};
        float[][] pos={{.22f,.29f},{.5f,.23f},{.78f,.29f},{.34f,.45f},{.5f,.42f},{.66f,.45f},{.18f,.69f},{.39f,.72f},{.61f,.72f},{.82f,.69f},{.5f,.88f}};
        for(int i=0;i<names.length;i++){
            float x=w*pos[i][0],y=h*pos[i][1],r=Math.min(w,h)*.046f;
            paint(c,Color.rgb(245,194,83)); c.drawCircle(x,y,r,p);
            stroke(Color.WHITE,1.5f); c.drawCircle(x,y,r,p);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(w,h)*.032f); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); p.setColor(Color.rgb(12,30,38)); c.drawText(names[i],x,y+Math.min(w,h)*.012f,p);
        }
    }

    private void player(Canvas c,float w,float h) {
        RectF card=new RectF(0,0,w,h);
        p.setShader(new LinearGradient(0,0,w,h,Color.rgb(45,103,115),Color.rgb(12,26,48),Shader.TileMode.CLAMP));
        c.drawRoundRect(card,14,14,p); p.setShader(null);
        stroke(Color.rgb(219,179,91),2); c.drawRoundRect(new RectF(1,1,w-1,h-1),14,14,p);
        // Graphic rays
        paint(c,Color.argb(24,255,255,255));
        for(int i=0;i<5;i++){Path ray=new Path();ray.moveTo(w*.5f,h*.32f);ray.lineTo(w*(i*.25f),0);ray.lineTo(w*((i+1)*.25f),0);ray.close();c.drawPath(ray,p);}
        // Player portrait
        paint(c,Color.rgb(190,132,91)); c.drawCircle(w*.5f,h*.31f,Math.min(w,h)*.14f,p);
        paint(c,Color.rgb(28,35,47)); c.drawArc(new RectF(w*.35f,h*.18f,w*.65f,h*.36f),180,180,true,p);
        paint(c,Color.rgb(34,127,135));
        Path shirt=new Path();shirt.moveTo(w*.34f,h*.48f);shirt.lineTo(w*.66f,h*.48f);shirt.lineTo(w*.84f,h*.88f);shirt.lineTo(w*.16f,h*.88f);shirt.close();c.drawPath(shirt,p);
        paint(c,Color.rgb(239,195,89)); c.drawRect(w*.46f,h*.49f,w*.54f,h*.84f,p);
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",1));p.setTextSize(Math.min(w,h)*.12f);p.setColor(Color.WHITE);c.drawText("TW",w*.5f,h*.73f,p);
        paint(c,Color.argb(230,7,16,29));c.drawRect(0,h*.88f,w,h,p);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.min(w,h)*.105f);p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setColor(Color.rgb(245,198,94));c.drawText("LIN WEI",w*.5f,h*.97f,p);
    }
}
