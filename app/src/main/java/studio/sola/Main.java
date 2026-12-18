package studio.sola;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import static android.hardware.camera2.CaptureRequest.*;

public final class Main extends Activity {
    Finder finder;
    Shutter shutter;
    Panel ui;
    SharedPreferences prefs;
    boolean active,front,torch;
    volatile boolean busy;
    volatile long opened;
    volatile float zoom=1,min=1,max=1;
    volatile int angle;
    volatile boolean flash;
    OrientationEventListener orientation;
    final HandlerThread cameraThread=new HandlerThread("Camera");
    Handler cam;
    final ExecutorService lab=Executors.newSingleThreadExecutor();
    CameraDevice device;
    CameraCaptureSession session;
    CaptureRequest.Builder request;
    CameraCharacteristics info;
    ImageReader reader;
    Surface preview;
    int generation;
    Uri last;
    Bitmap thumb;
    void message(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_SHORT).show());}
    protected void onCreate(Bundle b){
        super.onCreate(b);
        shutter=new Shutter(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        cameraThread.start();cam=new Handler(cameraThread.getLooper());
        prefs=getSharedPreferences("roll",MODE_PRIVATE);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xfff3e7d0);
        ui=new Panel(this);
        finder=new Finder(this,ui.current());
        root.addView(finder,new FrameLayout.LayoutParams(1,1));root.addView(ui);
        setContentView(root);
        orientation=new OrientationEventListener(this){
            public void onOrientationChanged(int o){if(o>=0)angle=((o+45)/90*90)%360;}
        };
        String uri=prefs.getString("last",null);
        if(uri!=null){last=Uri.parse(uri);thumbnail(last);}
        if(!granted())requestPermissions(new String[]{"android.permission.CAMERA"},1);
    }
    boolean granted(){return checkSelfPermission("android.permission.CAMERA")==0;}
    public void onRequestPermissionsResult(int code,String[] p,int[] r){
        super.onRequestPermissionsResult(code,p,r);if(granted())restart();else ui.invalidate();
    }
    protected void onResume(){super.onResume();active=true;opened=SystemClock.elapsedRealtime();finder.onResume();orientation.enable();restart();Updates.resume(this);}
    protected void onPause(){active=false;Updates.pause(this);orientation.disable();cam.post(this::close);finder.onPause();super.onPause();}
    protected void onDestroy(){shutter.release();cameraThread.quitSafely();lab.shutdown();super.onDestroy();}
    void close(){
        generation++;
        if(session!=null)session.close();session=null;
        if(device!=null)device.close();device=null;
        if(reader!=null)reader.close();reader=null;
        if(preview!=null)preview.release();preview=null;request=null;
    }
    void restart(){
        if(!active||!granted()||finder.source==null)return;
        boolean selfie=front;SurfaceTexture tex=finder.source;
        cam.post(()->open(selfie,tex));
    }
    Size size(Size[] sizes,int limit){
        return Arrays.stream(sizes).filter(s->s.getWidth()*(long)s.getHeight()<=limit)
          .max(Comparator.comparingLong(s->(Math.abs(s.getWidth()/(float)s.getHeight()-4f/3)<.02?100000000L:0L)+s.getWidth()*s.getHeight())).orElse(sizes[0]);
    }
    @SuppressWarnings("MissingPermission")
    void open(boolean selfie,SurfaceTexture tex){
        close();int token=generation;
        try{
            CameraManager mgr=getSystemService(CameraManager.class);
            String key=null;
            for(String id:mgr.getCameraIdList()){
                info=mgr.getCameraCharacteristics(id);
                if(info.get(CameraCharacteristics.LENS_FACING)==(selfie?0:1)){key=id;break;}
            }
            if(key==null){message("Camera unavailable");return;}
            StreamConfigurationMap map=info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size live=size(map.getOutputSizes(SurfaceTexture.class),2100000);
            Size shot=size(map.getOutputSizes(ImageFormat.JPEG),13500000);
            finder.rotation=info.get(CameraCharacteristics.SENSOR_ORIENTATION);finder.mirror=selfie;
            flash=Boolean.TRUE.equals(info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
            Range<Float> range=Build.VERSION.SDK_INT>=30?info.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE):null;
            min=range==null?1:range.getLower();max=range==null?1:Math.min(10,range.getUpper());
            zoom=Math.max(min,Math.min(max,zoom));ui.postInvalidate();
            tex.setDefaultBufferSize(live.getWidth(),live.getHeight());preview=new Surface(tex);
            reader=ImageReader.newInstance(shot.getWidth(),shot.getHeight(),ImageFormat.JPEG,2);
            mgr.openCamera(key,new CameraDevice.StateCallback(){
                public void onOpened(CameraDevice d){
                    if(token!=generation){d.close();return;}
                    device=d;
                    try{
                        request=d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        request.addTarget(preview);
                        d.createCaptureSession(Arrays.asList(preview,reader.getSurface()),new CameraCaptureSession.StateCallback(){
                            public void onConfigured(CameraCaptureSession s){if(token==generation){session=s;repeat();}else s.close();}
                            public void onConfigureFailed(CameraCaptureSession s){if(token==generation)message("Cannot start viewfinder");}
                        },cam);
                    }catch(Exception e){failure(e);}
                }
                public void onDisconnected(CameraDevice d){d.close();if(token==generation)close();}
                public void onError(CameraDevice d,int e){d.close();if(token==generation){close();message("Camera busy. Reopen Sola to retry.");}}
            },cam);
        }catch(Exception e){failure(e);}
    }
    void failure(Exception e){Log.e("Sola","Camera",e);message("Camera error · "+e.getMessage());}
    void configure(CaptureRequest.Builder b){
        if(Build.VERSION.SDK_INT>=30 && info.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)!=null)b.set(CONTROL_ZOOM_RATIO,zoom);
        if(flash)b.set(FLASH_MODE,torch?FLASH_MODE_TORCH:FLASH_MODE_OFF);
        b.set(CONTROL_AF_MODE,CONTROL_AF_MODE_CONTINUOUS_PICTURE);
    }
    void repeat(){
        if(session==null)return;
        try{configure(request);session.setRepeatingRequest(request.build(),null,cam);}
        catch(Exception e){failure(e);}
    }
    void focus(float x,float y){
        cam.post(()->{
            if(session==null||info.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF)==0)return;
            Rect r=info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
            float u=finder.mirror?1-x:x;
            float a=finder.rotation==90?y:1-y,b=finder.rotation==90?1-u:u;
            int k=r.width()/16;
            int px=Math.max(r.left+k,Math.min(r.right-k,r.left+(int)(r.width()*a)));
            int py=Math.max(r.top+k,Math.min(r.bottom-k,r.top+(int)(r.height()*b)));
            MeteringRectangle[] area={new MeteringRectangle(px-k,py-k,k*2,k*2,999)};
            try{
                request.set(CONTROL_AF_REGIONS,area);
                if(info.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE)>0)request.set(CONTROL_AE_REGIONS,area);
                request.set(CONTROL_AF_MODE,CONTROL_AF_MODE_AUTO);
                request.set(CONTROL_AF_TRIGGER,CONTROL_AF_TRIGGER_START);
                session.capture(request.build(),null,cam);
                request.set(CONTROL_AF_TRIGGER,CONTROL_AF_TRIGGER_IDLE);
                session.setRepeatingRequest(request.build(),null,cam);
                int token=generation;cam.postDelayed(()->{if(generation==token)repeat();},2400);
            }catch(Exception e){failure(e);}
        });
    }
    int sequence;
    void shoot(){
        if(!granted()){startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));return;}
        if(busy||!active)return;
        final int printStyle=ui.printStyle;
        CompletableFuture<TotalCaptureResult> metadata=new CompletableFuture<>();
        busy=true;int number=++sequence;Film film=finder.film;ui.invalidate();
        ui.postDelayed(()->{if(busy&&sequence==number){busy=false;ui.invalidate();message("Capture timed out");}},15000);
        cam.post(()->{
            try{
                if(session==null)throw new IOException("Camera is starting");
                CaptureRequest.Builder shot=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                configure(shot);shot.addTarget(reader.getSurface());
                shot.set(JPEG_ORIENTATION,(finder.rotation+(finder.mirror?-angle:angle)+360)%360);
                shot.set(JPEG_QUALITY,(byte)97);
                reader.setOnImageAvailableListener(r->{
                    try(Image image=r.acquireNextImage()){
                        if(image==null)return;
                        java.nio.ByteBuffer buf=image.getPlanes()[0].getBuffer();
                        byte[] bytes=new byte[buf.remaining()];buf.get(bytes);
                        lab.execute(()->save(bytes,film,number,printStyle,metadata));
                    }catch(Exception e){finishShot(number,e);}
                },cam);
                session.capture(shot.build(),new CameraCaptureSession.CaptureCallback(){
                    public void onCaptureStarted(CameraCaptureSession s,CaptureRequest req,long timestamp,long frame){
                        runOnUiThread(()->{
                            if(active && sequence==number){
                                ui.blink();
                                shutter.play(ui);
                            }
                        });
                    }
                    public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest req,TotalCaptureResult result){
                        metadata.complete(result);
                    }
                    public void onCaptureFailed(CameraCaptureSession s,CaptureRequest req,CaptureFailure f){finishShot(number,new IOException("Capture failed"));}
                },cam);
            }catch(Exception e){finishShot(number,e);}
        });
    }
    void finishShot(int n,Exception error){
        runOnUiThread(()->{if(sequence==n){busy=false;ui.invalidate();}if(error!=null)failure(error);});
    }
    void save(byte[] bytes,Film film,int number,int printStyle,CompletableFuture<TotalCaptureResult> metadata){
        ContentResolver cr=getContentResolver();Uri uri=null;
        try{
            ExifInterface src=new ExifInterface(new ByteArrayInputStream(bytes));
            BitmapFactory.Options options=new BitmapFactory.Options();options.inMutable=true;
            options.inPreferredColorSpace=ColorSpace.get(ColorSpace.Named.SRGB);
            Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
            film.develop(bmp);
            if(printStyle!=PrintFrame.OFF){
                TotalCaptureResult result=null;
                if(printStyle==PrintFrame.CAPTION){
                    try{result=metadata.get(500,TimeUnit.MILLISECONDS);}
                    catch(TimeoutException ignored){} // The JPEG still supplies EXIF on delayed devices.
                }
                Bitmap original=bmp;
                try{bmp=PrintFrame.render(original,printStyle,film.index,src,result);}
                finally{original.recycle();}
            }
            ContentValues v=new ContentValues();
            v.put("_display_name","SOLA_"+System.currentTimeMillis()+"_"+Film.names[film.index].replace(" ","_")+".jpg");
            v.put("mime_type","image/jpeg");v.put("relative_path","DCIM/Camera");v.put("is_pending",1);
            uri=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);
            if(uri==null)throw new IOException("Storage unavailable");
            try(OutputStream stream=cr.openOutputStream(uri)){
                if(!bmp.compress(Bitmap.CompressFormat.JPEG,96,stream))throw new IOException("JPEG failed");
            }finally{bmp.recycle();}
            try(ParcelFileDescriptor file=cr.openFileDescriptor(uri,"rw")){
                ExifInterface ex=new ExifInterface(file.getFileDescriptor());
                for(String tag:new String[]{"Orientation","Make","Model","DateTime","DateTimeOriginal","FocalLength","ExposureTime","FNumber",ExifInterface.TAG_ISO_SPEED_RATINGS}){
                    String val=src.getAttribute(tag);if(val!=null)ex.setAttribute(tag,val);
                }
                if(printStyle!=PrintFrame.OFF)ex.setAttribute(ExifInterface.TAG_ORIENTATION,"1");
                ex.setAttribute("Software","Sola 35 / "+Film.names[film.index]);ex.saveAttributes();
            }
            v.clear();v.put("is_pending",0);
            if(cr.update(uri,v,null,null)<1)throw new IOException("Publishing failed");
            Uri saved=uri;uri=null;
            prefs.edit().putString("last",saved.toString()).apply();
            runOnUiThread(()->{last=saved;thumbnail(saved);});
            finishShot(number,null);
        }catch(Exception e){if(uri!=null)cr.delete(uri,null,null);finishShot(number,e);}
    }
    void thumbnail(Uri uri){
        if(lab.isShutdown())return;
        lab.execute(()->{try{
            Bitmap b=getContentResolver().loadThumbnail(uri,new Size(180,180),null);
            runOnUiThread(()->{thumb=b;ui.invalidate();});
        }catch(Exception ignored){}});
    }
    void gallery(){
        try{
            Intent i=last==null?new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY):
                new Intent(Intent.ACTION_VIEW).setDataAndType(last,"image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        }catch(Exception e){message("Find your photos in DCIM/Camera");}
    }
    public boolean onKeyDown(int key,KeyEvent e){
        if(key==24||key==25){if(e.getRepeatCount()==0)shoot();return true;}return super.onKeyDown(key,e);
    }
}
