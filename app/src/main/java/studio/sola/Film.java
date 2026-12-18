package studio.sola;

import android.graphics.*;
import android.opengl.*;
import static android.opengl.GLES30.*;
import static android.opengl.EGL14.*;
import java.nio.ByteBuffer;
import java.util.Arrays;

final class Film {
    static final String[] names={"Kodak Gold V2","Provia","Velvia","Astia","Classic Chrome","Classic Neg.","Nostalgic Neg.","Reala Ace","Pro Neg. Hi","Pro Neg. Std","Eterna"};
    static final String[] controls={"Exposure","Warmth","Tint","Color","Contrast","Shadows","Highlights","Grain","Strength"};
    static final int[] defaults={0,0,0,0,0,0,0,0,10};
    // saturation, contrast, toe lift, shoulder, warm highlights, cool shadows, foliage shift, grain
    static final float[][] stocks={
        {.82f,1.05f,.052f,.085f,.078f,.027f,.18f,.064f},
        {1.04f,1.04f,.008f,.018f,.006f,.009f,0,.009f},
        {1.36f,1.19f,0,.03f,.012f,.026f,-.08f,.013f},
        {1.13f,.96f,.018f,.045f,.022f,.005f,.035f,.011f},
        {.77f,1.16f,.028f,.055f,.018f,.045f,.10f,.022f},
        {.91f,1.26f,.04f,.055f,.046f,.084f,-.16f,.038f},
        {1.02f,1.09f,.055f,.064f,.098f,.034f,.12f,.032f},
        {.99f,1.14f,.01f,.018f,.008f,.016f,-.022f,.008f},
        {.94f,1.13f,.012f,.026f,.022f,.009f,.018f,.014f},
        {.88f,.94f,.023f,.038f,.014f,.004f,.02f,.01f},
        {.68f,.89f,.06f,.088f,.024f,.041f,-.04f,.016f}
    };
    final int index;
    final int[] values;
    Film(int i,int[] v){index=i; values=v.clone();}
    static int compile(int type,String code){
        int id=glCreateShader(type);
        glShaderSource(id,code); glCompileShader(id);
        int[] ok=new int[1];glGetShaderiv(id,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetShaderInfoLog(id));
        return id;
    }
    static int program(boolean live){
        String vertex="#version 300 es\nuniform mat4 transform; out vec2 uv; void main(){"+
            "vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);uv=(transform*vec4(p,0.,1.)).xy;gl_Position=vec4(p*2.-1.,0.,1.);}";
        String fragment="#version 300 es\n"+(live?"#extension GL_OES_EGL_image_external_essl3 : require\n":"")+
            "precision highp float; uniform highp "+(live?"samplerExternalOES":"sampler2D")+" photo;"+
            "in vec2 uv;out vec4 result;uniform vec4 a,b,c,d;uniform vec3 extra;uniform vec2 pixel;"+
            "float noiseAt(vec2 p){return fract(52.982*fract(dot(p,vec2(.06711056,.00583715))));}"+
            "void main(){vec3 src=texture(photo,uv).rgb;vec3 x=src;"+
            "if(extra.y>0.){vec2 k=pixel*1.6;vec3 blur=(texture(photo,uv+k).rgb+texture(photo,uv-k).rgb+"+
            "texture(photo,uv+vec2(k.x,-k.y)).rgb+texture(photo,uv+vec2(-k.x,k.y)).rgb)*.25;x=mix(x,blur,.19);}"+
            "vec3 weights=vec3(.2126,.7152,.0722);float y=dot(x,weights);"+
            "float green=max(0.,x.g-max(x.r,x.b));float blue=max(0.,x.b-max(x.r,x.g));"+
            "x+=vec3(green,-green*.27,blue*-.44)*b.z;"+
            "x=mix(vec3(y),x,a.x);x=(x-.45)*a.y+.45;"+
            "x+=vec3(1.,.34,-.81)*b.x*smoothstep(.04,.81,y)*(1.-.7*smoothstep(.8,1.,y));"+
            "x+=vec3(-.72,.38,.77)*b.y*(1.-smoothstep(.06,.68,y));"+
            "x+=a.z*pow(1.-y,2.)-a.w*y*y;"+
            "if(extra.y>0.){x+=vec3(.033,.011,.008);x-=.052*max(max(src.r,src.g),src.b)*length(src-y);}"+
            "x=mix(src,x,extra.x);x*=exp2(c.x);x+=vec3(c.y+c.z*.45,-c.z,-c.y+c.z*.45);"+
            "x=mix(vec3(dot(x,weights)),x,1.+c.w);x=(x-.45)*(1.+d.x)+.45;"+
            "x+=d.y*(1.-y)*(1.-y)+d.z*y*y;"+
            "vec2 p=floor(gl_FragCoord.xy/extra.z);float n=noiseAt(p)+noiseAt(p.yx+31.)-1.;"+
            "x+=n*max(0.,b.w*extra.x+d.w)*(.45+2.2*y*(1.-y));result=vec4(clamp(x,0.,1.),1.);}";
        int prog=glCreateProgram();
        int vs=compile(GL_VERTEX_SHADER,vertex),fs=compile(GL_FRAGMENT_SHADER,fragment);
        glAttachShader(prog,vs);glAttachShader(prog,fs);glLinkProgram(prog);
        glDeleteShader(vs);glDeleteShader(fs);
        int[] ok=new int[1];glGetProgramiv(prog,GL_LINK_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetProgramInfoLog(prog));
        return prog;
    }
    static int texture(int target){
        int[] ids=new int[1];glGenTextures(1,ids,0);glBindTexture(target,ids[0]);
        glTexParameteri(target,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(target,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(target,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(target,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        return ids[0];
    }
    void draw(int prog,float[] matrix,int w,int h){
        glUseProgram(prog);int[] v=values;
        glUniformMatrix4fv(glGetUniformLocation(prog,"transform"),1,false,matrix,0);
        glUniform4fv(glGetUniformLocation(prog,"a"),1,stocks[index],0);
        glUniform4fv(glGetUniformLocation(prog,"b"),1,stocks[index],4);
        glUniform4f(glGetUniformLocation(prog,"c"),v[0]*.1f,v[1]*.012f,v[2]*.009f,v[3]*.075f);
        glUniform4f(glGetUniformLocation(prog,"d"),v[4]*.045f,v[5]*.023f,v[6]*.023f,v[7]*.009f);
        glUniform3f(glGetUniformLocation(prog,"extra"),v[8]*.1f,index==0?1:0,Math.max(1,Math.max(w,h)/(index==0?1700:3100)));
        glUniform2f(glGetUniformLocation(prog,"pixel"),1f/w,1f/h);
        glDrawArrays(GL_TRIANGLES,0,3);
    }
    // A separate EGL context lets a still finish even when the preview pauses.
    void develop(Bitmap bmp){
        EGLDisplay display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        eglInitialize(display,null,0,null,0);
        EGLConfig[] configs=new EGLConfig[1];
        eglChooseConfig(display,new int[]{EGL_RENDERABLE_TYPE,64,EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_NONE},0,configs,0,1,new int[1],0);
        EGLContext ctx=eglCreateContext(display,configs[0],EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},0);
        EGLSurface surface=eglCreatePbufferSurface(display,configs[0],new int[]{EGL_WIDTH,1,EGL_HEIGHT,1,EGL_NONE},0);
        try{
            if(!eglMakeCurrent(display,surface,surface,ctx))throw new IllegalStateException("EGL");
            int w=bmp.getWidth(),h=bmp.getHeight();
            int input=texture(GL_TEXTURE_2D);GLUtils.texImage2D(GL_TEXTURE_2D,0,bmp,0);
            int output=texture(GL_TEXTURE_2D);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,null);
            int[] fb=new int[1];glGenFramebuffers(1,fb,0);glBindFramebuffer(GL_FRAMEBUFFER,fb[0]);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,output,0);
            glBindTexture(GL_TEXTURE_2D,input);
            glViewport(0,0,w,h);float[] m=new float[16];android.opengl.Matrix.setIdentityM(m,0);
            draw(program(false),m,w,h);
            ByteBuffer buf=ByteBuffer.allocateDirect(w*h*4);
            glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,buf);
            if(glGetError()!=0) throw new IllegalStateException("GPU readback");
            bmp.copyPixelsFromBuffer(buf);
        }finally{
            eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
            eglDestroySurface(display,surface);eglDestroyContext(display,ctx);eglTerminate(display);eglReleaseThread();
        }
    }
}
