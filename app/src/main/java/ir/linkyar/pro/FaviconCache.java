package ir.linkyar.pro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/**
 * Local, bounded favicon cache. Only HTTPS site origins are contacted, never the saved path,
 * query, passwords or Chrome cookies. No search engine, proxy, analytics or third-party icon API.
 */
final class FaviconCache {
    private static final long POSITIVE_TTL=14L*24*60*60*1000, NEGATIVE_TTL=45L*60*1000;
    private static final int MAX_IMAGE=384*1024,MAX_HTML=96*1024,ICON_SIZE=128,MAX_FILES=384;
    private final Context app;
    private final File cacheDir;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor workers=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(28),new ThreadPoolExecutor.AbortPolicy());
    private final LruCache<String,Bitmap> memory=new LruCache<String,Bitmap>(4*1024*1024){
        @Override protected int sizeOf(String key,Bitmap bmp){return bmp.getByteCount();}
    };
    private final LinkedHashMap<String,Long> failures=new LinkedHashMap<>();
    private final HashMap<String,ArrayList<Target>> pending=new HashMap<>();
    private volatile boolean closed=false,enabled=true,active=true;
    private static final Pattern LINK_TAG=Pattern.compile("(?is)<link\\b[^>]{0,1600}>");
    private static final Pattern ATTRIBUTE=Pattern.compile("(?i)([a-z][a-z0-9_:-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))");
    private static final class Target {
        final WeakReference<ImageView> icon;final WeakReference<TextView> initials;
        Target(ImageView i,TextView t){icon=new WeakReference<>(i);initials=new WeakReference<>(t);}
    }
    FaviconCache(Context c,boolean enabled){
        app=c.getApplicationContext();this.enabled=enabled;cacheDir=new File(app.getCacheDir(),"site_icons_v3");cacheDir.mkdirs();workers.allowCoreThreadTimeOut(true);
    }
    void setEnabled(boolean v){enabled=v;}
    void setActive(boolean v){active=v;}
    boolean enabled(){return enabled;}
    Bitmap getCached(String url){String key=originKey(url);return key==null?null:memory.get(key);}
    void bind(String savedUrl,ImageView icon,TextView initial){
        icon.setImageDrawable(null);icon.setVisibility(View.GONE);initial.setVisibility(View.VISIBLE);
        String key=originKey(savedUrl);icon.setTag(key);
        if(closed||!enabled||key==null)return;
        Bitmap cached=memory.get(key);if(cached!=null){show(key,new Target(icon,initial),cached);return;}
        if(!active)return;
        Long until=failures.get(key);if(until!=null&&until>System.currentTimeMillis())return;
        ArrayList<Target> targets=pending.get(key);Target target=new Target(icon,initial);
        if(targets!=null){if(targets.size()<24)targets.add(target);return;}
        targets=new ArrayList<>();targets.add(target);pending.put(key,targets);
        try{workers.execute(()->load(key));}
        catch(RejectedExecutionException e){pending.remove(key);}
    }
    private void show(String key,Target t,Bitmap bitmap){
        ImageView i=t.icon.get();TextView initial=t.initials.get();
        if(i==null||initial==null||!key.equals(i.getTag())||closed||!enabled||bitmap==null)return;
        i.setImageBitmap(bitmap);i.setVisibility(View.VISIBLE);initial.setVisibility(View.INVISIBLE);
    }
    private void load(String key){
        Bitmap bmp=null;boolean fail=false;
        try{
            File png=new File(cacheDir,digest(key)+".png");File bad=new File(cacheDir,digest(key)+".miss");
            long now=System.currentTimeMillis();
            if(png.isFile()&&now-png.lastModified()<POSITIVE_TTL&&png.length()<MAX_IMAGE){
                bmp=BitmapFactory.decodeFile(png.getAbsolutePath());if(bmp!=null)png.setLastModified(now);
            }
            if(bmp==null&&bad.isFile()&&now-bad.lastModified()<NEGATIVE_TTL){fail=true;}
            else if(bmp==null&&!closed&&enabled&&active&&BrowserRoutes.hasActiveNetwork(app)){
                bmp=fetch(key);
                if(bmp!=null){
                    File temp=File.createTempFile("icon",".tmp",cacheDir);
                    try(OutputStream out=new FileOutputStream(temp)){bmp.compress(Bitmap.CompressFormat.PNG,100,out);}
                    if(!temp.renameTo(png))temp.delete();
                    bad.delete();prune();
                }else if(active&&enabled&&!closed&&BrowserRoutes.hasActiveNetwork(app)){fail=true;try(FileOutputStream out=new FileOutputStream(bad)){out.write(0);}prune();}
            }
        }catch(Exception ignored){fail=true;}
        final Bitmap result=bmp;final boolean miss=fail;
        main.post(()->{
            ArrayList<Target> targets=pending.remove(key);
            if(closed)return;
            if(result!=null){memory.put(key,result);if(targets!=null)for(Target target:targets)show(key,target,result);}
            else if(miss){failures.put(key,System.currentTimeMillis()+NEGATIVE_TTL);while(failures.size()>512)failures.remove(failures.keySet().iterator().next());}
        });
    }
    private Bitmap fetch(String origin)throws Exception{
        URL root=new URL(origin+"/");
        byte[] raw=download(new URL(root,"favicon.ico"),root,MAX_IMAGE,"image/*");
        Bitmap b=decode(raw);if(b!=null)return b;
        if(closed||!enabled||!active)return null;
        byte[] html=download(root,root,MAX_HTML,"text/html");
        if(html==null)return null;
        Matcher tags=LINK_TAG.matcher(new String(html,StandardCharsets.UTF_8));int checked=0;
        while(tags.find()&&checked<3){
            HashMap<String,String> attrs=new HashMap<>();Matcher m=ATTRIBUTE.matcher(tags.group());
            while(m.find()){String value=m.group(2)!=null?m.group(2):m.group(3)!=null?m.group(3):m.group(4);attrs.put(m.group(1).toLowerCase(Locale.ROOT),value);}
            String rel=attrs.get("rel"),href=attrs.get("href");if(rel==null||href==null||href.length()>1024)continue;
            String value=rel.toLowerCase(Locale.ROOT);
            if(!value.matches(".*(?:^|\\s)(?:icon|apple-touch-icon|apple-touch-icon-precomposed)(?:\\s|$).*")&&!value.equals("icon"))continue;
            checked++;
            try{URL target=new URL(root,href.replace("&amp;","&"));if(!sameOrigin(root,target))continue;
                if(closed||!enabled||!active)return null;
                b=decode(download(target,root,MAX_IMAGE,"image/*"));if(b!=null)return b;
            }catch(Exception ignored){}
        }
        return null;
    }
    private byte[] download(URL initial,URL origin,int max,String accept){
        URL url=initial;
        for(int hops=0;hops<3;hops++){
            if(!sameOrigin(origin,url)||closed||!enabled||!active)return null;
            HttpsURLConnection c=null;
            try{
                c=(HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setUseCaches(false);
                c.setRequestProperty("Accept",accept);c.setRequestProperty("User-Agent","LinkYar-Pro Favicon/3.0");c.setRequestProperty("Cookie","");c.setRequestProperty("Authorization","");
                int status=c.getResponseCode();
                if(status>=300&&status<400){String location=c.getHeaderField("Location");if(location==null)return null;url=new URL(url,location);continue;}
                if(status!=200)return null;
                if(c.getContentLength()>max&&!"text/html".equals(accept))return null;
                try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[4096];int n;long started=android.os.SystemClock.elapsedRealtime();while((n=in.read(buf))!=-1){if(android.os.SystemClock.elapsedRealtime()-started>6000)return null;if(out.size()+n>max){if("text/html".equals(accept)){out.write(buf,0,max-out.size());break;}return null;}out.write(buf,0,n);}return out.toByteArray();
                }
            }catch(Exception e){return null;}finally{if(c!=null)c.disconnect();}
        }
        return null;
    }
    private static boolean sameOrigin(URL a,URL b){
        return b!=null&&"https".equalsIgnoreCase(b.getProtocol())&&b.getUserInfo()==null&&a.getHost().equalsIgnoreCase(b.getHost())&&effectivePort(a)==effectivePort(b);
    }
    private static int effectivePort(URL u){return u.getPort()<0?443:u.getPort();}
    static String originKey(String value){
        try{
            Uri u=Uri.parse(value);String host=u.getHost();if(host==null||u.getUserInfo()!=null)return null;
            host=IDN.toASCII(host).toLowerCase(Locale.ROOT);
            if(host.length()>253||!host.contains(".")||host.endsWith(".local")||host.endsWith(".localhost")||host.matches("(?:[0-9]+\\.)+[0-9]+")||!host.matches("[a-z0-9.-]+"))return null;
            int port="https".equalsIgnoreCase(u.getScheme())?u.getPort():-1;
            return "https://"+host+(port>0&&port!=443?":"+port:"");
        }catch(Exception e){return null;}
    }
    private static Bitmap decode(byte[] bytes){
        if(bytes==null||bytes.length<12)return null;
        Bitmap b=decodeRaster(bytes,0,bytes.length);if(b!=null)return shrink(b);
        if(u16(bytes,0)!=0||u16(bytes,2)!=1)return null;
        int n=Math.min(u16(bytes,4),32);ArrayList<int[]> possible=new ArrayList<>();
        for(int i=0;i<n;i++){int p=6+i*16;if(p+16>bytes.length)break;int w=bytes[p]&255,h=bytes[p+1]&255;if(w==0)w=256;if(h==0)h=256;
            long len=u32(bytes,p+8),off=u32(bytes,p+12);if(len<16||off<0||off+len>bytes.length)continue;possible.add(new int[]{w*h,(int)off,(int)len});}
        Collections.sort(possible,(a,c)->Integer.compare(c[0],a[0]));
        for(int[] e:possible){b=decodeRaster(bytes,e[1],e[2]);if(b==null)b=decodeDib(bytes,e[1],e[2]);if(b!=null)return shrink(b);}
        return null;
    }
    private static Bitmap decodeRaster(byte[] bytes,int off,int len){
        try{
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,off,len,o);
            if(o.outWidth<=0||o.outHeight<=0||o.outWidth>2048||o.outHeight>2048)return null;
            o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>ICON_SIZE*2)o.inSampleSize*=2;
            return BitmapFactory.decodeByteArray(bytes,off,len,o);
        }catch(Exception ignored){return null;}
    }
    private static Bitmap decodeDib(byte[] a,int off,int len){
        try{
            int header=(int)u32(a,off);if(header<40||header>len)return null;
            int w=(int)u32(a,off+4),rawH=(int)u32(a,off+8),h=Math.abs(rawH)/2,bpp=u16(a,off+14);
            if(w<1||w>256||h<1||h>256||(bpp!=24&&bpp!=32)||u32(a,off+16)!=0)return null;
            int stride=((w*bpp+31)/32)*4,maskStride=((w+31)/32)*4,pixelsStart=off+header,maskStart=pixelsStart+stride*h;
            if(maskStart>off+len)return null;
            boolean hasAlpha=false;if(bpp==32){for(int y=0;y<h&&!hasAlpha;y++)for(int x=0;x<w;x++){if((a[pixelsStart+y*stride+x*4+3]&255)!=0){hasAlpha=true;break;}}}
            int[] pixels=new int[w*h];
            for(int y=0;y<h;y++){int sy=rawH>0?h-1-y:y;for(int x=0;x<w;x++){
                int p=pixelsStart+sy*stride+x*(bpp/8),alpha=bpp==32&&hasAlpha?a[p+3]&255:255;
                if(maskStart+maskStride*h<=off+len&&((a[maskStart+sy*maskStride+x/8]&255)&(128>>(x%8)))!=0)alpha=0;
                pixels[y*w+x]=(alpha<<24)|((a[p+2]&255)<<16)|((a[p+1]&255)<<8)|(a[p]&255);
            }}
            return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
        }catch(Exception ignored){return null;}
    }
    private static Bitmap shrink(Bitmap b){
        if(b==null)return null;int w=b.getWidth(),h=b.getHeight();if(w<=0||h<=0)return null;
        if(Math.max(w,h)<=ICON_SIZE)return b;float scale=ICON_SIZE/(float)Math.max(w,h);return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),true);
    }
    private static int u16(byte[] a,int n){return (a[n]&255)|((a[n+1]&255)<<8);}
    private static long u32(byte[] a,int n){return (a[n]&255L)|((a[n+1]&255L)<<8)|((a[n+2]&255L)<<16)|((a[n+3]&255L)<<24);}
    private static String digest(String key)throws Exception{byte[] hash=MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte b:hash)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    private synchronized void prune(){File[] files=cacheDir.listFiles((d,n)->n.endsWith(".png")||n.endsWith(".miss"));if(files==null)return;
        Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));long bytes=0;for(int i=0;i<files.length;i++){bytes+=files[i].length();if(i>=MAX_FILES||bytes>8L*1024*1024)files[i].delete();}
    }
    void close(){closed=true;active=false;workers.shutdownNow();pending.clear();memory.evictAll();main.removeCallbacksAndMessages(null);}
}
