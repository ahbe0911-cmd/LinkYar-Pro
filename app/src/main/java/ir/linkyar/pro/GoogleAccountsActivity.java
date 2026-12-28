package ir.linkyar.pro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import java.util.ArrayList;

/** Account chooser launcher plus optional, local Gmail-address preferences. */
public class GoogleAccountsActivity extends Activity {
    private SimpleUi ui;
    private final ArrayList<String> emails=new ArrayList<>();
    private String preferred="";
    @Override public void onCreate(Bundle state){super.onCreate(state);load();screen();}
    private SharedPreferences prefs(){return BrowserRoutes.prefs(this);}
    private void load(){
        emails.clear();
        try {JSONArray rows=new JSONArray(prefs().getString(BrowserRoutes.ACCOUNT_LIST,"[]"));
            for(int i=0;i<rows.length();i++){String v=rows.optString(i,"");if(Patterns.EMAIL_ADDRESS.matcher(v).matches()&&!contains(v)) emails.add(v);}
        }catch(Exception ignored){}
        preferred=prefs().getString(BrowserRoutes.ACCOUNT_PREF,"");if(!contains(preferred))preferred="";
    }
    private boolean contains(String a){for(String e:emails)if(e.equalsIgnoreCase(a))return true;return false;}
    private void persist(){JSONArray a=new JSONArray();for(String e:emails)a.put(e);prefs().edit().putString(BrowserRoutes.ACCOUNT_LIST,a.toString()).putString(BrowserRoutes.ACCOUNT_PREF,preferred).apply();}
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,ui.dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    private void screen(){
        ui=new SimpleUi(this);ui.window(this);
        LinearLayout outer=ui.column();outer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);outer.setBackgroundColor(ui.bg);
        outer.setPadding(ui.dp(14),ui.dp(10),ui.dp(14),ui.dp(10));setContentView(outer);
        LinearLayout top=ui.row();
        ui.weight(top,ui.text("حساب‌های گوگل",22,ui.ink,true));
        TextView back=ui.button("×",ui.soft,ui.ink,this::finish);back.setContentDescription("بستن");top.addView(back,new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));outer.addView(top);ui.gap(outer,12);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=ui.column();scroll.addView(body);body.setPadding(0,0,0,ui.dp(10));
        LinearLayout hero=ui.column();hero.setPadding(ui.dp(14),ui.dp(14),ui.dp(14),ui.dp(14));hero.setBackground(ui.shape(ui.card,18,ui.line));
        hero.addView(ui.text("Google Chrome",18,ui.ink,true));ui.gap(hero,5);
        hero.addView(ui.text("ورود و تعویض حساب در پنجره امن Chrome انجام می‌شود.",13,ui.muted,false));ui.gap(hero,12);
        hero.addView(ui.button("باز کردن Gmail",BrowserRoutes.GREEN,Color.WHITE,()->BrowserRoutes.google(this,BrowserRoutes.gmailUri(this))));ui.gap(hero,7);
        hero.addView(ui.button("نمایش و تعویض حساب‌های واردشده",ui.soft,ui.ink,()->BrowserRoutes.google(this,BrowserRoutes.chooserUri())));ui.gap(hero,7);
        LinearLayout add=ui.row();ui.weight(add,ui.button("افزودن حساب",ui.soft,ui.ink,()->BrowserRoutes.google(this,BrowserRoutes.addAccountUri())));ui.space(add,7);
        ui.weight(add,ui.button("ساخت حساب",ui.soft,ui.ink,()->BrowserRoutes.google(this,Uri.parse("https://accounts.google.com/signup"))));hero.addView(add);body.addView(hero);ui.gap(body,16);
        LinearLayout title=ui.row();ui.weight(title,ui.text("ایمیل ترجیحی Gmail",17,ui.ink,true));title.addView(ui.button("＋ افزودن",ui.soft,ui.ink,this::addEmail));body.addView(title);
        body.addView(ui.text("ایمیل دلخواه را ثبت و انتخاب کنید؛ حساب اصلی Chrome فقط توسط گوگل مدیریت می‌شود.",12,ui.muted,false));ui.gap(body,9);
        if(emails.isEmpty()){
            TextView empty=ui.text("هنوز ایمیل ترجیحی ثبت نشده است.",13,ui.muted,false);empty.setPadding(ui.dp(12),ui.dp(15),ui.dp(12),ui.dp(15));empty.setBackground(ui.shape(ui.card,14,ui.line));body.addView(empty);
        }
        for(String email:emails){boolean selected=email.equalsIgnoreCase(preferred);
            LinearLayout row=ui.row();row.setPadding(ui.dp(10),ui.dp(7),ui.dp(10),ui.dp(7));row.setBackground(ui.shape(ui.card,14,selected?ui.green:ui.line));
            TextView icon=ui.text(selected?"✓":"○",18,selected?ui.green:ui.muted,true);icon.setGravity(Gravity.CENTER);row.addView(icon,new LinearLayout.LayoutParams(ui.dp(30),ui.dp(42)));
            LinearLayout info=ui.column();TextView name=ui.text(email,14,ui.ink,true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setTextDirection(View.TEXT_DIRECTION_LTR);info.addView(name);
            info.addView(ui.text(selected?"ترجیحی لینک‌یار":"برای انتخاب لمس کنید",11,ui.muted,false));ui.weight(row,info);
            info.setOnClickListener(v->select(email));row.setOnClickListener(v->select(email));
            TextView more=ui.button("⋮",ui.soft,ui.ink,()->emailMenu(email));more.setContentDescription("مدیریت "+email);row.addView(more,new LinearLayout.LayoutParams(ui.dp(42),ui.dp(44)));body.addView(row);ui.gap(body,6);
        }
        if(!preferred.isEmpty()){body.addView(ui.button("استفاده از انتخاب پیش‌فرض Chrome",ui.soft,ui.ink,()->{preferred="";persist();screen();}));ui.gap(body,8);}
        body.addView(ui.text("فقط نشانی ایمیل‌های واردشده به‌صورت دستی در حافظه خصوصی برنامه ذخیره می‌شود؛ هیچ رمزی ذخیره نمی‌شود.",12,ui.muted,false));
    }
    private void select(String email){preferred=email;persist();screen();}
    private void addEmail(){
        EditText e=new EditText(this);e.setTypeface(ui.normal);e.setSingleLine(true);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);e.setHint("name@gmail.com");e.setTextDirection(View.TEXT_DIRECTION_LTR);
        LinearLayout wrap=ui.column();wrap.setPadding(ui.dp(20),ui.dp(8),ui.dp(20),ui.dp(5));wrap.addView(e);
        AlertDialog d=dialog().setTitle("افزودن ایمیل ترجیحی").setView(wrap).setNegativeButton("انصراف",null).setPositiveButton("ذخیره",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{String email=e.getText().toString().trim();
            if(!Patterns.EMAIL_ADDRESS.matcher(email).matches()){e.setError("ایمیل معتبر وارد کنید");return;}
            if(contains(email)){e.setError("این ایمیل قبلاً ثبت شده است");return;}
            emails.add(email);preferred=email;persist();d.dismiss();screen();
        }));d.show();
    }
    private void emailMenu(String email){dialog().setTitle(email).setItems(new String[]{"انتخاب به عنوان ترجیحی","بازکردن Gmail با این ایمیل","حذف ایمیل از لینک‌یار"},(d,n)->{
        if(n==0)select(email);
        if(n==1){preferred=email;persist();screen();BrowserRoutes.google(this,BrowserRoutes.gmailUri(this));}
        if(n==2){emails.remove(email);if(preferred.equalsIgnoreCase(email))preferred="";persist();screen();}
    }).show();}
}
