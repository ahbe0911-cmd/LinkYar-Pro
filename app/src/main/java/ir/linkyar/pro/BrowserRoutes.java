package ir.linkyar.pro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.util.Locale;

/** Launch the real installed Chrome engine, sharing Chrome's own web login state. */
final class BrowserRoutes {
    static final String STORE="linkyar";
    static final String CUSTOM_TABS_SERVICE="android.support.customtabs.action.CustomTabsService";
    static final int PURPLE=0xff7055d7;
    private static final String[] CHROME_PACKAGES={"com.android.chrome","com.chrome.beta","com.chrome.dev","com.chrome.canary"};
    private BrowserRoutes(){}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(STORE,Context.MODE_PRIVATE);}
    static boolean dark(Context c){return prefs(c).getBoolean("dark",false);}
    static String normalize(String text){
        String s=text==null?"":text.trim();
        if(s.isEmpty()||s.matches(".*\\s.*"))throw new IllegalArgumentException("نشانی معتبر وارد کنید");
        if(!s.matches("(?i)^https?://.*")){
            if(s.contains("://")||s.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")&&!s.matches("^[a-zA-Z0-9.-]+:[0-9]+(/.*)?$"))throw new IllegalArgumentException("فقط HTTP و HTTPS");
            s="https://"+s;
        }
        if(!validWebUri(Uri.parse(s)))throw new IllegalArgumentException("نشانی معتبر وارد کنید");
        return s;
    }
    static boolean validWebUri(Uri u){
        if(u==null||u.isOpaque()||u.getScheme()==null||u.getHost()==null||u.getHost().isEmpty()||u.getUserInfo()!=null)return false;
        String scheme=u.getScheme().toLowerCase(Locale.ROOT);
        if(!scheme.equals("http")&&!scheme.equals("https"))return false;
        String raw=u.toString();
        return raw.indexOf('\\')<0&&!raw.matches("(?s).*\\p{Cntrl}.*");
    }
    static String chromePackage(Context c){
        for(String p:CHROME_PACKAGES){
            Intent service=new Intent(CUSTOM_TABS_SERVICE).setPackage(p);
            try{if(c.getPackageManager().resolveService(service,0)!=null)return p;}catch(Exception ignored){}
        }
        return null;
    }
    static String chromeVersion(Context c,String pack){
        if(pack==null)return "";
        try{PackageInfo info=c.getPackageManager().getPackageInfo(pack,0);return info.versionName==null?"":info.versionName;}
        catch(Exception ignored){return "";}
    }
    static String networkStatus(Context c){
        try{
            ConnectivityManager m=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if(m==null)return "نامشخص";
            Network n=m.getActiveNetwork();if(n==null)return "بدون اتصال فعال";
            NetworkCapabilities caps=m.getNetworkCapabilities(n);if(caps==null)return "اتصال فعال؛ وضعیت اینترنت نامشخص";
            String type=caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?"VPN":caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"داده همراه":"شبکه";
            return type+" • "+(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"اینترنت تأییدشده":"اتصال فعال؛ اینترنت تأیید نشده");
        }catch(Exception e){return "نامشخص";}
    }
    static boolean hasActiveNetwork(Context c){
        try{ConnectivityManager m=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);return m==null||m.getActiveNetwork()!=null;}catch(Exception ignored){return true;}
    }
    static boolean open(Activity a,String input,ChromeSession connection,boolean fullChrome){
        final Uri uri;
        try{uri=Uri.parse(normalize(input));}catch(Exception e){Toast.makeText(a,"نشانی معتبر نیست",Toast.LENGTH_SHORT).show();return false;}
        if(!validWebUri(uri))return false;
        final String pack=chromePackage(a);
        if(pack==null){chromeRequired(a);return false;}
        if(connection!=null)connection.beginLaunch(uri.toString());
        if(!hasActiveNetwork(a)){
            if(connection!=null)connection.launchFailed();
            Toast.makeText(a,"شبکه فعال نیست؛ پس از اتصال دوباره تلاش کنید.",Toast.LENGTH_LONG).show();
            return false;
        }
        Intent i=new Intent(Intent.ACTION_VIEW,uri).setPackage(pack).addCategory(Intent.CATEGORY_BROWSABLE);
        if(!fullChrome){
            Bundle extras=new Bundle();
            extras.putBinder("android.support.customtabs.extra.SESSION",connection==null?null:connection.tokenFor(pack));
            i.putExtras(extras);
            // Real Custom Tabs: regular Chrome profile, no incognito/ephemeral session.
            i.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR",dark(a)?0xff30294c:PURPLE);
            i.putExtra("android.support.customtabs.extra.TITLE_VISIBILITY",1);
            i.putExtra("android.support.customtabs.extra.SHARE_MENU_ITEM",true);
            i.putExtra("androidx.browser.customtabs.extra.SHARE_STATE",1);
            i.putExtra("android.support.customtabs.extra.ENABLE_URLBAR_HIDING",true);
            // Do not open third-party native-app intents for the initial site.
            // A real session and explicit Chrome package keep initial navigation in Chrome.
        }
        try{a.startActivity(i);return true;}
        catch(Exception e){if(connection!=null)connection.launchFailed();Toast.makeText(a,"Chrome باز نشد؛ آن را به‌روزرسانی کنید.",Toast.LENGTH_LONG).show();return false;}
    }
    static void chromeRequired(Activity a){
        new AlertDialog.Builder(a).setTitle("Google Chrome لازم است")
          .setMessage("برای باز کردن سایت با موتور واقعی Chrome و استفاده از ورودهای گوگل، برنامه Chrome را نصب، فعال یا به‌روزرسانی کنید.")
          .setNegativeButton("بستن",null).setPositiveButton("Google Play",(d,n)->updateChrome(a)).show();
    }
    static void updateChrome(Activity a){
        String pack=chromePackage(a);if(pack==null)pack="com.android.chrome";
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+pack)).setPackage("com.android.vending"));return;}
        catch(Exception ignored){}
        String launcher=chromePackage(a);
        if(launcher!=null){
            try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id="+pack)).setPackage(launcher));return;}catch(Exception ignored){}
        }
        Toast.makeText(a,"Google Play را باز کنید و Chrome را به‌روزرسانی کنید.",Toast.LENGTH_LONG).show();
    }
}
