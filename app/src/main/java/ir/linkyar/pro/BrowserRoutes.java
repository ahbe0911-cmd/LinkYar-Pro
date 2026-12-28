package ir.linkyar.pro;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

/** Keeps sign-in in the user's trusted Chrome profile without reading its credentials. */
final class BrowserRoutes {
    static final String STORE = "linkyar";
    static final String MODE = "browser_mode";
    static final String CHROME = "chrome";
    static final String INTERNAL = "internal";
    static final String ACCOUNT_PREF = "preferred_google_email";
    static final String ACCOUNT_LIST = "google_email_hints";
    static final int GREEN = 0xff07866c;
    private static final String CUSTOM_TABS_SERVICE = "android.support.customtabs.action.CustomTabsService";
    private static final String[] CHROME_PACKAGES = {"com.android.chrome","com.chrome.beta","com.chrome.dev","com.chrome.canary"};

    private BrowserRoutes() {}
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(STORE, Context.MODE_PRIVATE); }
    static String mode(Context c) { return prefs(c).getString(MODE, CHROME); }
    static boolean dark(Context c) { return prefs(c).getBoolean("dark", false); }
    static String normalize(String text) {
        String s=text==null?"":text.trim();
        if(s.isEmpty() || s.matches(".*\\s.*")) throw new IllegalArgumentException("نشانی معتبر وارد کنید");
        if(!s.matches("(?i)^https?://.*")) {
            if(s.contains("://")||s.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")&&!s.matches("^[a-zA-Z0-9.-]+:[0-9]+(/.*)?$"))
                throw new IllegalArgumentException("فقط نشانی HTTP و HTTPS");
            s="https://"+s;
        }
        Uri u=Uri.parse(s);
        if(!validWebUri(u)) throw new IllegalArgumentException("نشانی معتبر وارد کنید");
        return s;
    }
    static boolean validWebUri(Uri u) {
        if(u==null||u.isOpaque()||u.getScheme()==null||u.getHost()==null||u.getHost().isEmpty()||u.getUserInfo()!=null)return false;
        String s=u.getScheme().toLowerCase(Locale.ROOT);
        if(!s.equals("http")&&!s.equals("https"))return false;
        String raw=u.toString();
        return raw.indexOf('\\')<0 && !raw.matches("(?s).*\\p{Cntrl}.*");
    }
    static boolean googleSecureRoute(Uri u) {
        if(!validWebUri(u))return false;
        String host=u.getHost().toLowerCase(Locale.ROOT);
        // Google's login, Gmail and account management require a trusted browser.
        return host.equals("accounts.google.com") || host.equals("mail.google.com")
            || host.equals("myaccount.google.com") || host.equals("oauth2.googleapis.com")
            || host.equals("signin.google.com");
    }
    static String chromePackage(Context c) {
        for(String p:CHROME_PACKAGES){
            Intent service=new Intent(CUSTOM_TABS_SERVICE).setPackage(p);
            if(c.getPackageManager().resolveService(service,0)!=null) return p;
        }
        return null;
    }
    static boolean openChrome(Activity a, Uri uri) {
        if(!validWebUri(uri)) return false;
        String p=chromePackage(a);
        if(p==null)return false;
        Intent intent=new Intent(Intent.ACTION_VIEW, uri).setPackage(p);
        intent.addCategory(Intent.CATEGORY_BROWSABLE);
        Bundle extras=new Bundle();
        // A null Custom Tabs session is the supported low-level launch contract.
        extras.putBinder("android.support.customtabs.extra.SESSION",null);
        intent.putExtras(extras);
        intent.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR",dark(a)?0xff114c3e:GREEN);
        intent.putExtra("android.support.customtabs.extra.TITLE_VISIBILITY",1);
        intent.putExtra("android.support.customtabs.extra.SHARE_MENU_ITEM",true);
        intent.putExtra("androidx.browser.customtabs.extra.SHARE_STATE",1);
        // Available from Chrome's overflow menu while browsing. No session cookies or passwords are read.
        PendingIntent accounts=PendingIntent.getActivity(a,101,
                new Intent(a,GoogleAccountsActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Bundle item=new Bundle();
        item.putString("android.support.customtabs.customaction.MENU_ITEM_TITLE","حساب‌های گوگل");
        item.putParcelable("android.support.customtabs.customaction.PENDING_INTENT",accounts);
        ArrayList<Bundle> items=new ArrayList<>();items.add(item);
        intent.putParcelableArrayListExtra("android.support.customtabs.extra.MENU_ITEMS",items);
        try {a.startActivity(intent);return true;}
        catch(Exception e){return false;}
    }
    static void chromeRequired(Activity a) {
        new AlertDialog.Builder(a).setTitle("Chrome در دسترس نیست")
          .setMessage("برای ورود به حساب گوگل، Google Chrome را روی گوشی نصب یا به‌روزرسانی و فعال کنید. لینک‌یار رمز یا کوکی ورود گوگل را دریافت نمی‌کند.")
          .setPositiveButton("متوجه شدم",null).show();
    }
    static boolean openInternal(Activity a,Uri uri) {
        if(!validWebUri(uri))return false;
        if(googleSecureRoute(uri)){if(openChrome(a,uri))return true;chromeRequired(a);return false;}
        try{a.startActivity(new Intent(a,BrowserActivity.class).setData(uri));return true;}catch(Exception e){return false;}
    }
    static boolean openPreferred(Activity a, String url) {
        try {
            Uri uri=Uri.parse(normalize(url));
            if(googleSecureRoute(uri)){if(openChrome(a,uri)) return true;chromeRequired(a);return false;}
            if(CHROME.equals(mode(a))){
                if(openChrome(a,uri))return true;
                Toast.makeText(a,"Chrome در دسترس نیست؛ مرورگر داخلی باز شد.",Toast.LENGTH_SHORT).show();
            }
            return openInternal(a,uri);
        }catch(Exception e){Toast.makeText(a,"نشانی معتبر نیست",Toast.LENGTH_SHORT).show();return false;}
    }
    static void google(Activity a, Uri uri) {
        if(!openChrome(a,uri))chromeRequired(a);
    }
    static Uri gmailUri(Context c) {
        String email=prefs(c).getString(ACCOUNT_PREF,"");
        Uri.Builder b=Uri.parse("https://mail.google.com/mail/").buildUpon();
        // This is a preference hint to Gmail, not a way to force Chrome's global default account.
        if(!email.isEmpty())b.appendQueryParameter("authuser",email);
        return b.build();
    }
    static Uri chooserUri() {
        return Uri.parse("https://accounts.google.com/AccountChooser").buildUpon()
          .appendQueryParameter("continue","https://myaccount.google.com/").build();
    }
    static Uri addAccountUri() {
        return Uri.parse("https://accounts.google.com/AddSession").buildUpon()
          .appendQueryParameter("continue","https://myaccount.google.com/").build();
    }
}
