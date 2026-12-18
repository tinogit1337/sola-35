package studio.sola;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.*;

final class Panel extends View {
    final Main a;
    final Paint p=new Paint(3);
    static final int DARK=0xff402f25,RED=0xffba4128,GREY=0xff806954,CREAM=0xfff3e7d0;
    final Typeface bold=Typeface.create("sans-serif-medium",0),mono=Typeface.MONOSPACE;
    final Typeface print=Typeface.create("serif",Typeface.NORMAL);
    final String[] moods={"夕暮れ","日常","新緑","春霞","街角","路地裏","思い出","晴れ間","木漏れ日","薄明かり","映画"};
    final String[] translations={"露出","暖かさ","色合い","彩度","コントラスト","シャドウ","ハイライト","粒状感","強さ"};
    final Paint paper=new Paint();
    final int[][] settings=new int[Film.names.length][];
    int film,mode=-1,printStyle;
    float scale,w,h,top,end,base,shutter,pos,fx,fy,downX,downY,start;
    float headerScale,headerStart;
    int topInset;
    boolean grid,drag,pinched;
    long focusTime,blinkTime,downTime;
    ValueAnimator anim;
    ScaleGestureDetector pinch;
    Panel(Main main){
        super(main);a=main;
        // A single tiled paper texture stays outside the photographic image.
        Bitmap tile=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888);
        Random random=new Random(35);
        int[] pixels=new int[192*192];
        for(int i=0;i<pixels.length;i++){
            int d=(int)Math.max(-14,Math.min(10,random.nextGaussian()*4));
            pixels[i]=Color.rgb(243+d,231+d,208+d);
        }
        tile.setPixels(pixels,0,192,0,0,192,192);
        paper.setShader(new BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT));
        printStyle=a.prefs.getInt("printStyle",PrintFrame.OFF);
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
    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets){
        // Keep the same clearance when the transient status bar appears in fullscreen.
        int safe;
        if(android.os.Build.VERSION.SDK_INT>=30){
            safe=insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()
                |WindowInsets.Type.displayCutout()|WindowInsets.Type.captionBar()).top;
        }else{
            DisplayCutout cutout=insets.getDisplayCutout();
            safe=Math.max(insets.getStableInsetTop(),cutout==null?0:cutout.getSafeInsetTop());
        }
        if(topInset!=safe){
            topInset=safe;
            layoutCamera(getWidth(),getHeight());
        }
        return insets;
    }
    @Override protected void onSizeChanged(int x,int y,int oldX,int oldY){
        layoutCamera(x,y);
    }
    private void layoutCamera(int x,int y){
        if(x<=0||y<=0)return;
        // The header follows the phone width, even if a shorter screen needs a narrower finder.
        headerStart=Math.max(topInset,24*getResources().getDisplayMetrics().density);
        float usable=y-headerStart;
        if(usable<=0)return;
        headerScale=Math.min(x/390f,usable/680f);
        float spare=Math.max(0,usable-804*headerScale);
        float headerHeight=62*headerScale+Math.min(12*headerScale,spare*.2f);
        float previewTop=headerStart+headerHeight;
        scale=Math.min(x/390f,(y-previewTop)/742f);
        w=x/scale;h=y/scale;
        top=previewTop/scale;end=top+520;
        float extra=Math.max(0,h-end-222);
        base=end+.5f+extra*.25f;shutter=h-65-extra*.09f;
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.round(390*scale),Math.round(520*scale));
        lp.leftMargin=(x-lp.width)/2;lp.topMargin=Math.round(previewTop);
        a.finder.setLayoutParams(lp);
        invalidate();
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
        c.drawRect((390-w)/2,0,(390+w)/2,top,paper);
        c.drawRect((390-w)/2,end,(390+w)/2,h,paper);
        c.save();
        c.translate(195,top);
        c.scale(headerScale/scale,headerScale/scale);
        c.translate(-195,0);
        float t=-(top*scale-headerStart)/(2*headerScale);
        c.save();c.translate(34,t);
        circle(c,0,-2,13,RED,0);
        Path hills=new Path();hills.moveTo(-17,5);hills.quadTo(-10,-5,3,5);
        hills.quadTo(10,0,17,5);hills.lineTo(17,14);hills.lineTo(-17,14);hills.close();
        pen(CREAM,0);c.drawPath(hills,p);
        hills.reset();hills.moveTo(-16,7);hills.quadTo(-9,-2,3,7);hills.quadTo(10,2,16,6);
        pen(DARK,1.8f);c.drawPath(hills,p);
        line(c,-10,10,-3,10,DARK,1.2f);line(c,-2,13,5,13,DARK,1.2f);c.restore();
        label(c,"Sola",78,t-1,24,DARK,print);
        label(c,"35",113,t,13,RED,mono);
        line(c,131,t-8,131,t+8,0x55755739,1);
        label(c,"そら",152,t,12,GREY,print);
        int frameColor=printStyle==PrintFrame.OFF?GREY:RED;
        label(c,"4 ∶ 3",219,t,13,frameColor,bold);
        pen(frameColor,1.45f);c.drawRoundRect(240,t-9,256,t+9,2,2,p);
        if(printStyle!=PrintFrame.OFF){
            pen(RED,0);c.drawRect(243,t-6,253,t+(printStyle==PrintFrame.CAPTION?3:6),p);
            if(printStyle==PrintFrame.CAPTION)line(c,244,t+6,248,t+6,RED,1.3f);
        }
        int color=grid?RED:DARK;
        for(int i:new int[]{-4,4}){line(c,298+i,t-10,298+i,t+10,color,1.6f);line(c,288,t+i,308,t+i,color,1.6f);}
        c.save();c.translate(356,t);
        Path bolt=new Path();bolt.moveTo(3,-11);bolt.lineTo(-8,1);bolt.lineTo(-1,1);bolt.lineTo(-3,11);bolt.lineTo(8,-1);bolt.lineTo(1,-1);bolt.close();
        pen(a.torch?RED:a.flash?DARK:GREY,a.torch?0:1.55f);c.drawPath(bolt,p);
        if(!a.torch)line(c,-10,-10,10,10,a.flash?DARK:GREY,1.6f);c.restore();
        c.restore();
        if(grid)for(int j=1;j<=2;j++){
            line(c,130*j,top,130*j,end,0x68ffffff,.7f);
            line(c,0,top+520*j/3f,390,top+520*j/3f,0x68ffffff,.7f);
        }
        if(!a.granted())label(c,"Tap the shutter to allow camera access",195,top+255,16,CREAM,bold);
        if(now-focusTime<1100){
            float r=29+13*Math.max(0,1-(now-focusTime)/200f);
            c.save();c.clipRect(0,top,390,end);pen(0xffffd09a,1.5f);c.drawRoundRect(fx-r,fy-r,fx+r,fy+r,6,6,p);c.restore();postInvalidateOnAnimation();
        }
        float[] z=lenses();float cy=end-37;
        if(a.max>1){
            float radius=z.length*21+3;
            pen(0xad271a13,0);c.drawRoundRect(195-radius,cy-21,195+radius,cy+21,24,24,p);
            int best=0;for(int j=1;j<z.length;j++)if(Math.abs(a.zoom-z[j])<Math.abs(a.zoom-z[best]))best=j;
            for(int j=0;j<z.length;j++){
                float x=195+42*(j-(z.length-1)/2f);
                if(best==j)circle(c,x,cy,17,0x55ffffff,0);
                label(c,best==j?decimal(a.zoom)+"×":decimal(z[j]),x,cy,12,best==j?0xffffc57a:CREAM,bold);
            }
        }
        if(now-blinkTime<185){pen((((int)(180*(1-(now-blinkTime)/185f)))<<24)|0x2d170f,0);c.drawRect(0,top,390,end,p);postInvalidateOnAnimation();}
        float row=base+29;
        box(c,34,row,19,0xffe6d6ba);box(c,356,row,19,mode<0?0xffe6d6ba:RED);
        pen(mode<0?RED:DARK,1.5f);c.drawRoundRect(24,row-8,44,row+8,2,2,p);
        for(int i=-1;i<2;i++)for(int j:new int[]{-1,1})line(c,34+i*6,row+j*5,34+i*6,row+j*5.5f,mode<0?RED:DARK,2);
        for(int j=-1;j<=1;j++){
            float y=row+j*6,x=356+(j==0?4:-4);
            line(c,347,y,365,y,mode<0?DARK:CREAM,1.5f);circle(c,x,y,2.4f,mode<0?DARK:CREAM,0);
        }
        label(c,mode<0?moods[film]:translations[mode],195,row-13,10.5f,RED,print);
        if(mode<0)label(c,Film.names[film],195,row+5,20,DARK,print);
        else{
            label(c,"‹",88,row,23,GREY,bold);label(c,"›",302,row,23,GREY,bold);
            label(c,Film.controls[mode],195,row+5,18,DARK,print);
        }
        dial(c);
        float y=shutter;
        circle(c,195,y+2,39,0x20563522,0);
        circle(c,195,y,39,0xfffcf4e2,0);circle(c,195,y,39,0xff917458,1.2f);
        circle(c,195,y,35,0xffd7c09d,1.2f);
        float radius=a.busy?26:31;
        circle(c,195,y+1,radius,0xff85331f,0);
        pen(RED,0);
        p.setShader(new LinearGradient(195,y-radius,195,y+radius,0xffdf6645,0xffbd4027,Shader.TileMode.CLAMP));
        c.drawCircle(195,y-1,radius,p);p.setShader(null);
        pen(0x66ffdfb4,1);c.drawArc(195-radius+2,y-radius+1,195+radius-2,y+radius-3,201,127,false,p);
        if(a.busy){pen(RED,3);c.drawArc(157,y-38,233,y+38,now%800*.45f,95,false,p);postInvalidateOnAnimation();}
        box(c,58,y,24,0xffe0cbae);
        if(a.thumb!=null){
            c.save();Path clip=new Path();clip.addRoundRect(34,y-24,82,y+24,10,10,Path.Direction.CW);c.clipPath(clip);
            Bitmap b=a.thumb;float factor=48f/Math.min(b.getWidth(),b.getHeight());float dx=b.getWidth()*factor/2,dy=b.getHeight()*factor/2;
            c.drawBitmap(b,null,new RectF(58-dx,y-dy,58+dx,y+dy),p);c.restore();
        }else{
            pen(DARK,1.6f);c.drawRoundRect(47,y-10,69,y+10,3,3,p);circle(c,54,y-4,2,DARK,0);
            line(c,48,y+7,60,y-2,DARK,1.5f);line(c,60,y-2,68,y+5,DARK,1.5f);
        }
        circle(c,332,y,25,0xffe6d6ba,0);
        for(int i=0;i<2;i++){pen(DARK,2);c.drawArc(321,y-11,343,y+11,190,135,false,p);
            line(c,341,y-6,341,y-12,DARK,2);line(c,341,y-6,335,y-6,DARK,2);c.rotate(180,332,y);}
    }
    float step(){return mode<0?61:27;}
    void dial(Canvas c){
        float pivot=base+490;
        c.save();c.clipRect(0,base+50,390,shutter-40);
        for(int j=-36;j<=36;j++){
            int div=mode<0?10:4;
            int k=Math.round(pos)*div+j;
            float diff=k/(float)div-pos,dx=diff*step();
            if(Math.abs(dx)>195||mode>=0&&(k<low()*div||k>10*div))continue;
            c.save();c.rotate(dx*.134f,195,pivot);
            float fade=1-Math.abs(dx)/206;
            boolean major=k%div==0,selected=major&&Math.abs(diff)<.5;
            int col=selected?RED:Color.argb((int)(Math.sqrt(fade)*(major?255:174)),70,48,30);
            line(c,195,base+66,195,base+(major?85:k%5==0?79:73),col,major?2:1);
            if(major&&(mode<0||k/div%2==0||selected)){
                int n=k/div;
                String s=mode<0?String.format(Locale.US,"%02d",Math.floorMod(n,Film.names.length)+1):Integer.toString(n);
                if(mode<0||selected||Math.abs(diff)>1.1)label(c,s,195,base+100,selected?14:11,col,mono);
            }
            c.restore();
        }
        Path tri=new Path();tri.moveTo(190,base+52);tri.lineTo(200,base+52);tri.lineTo(195,base+60);tri.close();pen(RED,0);c.drawPath(tri,p);c.restore();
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
    private void frameMenu(){
        float dp=getResources().getDisplayMetrics().density;
        int pad=Math.round(14*dp);
        LinearLayout sheet=new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(pad/2,pad/2,pad/2,pad/2);
        int width=Math.min(getWidth()-2*pad,Math.round(266*dp));
        PopupWindow window=new PopupWindow(sheet,width,ViewGroup.LayoutParams.WRAP_CONTENT,true);
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(CREAM);bg.setCornerRadius(16*dp);
        window.setBackgroundDrawable(bg);window.setElevation(9*dp);window.setOutsideTouchable(true);
        TextView title=new TextView(a);
        title.setText("Print frame   ·   余白");title.setTypeface(print);
        title.setTextSize(17);title.setTextColor(DARK);title.setPadding(pad,pad/2,pad,pad/2);
        sheet.addView(title);
        String[] options={"No border","White border","White border + caption"};
        for(int i=0;i<options.length;i++){
            int choice=i;
            TextView item=new TextView(a);
            item.setText((choice==printStyle?"●   ":"○   ")+options[i]);
            item.setTextColor(choice==printStyle?RED:DARK);
            item.setTextSize(15);item.setGravity(Gravity.CENTER_VERTICAL);
            item.setMinHeight(Math.round(48*dp));item.setPadding(pad,0,pad,0);
            item.setOnClickListener(v->{
                printStyle=choice;
                a.prefs.edit().putInt("printStyle",choice).apply();
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                invalidate();window.dismiss();
            });
            sheet.addView(item);
        }
        int left=Math.round(getWidth()/2f+35*headerScale-width/2f);
        window.showAtLocation(this,Gravity.TOP|Gravity.LEFT,Math.max(pad,Math.min(left,getWidth()-width-pad)),Math.round(top*scale));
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
            if(e.getY()<headerStart)return true;
            x=195+(e.getX()-getWidth()*.5f)/headerScale;
            if(x<175)Updates.settings(a);else if(x>328&&a.flash){a.torch=!a.torch;a.cam.post(a::repeat);}
            else if(x>=187&&x<=265)frameMenu();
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
