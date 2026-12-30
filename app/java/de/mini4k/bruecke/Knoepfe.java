package de.mini4k.bruecke;

import android.content.Context;
import android.graphics.*;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Runder Symbolknopf mit Beschriftung darunter. */
class RundKnopf extends View implements Sprache.Neu {
    static final int GLAS=0x8c0c0f13;
    protected final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); protected final float d; private int sym, farbe=GLAS, symFarbe=0xffffffff; /** deutsch, und wie es auf dem Schirm steht */ private String text, schild;
    RundKnopf(Context c,int sym,String text,OnClickListener l){ super(c); setDefaultFocusHighlightEnabled(false); d=getResources().getDisplayMetrics().density; this.sym=sym; this.text=text; schild=Sprache.t(text); Sprache.sag(this,text); setOnClickListener(l); }
    void setze(int s,String t,int f,int sf){ if(s==sym&&t.equals(text)&&f==farbe&&sf==symFarbe) return; sym=s; text=t; schild=Sprache.t(t); farbe=f; symFarbe=sf; if(!t.isEmpty()) Sprache.sag(this,t); invalidate(); }
    public void neu(){ schild=Sprache.t(text); }
    @Override protected void drawableStateChanged(){ super.drawableStateChanged(); invalidate(); }
    @Override protected void onDraw(Canvas c){ float x=getWidth()/2f, r=Math.min(26*d,x-d); boolean txt=!text.isEmpty(); if(txt) r=Math.min(r,(getHeight()-19*d)/2); float y=r+d; if(!txt) y=getHeight()/2f;
        p.setStyle(Paint.Style.FILL); p.setColor(farbe); c.drawCircle(x,y,r,p); if(isPressed()){ p.setColor(0x40ffffff); c.drawCircle(x,y,r,p); }
        Symbol.male(c,p,sym,x,y,25*d,symFarbe);
        if(txt){ p.setStyle(Paint.Style.FILL); p.setTypeface(Schrift.FETT); p.setTextSize(11*d); p.setTextSize(11*d*Math.min(1,(getWidth()-2*d)/p.measureText(schild))); p.setTextAlign(Paint.Align.CENTER); p.setColor(0xffffffff); p.setShadowLayer(3*d,0,0,0xcc000000); c.drawText(schild,x,y+r+14*d,p); p.clearShadowLayer(); } }
}

/** Ausloeser: weiss = Foto/Reihe, rot = Video, Quadrat = Aufnahme laeuft. */
final class Ausloeser extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float d; private boolean video, laeuft;
    Ausloeser(Context c,OnClickListener l){ super(c); setDefaultFocusHighlightEnabled(false); d=getResources().getDisplayMetrics().density; Sprache.sag(this,"Auslöser"); setOnClickListener(l); }
    void setze(boolean v,boolean l){ if(v==video&&l==laeuft) return; video=v; laeuft=l; invalidate(); }
    @Override protected void drawableStateChanged(){ super.drawableStateChanged(); invalidate(); }
    @Override protected void onDraw(Canvas c){ float x=getWidth()/2f,y=getHeight()/2f,r=x-4*d; p.setStyle(Paint.Style.FILL); p.setColor(0x59000000); c.drawCircle(x,y,r,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f*d); p.setColor(0xffffffff); c.drawCircle(x,y,r,p); p.setStyle(Paint.Style.FILL); p.setColor(video||laeuft?0xfff0353f:0xffffffff);
        float i=(r-6*d)*(isPressed()?0.88f:1); if(laeuft) c.drawRoundRect(x-12*d,y-12*d,x+12*d,y+12*d,4*d,4*d,p); else c.drawCircle(x,y,i,p); }
}

/** Loest erst aus, wenn der Finger eine Sekunde liegen bleibt; loslassen bricht ab. */
final class HaltKnopf extends View {
    private static final long DAUER=1000; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float d; private final String text; private final int farbe; private final Runnable tat; private long ab=0;
    HaltKnopf(Context c,String t,int f,Runnable tat){ super(c); setDefaultFocusHighlightEnabled(false); d=getResources().getDisplayMetrics().density; text=t; farbe=f; this.tat=tat; Sprache.sag(this,t); }
    @Override public boolean onTouchEvent(MotionEvent e){ int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){ ab=MainActivity.uhr(); postInvalidateOnAnimation(); }
        else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL||(a==MotionEvent.ACTION_MOVE&&(e.getX()<0||e.getY()<0||e.getX()>getWidth()||e.getY()>getHeight()))){ ab=0; invalidate(); }
        return true; }
    @Override protected void onDetachedFromWindow(){ super.onDetachedFromWindow(); ab=0; }
    @Override protected void onDraw(Canvas c){ float w=getWidth(),h=getHeight(),r=h/2; float teil=ab==0?0:Math.min(1,(MainActivity.uhr()-ab)/(float)DAUER);
        p.setStyle(Paint.Style.FILL); p.setColor((farbe&0xffffff)|0x66000000); c.drawRoundRect(0,0,w,h,r,r,p);
        if(teil>0){ c.save(); c.clipRect(0,0,w*teil,h); p.setColor(farbe); c.drawRoundRect(0,0,w,h,r,r,p); c.restore(); }
        p.setColor(0xffffffff); p.setTypeface(Schrift.FETT); p.setTextSize(15*d); p.setTextAlign(Paint.Align.CENTER); String s=Sprache.t(text); float pass=Math.min(1,(w-20*d)/p.measureText(s)); p.setTextSize(15*d*pass); c.drawText(s,w/2,h/2+5.3f*d*pass,p);
        if(ab!=0){ if(teil>=1){ ab=0; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); post(tat); } else postInvalidateOnAnimation(); } }
}
