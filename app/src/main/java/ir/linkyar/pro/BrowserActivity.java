package ir.linkyar.pro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/** Optional true in-app WebView. Google login is intentionally handed to Chrome. */
public class BrowserActivity extends Activity {
    private SimpleUi ui;
    private WebView web;
    private EditText address;
    private TextView status, back, forward;
    private ProgressBar progress;
    private String startUrl="", lastSafeUrl="";
    private boolean authNotice, failed;
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,ui.dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);ui=new SimpleUi(this);ui.window(this);
        Uri initial=getIntent().getData();
        if(!BrowserRoutes.validWebUri(initial)){finish();return;}
        if(BrowserRoutes.googleSecureRoute(initial)){BrowserRoutes.google(this,initial);finish();return;}
        startUrl=initial.toString();lastSafeUrl=startUrl;
        build();
        if(state==null||web.restoreState(state)==null)web.loadUrl(startUrl);
    }
    private void build(){
        LinearLayout root=ui.column();root.setBackgroundColor(ui.bg);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout top=ui.row();top.setPadding(ui.dp(10),ui.dp(5),ui.dp(10),ui.dp(3));TextView close=ui.button("×",ui.soft,ui.ink,this::finish);close.setContentDescription("بستن مرورگر");top.addView(close,new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));ui.space(top,7);
        status=ui.text("مرورگر داخلی",13,ui.muted,true);status.setSingleLine(true);status.setEllipsize(TextUtils.TruncateAt.END);ui.weight(top,status);
        top.addView(ui.button("Chrome",BrowserRoutes.GREEN,Color.WHITE,this::openCurrentInChrome));root.addView(top);
        LinearLayout urlBar=ui.row();urlBar.setPadding(ui.dp(10),0,ui.dp(10),ui.dp(5));
        TextView go=ui.button("برو",BrowserRoutes.GREEN,Color.WHITE,()->go(address.getText().toString()));urlBar.addView(go,new LinearLayout.LayoutParams(ui.dp(48),ui.dp(44)));ui.space(urlBar,6);
        address=new EditText(this);address.setTypeface(ui.normal);address.setTextSize(13);address.setTextColor(ui.ink);address.setHintTextColor(ui.muted);address.setSingleLine(true);address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);address.setImeOptions(EditorInfo.IME_ACTION_GO);address.setHint("https://");address.setText(startUrl);address.setPadding(ui.dp(10),0,ui.dp(10),0);address.setBackground(ui.shape(ui.card,12,ui.line));address.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_GO){go(address.getText().toString());return true;}return false;});urlBar.addView(address,new LinearLayout.LayoutParams(0,ui.dp(44),1));root.addView(urlBar);
        LinearLayout controls=ui.row();controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);controls.setPadding(ui.dp(10),0,ui.dp(10),ui.dp(4));
        back=ui.button("‹",ui.soft,ui.ink,()->{if(web.canGoBack())web.goBack();});back.setContentDescription("صفحه قبل");controls.addView(back,new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));ui.space(controls,5);
        forward=ui.button("›",ui.soft,ui.ink,()->{if(web.canGoForward())web.goForward();});forward.setContentDescription("صفحه بعد");controls.addView(forward,new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));ui.space(controls,5);
        TextView refresh=ui.button("↻",ui.soft,ui.ink,()->web.reload());refresh.setContentDescription("بارگذاری مجدد");controls.addView(refresh,new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));ui.space(controls,6);
        ui.weight(controls,ui.button("＋ ذخیره لینک",ui.soft,ui.ink,this::saveCurrent));
        ui.space(controls,6);TextView more=ui.button("⋮",ui.soft,ui.ink,this::menu);more.setContentDescription("گزینه‌های مرورگر");controls.addView(more,new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));root.addView(controls);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ui.green));root.addView(progress,new LinearLayout.LayoutParams(-1,ui.dp(3)));
        web=new WebView(this);web.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);root.setFocusableInTouchMode(true);root.requestFocus();
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setLoadWithOverviewMode(true);settings.setUseWideViewPort(true);settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);settings.setSupportMultipleWindows(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setSaveFormData(false);
        if(Build.VERSION.SDK_INT>=26)settings.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){if(!r.isForMainFrame())return false;return handleNavigation(r.getUrl());}
            @Override public boolean shouldOverrideUrlLoading(WebView w,String url){return handleNavigation(Uri.parse(url));}
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon){
                Uri u=Uri.parse(url);if(BrowserRoutes.googleSecureRoute(u)){w.stopLoading();googleLoginNotice(u);return;}
                if(!BrowserRoutes.validWebUri(u)){w.stopLoading();return;}
                failed=false;lastSafeUrl=url;setAddress(url);securityStatus(url);progress.setVisibility(View.VISIBLE);updateNavigation();
            }
            @Override public void onPageFinished(WebView w,String url){
                if(!BrowserRoutes.googleSecureRoute(Uri.parse(url))&&BrowserRoutes.validWebUri(Uri.parse(url))){setAddress(url);if(!failed)securityStatus(url);}
                progress.setVisibility(View.GONE);updateNavigation();
            }
            @Override public void onReceivedSslError(WebView w,SslErrorHandler handler,SslError error){handler.cancel();failed=true;status.setText("خطای گواهی امنیتی");status.setTextColor(0xffc2413b);progress.setVisibility(View.GONE);}
            @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){failed=true;status.setText("خطا در اتصال");status.setTextColor(0xffc2413b);progress.setVisibility(View.GONE);}}
            @Override public void onReceivedHttpError(WebView w,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame()){failed=true;status.setText("خطای سایت "+e.getStatusCode());status.setTextColor(0xffc2413b);}}
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView w,int n){progress.setProgress(n);progress.setVisibility(n<100?View.VISIBLE:View.GONE);}
            @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback callback){callback.invoke(origin,false,false);}
        });
        web.setDownloadListener((url,ua,content,mime,size)->dialog().setTitle("دانلود فایل").setMessage("برای دانلود و دسترسی کامل سایت، آن را در پنجره Chrome ادامه دهید.").setNegativeButton("انصراف",null).setPositiveButton("بازکردن Chrome",(d,n)->openCurrentInChrome()).show());
        updateNavigation();
    }
    private boolean handleNavigation(Uri u){
        if(!BrowserRoutes.validWebUri(u)){toast("این نوع پیوند در مرورگر داخلی پشتیبانی نمی‌شود.");return true;}
        if(BrowserRoutes.googleSecureRoute(u)){googleLoginNotice(u);return true;}
        return false;
    }
    private void googleLoginNotice(Uri u){
        if(authNotice||isFinishing())return;
        authNotice=true;
        AlertDialog d=dialog().setTitle("ورود امن گوگل").setMessage("ورود گوگل در WebView مجاز نیست. برای ادامه ورود، سایت را در Chrome باز کنید تا حساب‌های فعلی در دسترس باشند.")
          .setNegativeButton("انصراف",null).setPositiveButton("ادامه در Chrome",(x,y)->{
              Uri site=Uri.parse(startUrl);if(BrowserRoutes.googleSecureRoute(site))site=u;
              if(!BrowserRoutes.openChrome(this,site))BrowserRoutes.chromeRequired(this);
          }).create();
        d.setOnDismissListener(x->authNotice=false);d.show();
    }
    private void go(String input){
        try {
            String url=BrowserRoutes.normalize(input);Uri u=Uri.parse(url);
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();web.requestFocus();
            if(BrowserRoutes.googleSecureRoute(u)){BrowserRoutes.google(this,u);return;}
            startUrl=url;lastSafeUrl=url;web.loadUrl(url);
        }catch(Exception e){address.setError("نشانی معتبر وارد کنید");}
    }
    private void setAddress(String url){if(!address.hasFocus())address.setText(url);}
    private void securityStatus(String url){Uri u=Uri.parse(url);boolean secure="https".equalsIgnoreCase(u.getScheme());status.setText((secure?"HTTPS":"HTTP · ناامن")+"  |  "+(u.getHost()==null?"":u.getHost()));status.setTextColor(secure?ui.green:0xffb95e30);}
    private void updateNavigation(){if(web==null)return;back.setEnabled(web.canGoBack());forward.setEnabled(web.canGoForward());back.setAlpha(back.isEnabled()?1f:.38f);forward.setAlpha(forward.isEnabled()?1f:.38f);}
    private String currentUrl(){String u=web.getUrl();return BrowserRoutes.validWebUri(Uri.parse(u==null?"":u))&&!BrowserRoutes.googleSecureRoute(Uri.parse(u))?u:lastSafeUrl;}
    private void openCurrentInChrome(){Uri u=Uri.parse(currentUrl());if(!BrowserRoutes.openChrome(this,u))BrowserRoutes.chromeRequired(this);}
    private void saveCurrent(){
        String u=currentUrl();if(!BrowserRoutes.validWebUri(Uri.parse(u))){toast("ابتدا سایت را باز کنید");return;}
        Intent i=new Intent(this,MainActivity.class).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,u).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);startActivity(i);
    }
    private void menu(){dialog().setTitle("مرورگر داخلی").setItems(new String[]{"کپی نشانی","اشتراک‌گذاری","حساب‌های گوگل","پاک‌کردن داده‌های مرورگر داخلی"},(d,n)->{
        if(n==0){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LinkYar",currentUrl()));toast("نشانی کپی شد");}
        if(n==1)startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,currentUrl()),"اشتراک‌گذاری"));
        if(n==2)startActivity(new Intent(this,GoogleAccountsActivity.class));
        if(n==3)dialog().setTitle("پاک‌کردن داده‌ها؟").setMessage("کوکی‌ها و نشست‌های مرورگر داخلی حذف می‌شوند. حساب‌ها و داده‌های Chrome و لینک‌های ذخیره‌شده دست‌نخورده می‌مانند.").setNegativeButton("انصراف",null).setPositiveButton("پاک‌کردن",(x,y)->{
            web.clearCache(true);web.clearHistory();web.clearFormData();WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies(v->{CookieManager.getInstance().flush();toast("داده‌های مرورگر داخلی پاک شد");});
        }).show();
    }).show();}
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(web!=null)web.saveState(out);}
    @Override protected void onPause(){super.onPause();if(web!=null){web.onPause();CookieManager.getInstance().flush();}}
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
    @Override protected void onDestroy(){if(web!=null){web.stopLoading();if(web.getParent() instanceof LinearLayout)((LinearLayout)web.getParent()).removeView(web);web.destroy();web=null;}super.onDestroy();}
}
