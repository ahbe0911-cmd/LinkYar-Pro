package ir.linkyar.pro;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.support.customtabs.ICustomTabsCallback;
import android.support.customtabs.ICustomTabsService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A real, lifecycle-managed Chrome Custom Tabs session. Binder calls run off the UI thread. */
final class ChromeSession {
    private final Activity host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable changed;
    private boolean bound,closed,ready,failed;
    private int generation;
    private String chromePackage,chromeVersion,lastUrl="";
    private IBinder sessionToken;
    private final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder binder){
            if(closed||!bound||!name.getPackageName().equals(chromePackage))return;
            final int epoch=++generation;ready=false;sessionToken=null;
            ICustomTabsService service=ICustomTabsService.Stub.asInterface(binder);
            ICustomTabsCallback cb=callback(epoch);
            worker.execute(()->{
                boolean ok=false;
                try{service.warmup(0L);ok=service.newSession(cb);}catch(Exception ignored){}
                final boolean established=ok;
                main.post(()->{if(closed||epoch!=generation||!bound)return;ready=established;sessionToken=established?cb.asBinder():null;notifyChanged();});
            });
        }
        @Override public void onServiceDisconnected(ComponentName name){invalidate();notifyChanged();}
        @Override public void onBindingDied(ComponentName name){disconnect();main.post(()->connect());}
        @Override public void onNullBinding(ComponentName name){disconnect();notifyChanged();}
    };
    ChromeSession(Activity host,Runnable changed){this.host=host;this.changed=changed;}
    private void notifyChanged(){if(!closed)changed.run();}
    void connect(){
        if(closed)return;
        String pack=BrowserRoutes.chromePackage(host), version=BrowserRoutes.chromeVersion(host,pack);
        if(bound&&pack!=null&&pack.equals(chromePackage)&&version.equals(chromeVersion))return;
        if(bound)disconnect();
        chromePackage=pack;chromeVersion=version;
        if(pack==null){notifyChanged();return;}
        try{
            Intent i=new Intent(BrowserRoutes.CUSTOM_TABS_SERVICE).setPackage(pack);
            bound=host.bindService(i,connection,Context.BIND_AUTO_CREATE|Context.BIND_WAIVE_PRIORITY);
        }catch(Exception e){bound=false;}
        notifyChanged();
    }
    private void invalidate(){generation++;ready=false;sessionToken=null;}
    private void disconnect(){invalidate();if(bound){bound=false;try{host.unbindService(connection);}catch(Exception ignored){}}}
    IBinder tokenFor(String pack){return ready&&pack!=null&&pack.equals(chromePackage)?sessionToken:null;}
    boolean ready(){return ready;}
    boolean binding(){return bound&&!ready;}
    boolean failed(){return failed;}
    String lastUrl(){return lastUrl;}
    void beginLaunch(String url){lastUrl=url;failed=false;notifyChanged();}
    void launchFailed(){failed=true;notifyChanged();}
    void clearFailure(){failed=false;notifyChanged();}
    private ICustomTabsCallback callback(final int epoch){
        return new ICustomTabsCallback.Stub(){
            @Override public void onNavigationEvent(int event,Bundle extras){
                // Chrome keeps actual page content and credentials private. We only receive navigation state.
                main.post(()->{if(closed||epoch!=generation||lastUrl.isEmpty())return;
                    if(event==3){failed=true;notifyChanged();}
                    else if(event==1||event==2){if(failed){failed=false;notifyChanged();}}
                });
            }
            @Override public void extraCallback(String name,Bundle args){}
            @Override public Bundle extraCallbackWithResult(String name,Bundle args){return null;}
            @Override public void onMessageChannelReady(Bundle extras){}
            @Override public void onPostMessage(String message,Bundle extras){}
            @Override public void onRelationshipValidationResult(int relation,Uri origin,boolean result,Bundle extras){}
            @Override public void onActivityResized(int height,int width,Bundle extras){}
            @Override public void onActivityLayout(int left,int top,int right,int bottom,int state,Bundle extras){}
            @Override public void onWarmupCompleted(Bundle extras){}
            @Override public void onMinimized(Bundle extras){}
            @Override public void onUnminimized(Bundle extras){}
        };
    }
    void close(){closed=true;disconnect();worker.shutdownNow();main.removeCallbacksAndMessages(null);}
}
