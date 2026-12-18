package studio.sola;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.security.keystore.*;
import android.text.InputType;
import android.util.Base64;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.security.*;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

// All private release traffic goes to the one Sola repository. No image data is read.
public final class Updates {
    private static final String API="https://api.github.com/repos/tinogit1337/sola-35/releases/";
    private static final String ALIAS="sola-release-access";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final int JOB=351;
    private static volatile Main foreground;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("updates",0);}
    private static SecretKey key() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias(ALIAS))return (SecretKey)store.getKey(ALIAS,null);
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    private static void remember(Context c,String token)throws Exception{
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");aes.init(Cipher.ENCRYPT_MODE,key());
        String iv=Base64.encodeToString(aes.getIV(),Base64.NO_WRAP);
        String data=Base64.encodeToString(aes.doFinal(token.getBytes("UTF-8")),Base64.NO_WRAP);
        prefs(c).edit().putString("iv",iv).putString("access",data).apply();
    }
    private static String token(Context c)throws Exception{
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(prefs(c).getString("iv",""),0)));
        return new String(aes.doFinal(Base64.decode(prefs(c).getString("access",""),0)),"UTF-8");
    }
    private static boolean allowed(Context c){return c.getPackageManager().canRequestPackageInstalls();}
    private static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(js.getPendingJob(JOB)==null)js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Poll.class))
            .setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6*3600000L).build());
    }
    static void resume(Main a){
        foreground=a;
        if(!prefs(a).contains("access"))return;
        schedule(a);
        if(allowed(a) && System.currentTimeMillis()-prefs(a).getLong("last",0)>600000L)
            worker.execute(()->check(a.getApplicationContext(),false,null));
    }
    static void pause(Main a){if(foreground==a)foreground=null;}
    public static class Poll extends JobService {
        public boolean onStartJob(JobParameters p){
            worker.execute(()->{try{if(foreground==null&&allowed(this)&&prefs(this).contains("access"))check(this,false,null);}
                finally{jobFinished(p,false);}});return true;
        }
        public boolean onStopJob(JobParameters p){return false;}
    }
    static void settings(Main a){
        boolean linked=prefs(a).contains("access");
        String status=prefs(a).getString("status","Waiting for the first check.");
        int pad=Math.round(22*a.getResources().getDisplayMetrics().density);
        TextView heading=new TextView(a);
        heading.setPadding(pad,pad,pad,pad/3);
        heading.setTypeface(android.graphics.Typeface.SERIF);
        heading.setTextColor(Panel.DARK);heading.setTextSize(23);
        heading.setText("Sola 35   ·   更新");
        AlertDialog.Builder b=new AlertDialog.Builder(a,android.R.style.Theme_Material_Light_Dialog_Alert).setCustomTitle(heading)
            .setMessage(linked?"Private GitHub updates\n"+status+"\n\n"+(allowed(a)?"Automatic checks are on.":"Allow Sola to install its own updates."):
                "Use a fine-grained GitHub token to receive private updates. Select only sola-35 and give Contents read-only access.\n\nPaste the token below. Your photos stay on this device.");
        if(linked){
            b.setPositiveButton(allowed(a)?"Check now":"Allow updates",(d,i)->{
                if(!allowed(a))permission(a);else worker.execute(()->check(a.getApplicationContext(),true,null));
            }).setNeutralButton("Disconnect",(d,i)->{
                a.getSystemService(JobScheduler.class).cancel(JOB);
                prefs(a).edit().clear().apply();
                worker.execute(()->{try{KeyStore k=KeyStore.getInstance("AndroidKeyStore");k.load(null);k.deleteEntry(ALIAS);}catch(Exception ignored){}});
            });
        }else{
            EditText input=new EditText(b.getContext());input.setSingleLine(true);input.setHint("github_pat_…");
            input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
            input.setTextColor(Panel.DARK);input.setHintTextColor(Panel.GREY);
            input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Panel.RED));
            FrameLayout panel=new FrameLayout(a);panel.setPadding(pad,0,pad,0);panel.addView(input);
            b.setView(panel).setNeutralButton("Get token",(d,i)->{
                try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/settings/personal-access-tokens/new?name=Sola+35&target_name=tinogit1337&contents=read")));}
                catch(ActivityNotFoundException e){a.message("Open GitHub developer settings in a browser.");}
            }).setPositiveButton("Connect",(d,i)->{
                String t=input.getText().toString().trim();input.setText("");
                if(!t.startsWith("github_pat_")){a.message("Use a fine-grained GitHub token");return;}
                worker.execute(()->check(a.getApplicationContext(),true,t));
            });
        }
        AlertDialog dialog=b.setNegativeButton("Close",null).create();
        android.graphics.drawable.GradientDrawable sheet=new android.graphics.drawable.GradientDrawable();
        sheet.setColor(Panel.CREAM);sheet.setCornerRadius(pad*.8f);
        dialog.getWindow().setBackgroundDrawable(sheet);
        if(!linked)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        TextView message=dialog.findViewById(android.R.id.message);
        if(message!=null){message.setTextColor(Panel.DARK);message.setTextSize(15);}
        for(int id:new int[]{-1,-2,-3}){
            Button button=dialog.getButton(id);
            if(button!=null){button.setTextColor(Panel.RED);button.setAllCaps(false);}
        }
    }
    private static void permission(Main a){
        try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}
        catch(ActivityNotFoundException e){a.message("Check Install unknown apps in Settings");}
    }
    private static void status(Context c,String s,boolean show){
        prefs(c).edit().putString("status",s).apply();
        Main a=foreground;if(show&&a!=null)a.message(s);
    }
    private static byte[] fetch(String path,String auth,boolean apk)throws Exception{
        URL url=new URL(API+path);
        for(int hops=0;hops<4;hops++){
            HttpURLConnection h=(HttpURLConnection)url.openConnection();
            h.setConnectTimeout(12000);h.setReadTimeout(20000);h.setInstanceFollowRedirects(false);
            h.setRequestProperty("User-Agent","Sola35-Android");
            h.setRequestProperty("Accept",apk?"application/octet-stream":"application/vnd.github+json");
            if(hops==0)h.setRequestProperty("Authorization","Bearer "+auth);
            try{
                int code=h.getResponseCode();
                if(apk&&(code==302||code==307||code==303)){
                    url=new URL(h.getHeaderField("Location"));
                    if(!url.getProtocol().equals("https")||!url.getHost().endsWith(".githubusercontent.com"))throw new IOException();
                    continue;
                }
                if(code==401||code==403||code==404)throw new SecurityException();
                if(code!=200)throw new IOException();
                try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[16384];int n;
                    while((n=in.read(buf))!=-1){
                        if(out.size()+n>(apk?16000000:1000000))throw new IOException();
                        out.write(buf,0,n);
                    }
                    return out.toByteArray();
                }
            }finally{h.disconnect();}
        }
        throw new IOException();
    }
    private static void check(Context c,boolean manual,String fresh){
        File file=new File(c.getCacheDir(),"candidate.apk");
        try{
            String auth=fresh==null?token(c):fresh;
            JSONObject r=new JSONObject(new String(fetch("latest",auth,false),"UTF-8"));
            String tag=r.getString("tag_name");
            if(!tag.matches("build-[0-9]+"))throw new IOException();
            long version=Long.parseLong(tag.substring(6));
            if(fresh!=null){
                remember(c,fresh);schedule(c);
                if(!allowed(c)){
                    status(c,"Connected. Allow installation to enable updates.",true);
                    Main a=foreground;if(a!=null)a.runOnUiThread(()->{if(foreground==a)permission(a);});
                    return;
                }
            }
            PackageManager pm=c.getPackageManager();
            PackageInfo own=pm.getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
            prefs(c).edit().putLong("last",System.currentTimeMillis()).apply();
            if(version<=own.getLongVersionCode()){status(c,"Up to date · "+own.versionName,manual);return;}
            JSONArray assets=r.getJSONArray("assets");long id=0;
            for(int i=0;i<assets.length();i++){
                JSONObject asset=assets.getJSONObject(i);
                if(asset.getString("name").equals("Sola35.apk"))id=asset.getLong("id");
            }
            if(id<=0)throw new IOException();
            byte[] apk=fetch("assets/"+id,auth,true);
            try(FileOutputStream out=new FileOutputStream(file)){out.write(apk);}
            PackageInfo next=pm.getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
            if(next==null||!next.packageName.equals(own.packageName)||next.getLongVersionCode()!=version||
                next.signingInfo==null||!java.util.Arrays.equals(own.signingInfo.getApkContentsSigners(),next.signingInfo.getApkContentsSigners())){
                status(c,"Update rejected. App identity or version mismatch.",true);return;
            }
            if(!prefs(c).contains("access")||!allowed(c))return;
            Main a=foreground;
            if(a!=null&&(a.busy||(!manual&&android.os.SystemClock.elapsedRealtime()-a.opened>5000))){
                status(c,"Update ready. Tap Check now between shots.",true);return;
            }
            PackageInstaller pi=pm.getPackageInstaller();
            PackageInstaller.SessionParams sp=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            sp.setAppPackageName(own.packageName);
            if(Build.VERSION.SDK_INT>=31)sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            int sid=pi.createSession(sp);
            try(PackageInstaller.Session session=pi.openSession(sid)){
                try(OutputStream out=session.openWrite("base.apk",0,apk.length)){out.write(apk);session.fsync(out);}
                PendingIntent receipt=PendingIntent.getBroadcast(c,sid,new Intent(c,Result.class),PendingIntent.FLAG_UPDATE_CURRENT|
                    (Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
                status(c,"Installing "+next.versionName,true);
                session.commit(receipt.getIntentSender());
            }catch(Exception e){pi.abandonSession(sid);throw e;}
        }catch(SecurityException e){status(c,"Check GitHub access and the latest private release.",true);}
        catch(Exception e){status(c,"Update check unavailable. Try again later.",manual);}
        finally{file.delete();}
    }
    public static class Result extends BroadcastReceiver {
        public void onReceive(Context c,Intent intent){
            int result=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,-1);
            if(result==PackageInstaller.STATUS_PENDING_USER_ACTION){
                Intent confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT);
                Main a=foreground;
                if(a!=null&&confirm!=null&&!a.busy){a.startActivity(confirm);return;}
                int id=intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1);
                if(id>=0)try{c.getPackageManager().getPackageInstaller().abandonSession(id);}catch(Exception ignored){}
                prefs(c).edit().remove("last").apply();
                status(c,"Open Sola to approve the update.",false);
            }else status(c,result==PackageInstaller.STATUS_SUCCESS?"Update installed.":"Update paused. Tap Check now to retry.",true);
        }
    }
}
