package studio.sola;

import android.graphics.*;
import android.hardware.camera2.CaptureResult;
import android.media.ExifInterface;
import java.util.Locale;

/** Render outside the developed image so that white stays neutral and the shot stays intact. */
final class PrintFrame {
    static final int OFF=0, WHITE=1, CAPTION=2;
    private static final String[] FILMS_JA={
        "コダック ゴールド V2","プロビア","ベルビア","アスティア","クラシッククローム",
        "クラシックネガ","ノスタルジックネガ","リアラエース","プロネガ ハイ","プロネガ スタンダード","エテルナ"
    };

    static Bitmap render(Bitmap image, int style, int film, ExifInterface ex, CaptureResult result){
        int orientation=ex.getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
        int w=image.getWidth(),h=image.getHeight();
        boolean swap=orientation>=5 && orientation<=8;
        int width=swap?h:w,height=swap?w:h;
        float unit=Math.min(w,h)/1000f;
        int margin=Math.round(34*unit);
        int footer=style==CAPTION ? Math.round(96*unit) : margin;
        Bitmap print=Bitmap.createBitmap(width+2*margin,height+margin+footer,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(print);
        canvas.drawColor(Color.WHITE);
        // Map the original JPEG directly into upright print space, including flipped EXIF variants.
        Matrix transform=new Matrix();
        switch(orientation){
            case 2: transform.setScale(-1,1); break;
            case 3: transform.setRotate(180); break;
            case 4: transform.setScale(1,-1); break;
            case 5: transform.setRotate(90);transform.postScale(-1,1); break;
            case 6: transform.setRotate(90); break;
            case 7: transform.setRotate(90);transform.postScale(1,-1); break;
            case 8: transform.setRotate(270); break;
        }
        RectF bounds=new RectF(0,0,w,h);
        transform.mapRect(bounds);
        transform.postTranslate(margin-bounds.left,margin-bounds.top);
        canvas.drawBitmap(image,transform,null);
        if(style==CAPTION){
            canvas.translate(margin,margin+height);
            canvas.scale(unit,unit);
            caption(canvas,width/unit,film,ex,result);
        }
        return print;
    }

    private static void caption(Canvas c,float width,int film,ExifInterface ex,CaptureResult result){
        Float lens=result==null?null:result.get(CaptureResult.LENS_APERTURE);
        Long duration=result==null?null:result.get(CaptureResult.SENSOR_EXPOSURE_TIME);
        Integer sensitivity=result==null?null:result.get(CaptureResult.SENSOR_SENSITIVITY);
        double aperture=ex.getAttributeDouble(ExifInterface.TAG_F_NUMBER,0);
        if(aperture<=0 && lens!=null)aperture=lens;
        double seconds=duration!=null && duration>0 ? duration/1e9 : ex.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME,0);
        int iso=ex.getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS,0);
        if(iso<=0 && sensitivity!=null)iso=sensitivity;
        String f=aperture>0?String.format(Locale.US,"f/%.1f",aperture):"—";
        String speed=seconds<=0?"—":seconds<=.25?"1/"+Math.round(1/seconds)+" s":
            String.format(Locale.US,"%.2f",seconds).replaceAll("0+$","").replaceAll("[.]$","")+" s";
        String sensitivityText=iso>0?"ISO "+iso:"—";

        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setColor(0xffc44730);
        c.drawCircle(13,40,12,p);
        p.setStrokeWidth(2.6f);p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(4,59,22,59,p);c.drawLine(10,65,16,65,p);
        int ink=0xff252423,muted=0xff6a6865;
        Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
        text(c,p,Film.names[film],42,41,27,370,ink,Typeface.SERIF);
        text(c,p,FILMS_JA[film],42,66,16,370,muted,Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.RIGHT);
        String[] values={f,speed,sensitivityText};
        String[] labels={"Aperture  絞り","Shutter  シャッター速度","ISO  感度"};
        float[] right={width-366,width-136,width};
        float[] room={160,210,120};
        for(int i=0;i<3;i++){
            text(c,p,values[i],right[i],41,23,room[i],ink,medium);
            text(c,p,labels[i],right[i],66,15,room[i],muted,Typeface.DEFAULT);
        }
    }

    private static void text(Canvas c,Paint p,String value,float x,float y,float size,float maxWidth,int color,Typeface font){
        p.setColor(color);p.setTypeface(font);p.setTextSize(size);
        float measured=p.measureText(value);
        if(measured>maxWidth)p.setTextSize(size*maxWidth/measured);
        c.drawText(value,x,y,p);
    }
}
