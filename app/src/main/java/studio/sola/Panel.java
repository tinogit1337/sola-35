package studio.sola;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import java.util.*;

final class Panel extends View {
    final Main a;
    final Paint p=new Paint(3);
    static final int PAPER=0xfffff8ec,GOLD=0xffffbb51,GREY=0xffaaa9a7,INK=0xff101011;
    final Typeface bold=Typeface.create("sans-serif-medium",0),mono=Typeface.MONOSPACE;
    final int[][] settings=new int[Film.names.length][];
    int film,mode=-1;
    float scale,w,h,top,end,base,shutter,pos,fx,fy,downX,downY,start;
    boolean grid,drag,pinched;
    long focusTime,blinkTime,downTime;
    ValueAnimator anim;
    ScaleGestureDetector pinch;
    Panel(Main main){
        super(main);a=main;
        film=a.prefs.getInt("film",0);grid=a.prefs.getBoolean("grid",false);pos=film;
        for(int i=0;i<settings.length;i++){
            settings[i]=Film.defaults.clone();
            for(int j=0;j<settings[i].length;j++)settings[i][j]=a.prefs.getInt(i+"_"+j,settings[i][j]);
        }
        p.setStrokeCap(Paint.Cap.ROUND);p.setTextAlign(Paint.Align.CENTER);
        pinch=new ScaleGestureDetector(a,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){zoom(a.zoom*d.getScaleFactor());return true;}
        });
    }
    Film current(){return new Film(film,settings[film]);}
    void persist(){
        SharedPreferences.Editor e=a.prefs.edit().putInt("film",film).putBoolean("grid",grid);
        for(int j=0;j<settings[film].length;j++)e.putInt(film+"_"+j,settings[film][j]);
        e.apply();
    }
    protected void onSizeChanged(int x,int y,int oldX,int oldY){
        scale=Math.min(x/390f,y/802f);w=x/scale;h=y/scale;
        top=60+(h-802)*.20f;end=top+520;
        base=end+(h-end-220)*.25f;shutter=h-65-(h-802)*.09f;
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.round(390*scale),Math.round(520*scale));
        lp.leftMargin=(x-lp.width)/2;lp.topMargin=Math.round(top*scale);a.finder.setLayoutParams(lp);
    }
    void pen(int color,float width){p.setColor(color);p.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);p.setStrokeWidth(width);}
    void line(Canvas c,float x,float y,float u,float v,int color,float width){pen(color,width);c.drawLine(x,y,u,v,p);}
    void circle(Canvas c,float x,float y,float r,int color,float width){pen(color,width);c.drawCircle(x,y,r,p);}
    void label(Canvas c,String s,float x,float y,float size,int color,Typeface font){
        pen(color,0);p.setTypeface(font);p.setTextSize(size);c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
    }
    void box(Canvas c,float x,float y,float r,int color){
        pen(color,0);c.drawRoundRect(x-r,y-r,x+r,y+r,r*.42f,r*.42f,p);
    }
    void zoom(float v){a.zoom=Math.max(a.min,Math.min(a.max,v));a.cam.post(a::repeat);invalidate();}
    float[] lenses(){
        if(a.max<1.95f)return new float[]{1};
        if(a.min<.99f)return a.max>=5?new float[]{a.min,1,2,5}:new float[]{a.min,1,2};
        return a.max>=5?new float[]{1,2,5}:new float[]{1,2};
    }
    String decimal(float n){return String.format(Locale.US,"%.1f",n).replaceAll("\\.0$","").replaceFirst("^0\\.",".");}
    void blink(){blinkTime=android.os.SystemClock.uptimeMillis();invalidate();}
    protected void onDraw(Canvas c){
        c.scale(scale,scale);c.translate((w-390)/2,0);
        long now=android.os.SystemClock.uptimeMillis();
        float t=top*.55f;
        for(int i=0;i<16;i++){line(c,30,t-6,30,t-12,GOLD,1.9f);c.rotate(22.5f,30,t);}
        label(c,"S O L A",78,t,15,PAPER,bold);label(c,"35",119,t,12,GOLD,mono);
        label(c,"4 ∶ 3",232,t,13,GREY,bold);
        int color=grid?GOLD:PAPER;
        for(int i:new int[]{-4,4}){line(c,298+i,t-10,298+i,t+10,color,1.6f);line(c,288,t+i,308,t+i,color,1.6f);}
        c.save();c.translate(356,t);
        Path bolt=new Path();bolt.moveTo(3,-11);bolt.lineTo(-8,1);bolt.lineTo(-1,1);bolt.lineTo(-3,11);bolt.lineTo(8,-1);bolt.lineTo(1,-1);bolt.close();
        pen(a.torch?GOLD:a.flash?PAPER:GREY,a.torch?0:1.55f);c.drawPath(bolt,p);
        if(!a.torch)line(c,-10,-10,10,10,a.flash?PAPER:GREY,1.6f);c.restore();
        if(grid)for(int j=1;j<=2;j++){
            line(c,130*j,top,130*j,end,0x68ffffff,.7f);
            line(c,0,top+520*j/3f,390,top+520*j/3f,0x68ffffff,.7f);
        }
        if(!a.granted())label(c,"Tap the shutter to allow camera access",195,top+255,16,PAPER,bold);
        if(now-focusTime<1100){
            float r=29+13*Math.max(0,1-(now-focusTime)/200f);
            c.save();c.clipRect(0,top,390,end);pen(GOLD,1.5f);c.drawRoundRect(fx-r,fy-r,fx+r,fy+r,6,6,p);c.restore();postInvalidateOnAnimation();
        }
        float[] z=lenses();float cy=end-37;
        if(a.max>1){
            float radius=z.length*21+3;
            pen(0x940a0a0b,0);c.drawRoundRect(195-radius,cy-21,195+radius,cy+21,24,24,p);
            int best=0;for(int j=1;j<z.length;j++)if(Math.abs(a.zoom-z[j])<Math.abs(a.zoom-z[best]))best=j;
            for(int j=0;j<z.length;j++){
                float x=195+42*(j-(z.length-1)/2f);
                if(best==j)circle(c,x,cy,17,0x55ffffff,0);
                label(c,best==j?decimal(a.zoom)+"×":decimal(z[j]),x,cy,12,best==j?GOLD:PAPER,bold);
            }
        }
        if(now-blinkTime<185){pen(((int)(180*(1-(now-blinkTime)/185f)))<<24,0);c.drawRect(0,top,390,end,p);postInvalidateOnAnimation();}
        float row=base+29;
        box(c,34,row,19,0xff242426);box(c,356,row,19,mode<0?0xff242426:GOLD);
        pen(mode<0?GOLD:PAPER,1.5f);c.drawRoundRect(24,row-8,44,row+8,2,2,p);
        for(int i=-1;i<2;i++)for(int j:new int[]{-1,1})line(c,34+i*6,row+j*5,34+i*6,row+j*5.5f,mode<0?GOLD:PAPER,2);
        for(int j=-1;j<=1;j++){
            float y=row+j*6,x=356+(j==0?4:-4);
            line(c,347,y,365,y,mode<0?PAPER:INK,1.5f);circle(c,x,y,2.4f,mode<0?PAPER:INK,0);
        }
        if(mode<0)label(c,Film.names[film],195,row,21,PAPER,bold);
        else{
            label(c,"‹",88,row,23,GREY,bold);label(c,"›",302,row,23,GREY,bold);
            label(c,Film.controls[mode],195,row,18,PAPER,bold);
        }
        dial(c);
        float y=shutter;
        circle(c,195,y,38,PAPER,2.3f);circle(c,195,y,a.busy?25:32,a.busy?GOLD:PAPER,0);
        if(a.busy){pen(GOLD,3);c.drawArc(157,y-38,233,y+38,now%800*.45f,95,false,p);postInvalidateOnAnimation();}
        box(c,58,y,24,0xff29292b);
        if(a.thumb!=null){
            c.save();Path clip=new Path();clip.addRoundRect(34,y-24,82,y+24,10,10,Path.Direction.CW);c.clipPath(clip);
            Bitmap b=a.thumb;float factor=48f/Math.min(b.getWidth(),b.getHeight());float dx=b.getWidth()*factor/2,dy=b.getHeight()*factor/2;
            c.drawBitmap(b,null,new RectF(58-dx,y-dy,58+dx,y+dy),p);c.restore();
        }else{
            pen(PAPER,1.6f);c.drawRoundRect(47,y-10,69,y+10,3,3,p);circle(c,54,y-4,2,PAPER,0);
            line(c,48,y+7,60,y-2,PAPER,1.5f);line(c,60,y-2,68,y+5,PAPER,1.5f);
        }
        circle(c,332,y,25,0xff262628,0);
        for(int i=0;i<2;i++){pen(PAPER,2);c.drawArc(321,y-11,343,y+11,190,135,false,p);
            line(c,341,y-6,341,y-12,PAPER,2);line(c,341,y-6,335,y-6,PAPER,2);c.rotate(180,332,y);}
    }
    float step(){return mode<0?61:27;}
    void dial(Canvas c){
        float pivot=base+490;
        c.save();c.clipRect(0,base+50,390,shutter-42);
        for(int j=-36;j<=36;j++){
            int div=mode<0?10:4;
            int k=Math.round(pos)*div+j;
            float diff=k/(float)div-pos,dx=diff*step();
            if(Math.abs(dx)>195||mode>=0&&(k<low()*div||k>10*div))continue;
            c.save();c.rotate(dx*.134f,195,pivot);
            float fade=1-Math.abs(dx)/206;
            boolean major=k%div==0,selected=major&&Math.abs(diff)<.5;
            int col=selected?GOLD:Color.argb((int)(fade*(major?245:155)),210,210,207);
            line(c,195,base+66,195,base+(major?85:k%5==0?79:73),col,major?2:1);
            if(major&&(mode<0||k/div%2==0||selected)){
                int n=k/div;
                String s=mode<0?String.format(Locale.US,"%02d",Math.floorMod(n,Film.names.length)+1):Integer.toString(n);
                if(mode<0||selected||Math.abs(diff)>1.1)label(c,s,195,base+100,selected?14:11,col,mono);
            }
            c.restore();
        }
        Path tri=new Path();tri.moveTo(190,base+52);tri.lineTo(200,base+52);tri.lineTo(195,base+60);tri.close();pen(GOLD,0);c.drawPath(tri,p);c.restore();
    }
    int low(){return mode==8?0:-10;}
    float limit(float v){return mode<0?v:Math.max(low(),Math.min(10,v));}
    void adjust(float value){
        int old=Math.round(pos);pos=limit(value);int n=Math.round(pos);
        if(old!=n)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if(mode<0)film=Math.floorMod(n,Film.names.length);else settings[film][mode]=n;
        a.finder.film=current();invalidate();
    }
    void snap(float target){
        if(anim!=null)anim.cancel();
        anim=ValueAnimator.ofFloat(pos,Math.round(limit(target)));anim.setDuration(235);
        anim.setInterpolator(new DecelerateInterpolator(2));
        anim.addUpdateListener(v->{adjust((float)v.getAnimatedValue());if(v.getAnimatedFraction()>=1)persist();});anim.start();
    }
    void select(int m){
        if(anim!=null)anim.cancel();persist();mode=m;pos=m<0?film:settings[film][m];performHapticFeedback(3);invalidate();
    }
    public boolean onTouchEvent(MotionEvent e){
        float x=e.getX()/scale-(w-390)/2,y=e.getY()/scale;
        if(e.getActionMasked()==0){
            downX=x;downY=y;downTime=e.getEventTime();pinched=false;
            drag=y>=base+50&&y<shutter-42;
            if(drag&&anim!=null)anim.cancel();start=pos;
        }
        if(downY>=top&&downY<end){
            pinch.onTouchEvent(e);if(e.getPointerCount()>1)pinched=true;
        }
        float delta=downX-x;
        if(e.getActionMasked()==2&&drag)adjust(start+delta/step());
        if(e.getActionMasked()==3&&drag)snap(pos);
        if(e.getActionMasked()!=1||pinched)return true;
        boolean tap=Math.abs(delta)<7&&Math.abs(downY-y)<9;
        if(drag){snap(tap?start+(x-195)/step():pos);return true;}
        if(!tap)return true;
        if(y<top){
            if(x>328&&a.flash){a.torch=!a.torch;a.cam.post(a::repeat);}
            else if(x>265&&x<328){grid=!grid;persist();}
        }else if(y<end){
            float[] z=lenses();int i=(int)Math.floor((x-195)/42+z.length/2f);
            if(y>end-63&&i>=0&&i<z.length)zoom(z[i]);
            else{fx=x;fy=y;focusTime=e.getEventTime();a.focus(x/390,(y-top)/520);}
        }else if(y<base+50){
            if(x<65){if(mode<0)snap(pos+1);else select(-1);}
            else if(x>325)select(mode<0?0:-1);
            else if(mode<0)snap(pos+1);
            else if(e.getEventTime()-downTime>475)snap(Film.defaults[mode]);
            else select(Math.floorMod(mode+(x<150?-1:1),Film.controls.length));
        }else if(Math.abs(y-shutter)<50){
            if(Math.abs(x-195)<53)a.shoot();
            else if(x<100)a.gallery();
            else if(x>290&&!a.busy){a.front=!a.front;a.torch=false;a.zoom=1;a.restart();}
        }
        invalidate();return true;
    }
}
