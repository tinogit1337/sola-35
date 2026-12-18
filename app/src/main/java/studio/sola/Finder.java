package studio.sola;

import android.opengl.*;
import android.graphics.SurfaceTexture;
import android.content.Context;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;
import static android.opengl.GLES30.*;

final class Finder extends GLSurfaceView implements GLSurfaceView.Renderer {
    volatile Film film;
    volatile int rotation=90;
    volatile boolean mirror;
    volatile SurfaceTexture source;
    final Main owner;
    int program,id,w,h;
    final float[] st=new float[16], model=new float[16], matrix=new float[16];
    Finder(Main main,Film first){
        super(main);owner=main;film=first;
        setEGLContextClientVersion(3);setPreserveEGLContextOnPause(true);
        setRenderer(this);setRenderMode(RENDERMODE_WHEN_DIRTY);
    }
    public void onSurfaceCreated(GL10 gl,EGLConfig config){
        program=Film.program(true);
        id=Film.texture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES);
        SurfaceTexture s=new SurfaceTexture(id);
        s.setOnFrameAvailableListener(t->requestRender());
        source=s;post(owner::restart);
    }
    public void onSurfaceChanged(GL10 gl,int width,int height){w=width;h=height;glViewport(0,0,w,h);}
    public void onDrawFrame(GL10 gl){
        SurfaceTexture s=source;if(s==null)return;
        s.updateTexImage();s.getTransformMatrix(st);
        Matrix.setIdentityM(model,0);
        Matrix.translateM(model,0,.5f,.5f,0);
        // Camera2 may already supply the sensor rotation and mirror in the producer transform.
        boolean rotated=Math.abs(st[1])>Math.abs(st[0]);
        boolean reflected=st[0]*st[5]-st[1]*st[4]>0;
        if(!rotated)Matrix.rotateM(model,0,rotation,0,0,1);
        Matrix.scaleM(model,0,mirror!=reflected?-1:1,1,1);
        Matrix.translateM(model,0,-.5f,-.5f,0);
        Matrix.multiplyMM(matrix,0,st,0,model,0);
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,id);
        film.draw(program,matrix,w,h);
    }
}
