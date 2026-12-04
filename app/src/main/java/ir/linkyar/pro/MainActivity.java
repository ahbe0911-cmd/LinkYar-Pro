package ir.linkyar.pro;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextWatcher;
import android.text.Editable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String STORE="linkyar";
    private static final int EXPORT=41, IMPORT=42;
    private static final int PURPLE=0xff7055d7;
    private final ArrayList<Link> links=new ArrayList<>();
    private boolean dark=false, favoritesOnly=false, damaged=false;
    private String query="", category="";
    private LinearLayout root, list;
    private TextView count, filterLabel;
    private Typeface regular, bold;
    private int bg, card, ink, muted, line, soft;
    static class Link {
        String id=UUID.randomUUID().toString(), name, url, category="";
        boolean favorite;
        Link(String n,String u){name=n;url=u;}
        JSONObject json() throws JSONException {
            return new JSONObject().put("id",id).put("name",name).put("url",url).put("category",category).put("favorite",favorite);
        }
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        try {regular=Typeface.createFromAsset(getAssets(),"Vazirmatn-Regular.ttf");bold=Typeface.createFromAsset(getAssets(),"Vazirmatn-Bold.ttf");}
        catch(Exception e){regular=Typeface.DEFAULT;bold=Typeface.DEFAULT_BOLD;}
        dark=getSharedPreferences(STORE,0).getBoolean("dark",(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        try {links.addAll(parse(getSharedPreferences(STORE,0).getString("links","[]")));}
        catch(Exception e){damaged=true;toast("اطلاعات قبلی قابل خواندن نیست؛ ابتدا پشتیبان بازیابی کنید.");}
        screen();
        if(b==null && Intent.ACTION_SEND.equals(getIntent().getAction())){
            String shared=getIntent().getStringExtra(Intent.EXTRA_TEXT);
            if(shared!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("https?://[^\\s]+").matcher(shared);if(m.find())edit(null,m.group());else edit(null,shared);}
        }
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String fa(int n){return String.format(new Locale("fa","IR"),"%d",n);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void palette(){
        bg=dark?0xff111321:0xfff4f5fb; card=dark?0xff1e2133:Color.WHITE;
        ink=dark?0xfff5f3ff:0xff20223d; muted=dark?0xffb1b5cb:0xff676d86;
        line=dark?0xff35394e:0xffe6e8f1; soft=dark?0xff30294c:0xffeeebff;
    }
    private GradientDrawable shape(int color,int radius,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1),border);return d;}
    private TextView txt(String s,int size,int color,boolean strong){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(strong?bold:regular);t.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void gap(LinearLayout p,int n){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    private void space(LinearLayout p,int n){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(dp(n),1));}
    private void addWeight(LinearLayout r,View v){r.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private TextView button(String s,int color,int textColor,Runnable action){
        TextView v=txt(s,13,textColor,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(13),dp(10),dp(13),dp(10));v.setMinHeight(dp(44));v.setBackground(shape(color,12,0));v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w->action.run());return v;
    }
    private void screen(){
        palette();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        root=column();root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(bg);root.setPadding(dp(18),dp(12),dp(18),dp(10));setContentView(root);
        LinearLayout bar=row();TextView brand=txt("لینک‌یار PRO",23,ink,true);addWeight(bar,brand);
        bar.addView(button(dark?"☀":"☾",soft,ink,()->{dark=!dark;getSharedPreferences(STORE,0).edit().putBoolean("dark",dark).apply();screen();}));
        space(bar,8);bar.addView(button("⋮",soft,ink,this::menu));root.addView(bar);gap(root,14);
        LinearLayout hero=column();GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT,new int[]{0xff25234c,0xff6248b9});grad.setCornerRadius(dp(22));hero.setBackground(grad);hero.setPadding(dp(20),dp(18),dp(20),dp(18));
        hero.addView(txt("فضای شخصی شما",12,0xffd9d4ff,false));hero.addView(txt("دفترچه لینک‌های من",24,Color.WHITE,true));gap(hero,5);
        hero.addView(txt("همه سایت‌های مهم، به فاصله یک کلیک",13,0xffe8e4ff,false));gap(hero,12);
        count=txt("",15,Color.WHITE,true);hero.addView(count);root.addView(hero);gap(root,14);
        root.addView(button("＋  افزودن لینک جدید",PURPLE,Color.WHITE,()->edit(null,"")));gap(root,12);
        EditText search=field("جست‌وجو در نام یا نشانی…",query,false);search.setSingleLine(true);root.addView(search);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();render();}public void afterTextChanged(Editable e){}});
        gap(root,10);LinearLayout filters=row();addWeight(filters,button(favoritesOnly?"★  علاقه‌مندی‌ها":"☆  همه لینک‌ها",favoritesOnly?PURPLE:soft,favoritesOnly?Color.WHITE:ink,()->{favoritesOnly=!favoritesOnly;screen();}));space(filters,8);
        addWeight(filters,button(category.isEmpty()?"دسته‌بندی ▾":category+" ▾",soft,ink,this::chooseCategory));root.addView(filters);gap(root,10);
        filterLabel=txt("",12,muted,false);root.addView(filterLabel);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);list=column();list.setPadding(0,dp(8),0,dp(12));scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));render();
    }
    private EditText field(String hint,String value,boolean url){
        EditText e=new EditText(this);e.setTypeface(regular);e.setTextSize(15);e.setTextColor(ink);e.setHintTextColor(muted);e.setHint(hint);e.setText(value);e.setSingleLine(true);e.setPadding(dp(14),dp(10),dp(14),dp(10));e.setMinHeight(dp(49));e.setBackground(shape(card,13,line));
        if(url){e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);e.setTextDirection(View.TEXT_DIRECTION_LTR);e.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);}
        return e;
    }
    private String norm(String x){return x.toLowerCase(Locale.ROOT).replace('ي','ی').replace('ك','ک').trim();}
    private void render(){
        if(list==null)return;list.removeAllViews();count.setText(fa(links.size())+" لینک ذخیره‌شده");
        ArrayList<Link> visible=new ArrayList<>();
        for(Link l:links)if((!favoritesOnly||l.favorite)&&(category.isEmpty()||category.equals(l.category))&&norm(l.name+" "+l.url+" "+l.category).contains(norm(query)))visible.add(l);
        Collections.sort(visible,(a,b)->Boolean.compare(b.favorite,a.favorite));filterLabel.setText(fa(visible.size())+" مورد در کتابخانه");
        if(visible.isEmpty()){
            LinearLayout empty=column();empty.setPadding(dp(20),dp(35),dp(20),dp(35));empty.setBackground(shape(card,18,line));
            TextView t=txt("◈",36,PURPLE,true);t.setGravity(Gravity.CENTER);empty.addView(t);
            t=txt(links.isEmpty()?"هنوز لینکی ثبت نشده":"نتیجه‌ای پیدا نشد",17,ink,true);t.setGravity(Gravity.CENTER);empty.addView(t);gap(empty,6);
            t=txt("لینک‌های مهم خود را ثبت و به آسانی پیدا کنید.",13,muted,false);t.setGravity(Gravity.CENTER);empty.addView(t);list.addView(empty);return;
        }
        int[] tones={0xff7055d7,0xff127f83,0xffbf7039,0xff4b72cb,0xffb34f87};
        for(Link l:visible){
            LinearLayout panel=column();panel.setPadding(dp(14),dp(13),dp(14),dp(12));panel.setBackground(shape(card,18,line));
            LinearLayout head=row();String host=Uri.parse(l.url).getHost();if(host==null)host=l.url;
            int color=tones[Math.floorMod(host.hashCode(),tones.length)];
            TextView symbol=txt("↗",25,Color.WHITE,true);symbol.setGravity(Gravity.CENTER);symbol.setBackground(shape(color,14,0));head.addView(symbol,new LinearLayout.LayoutParams(dp(48),dp(48)));space(head,12);
            LinearLayout info=column();TextView name=txt(l.name,17,ink,true);name.setMaxLines(2);info.addView(name);
            TextView address=txt(host,12,muted,false);address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setMaxLines(1);address.setEllipsize(TextUtils.TruncateAt.END);info.addView(address);
            if(!l.category.isEmpty())info.addView(txt(l.category,11,PURPLE,true));addWeight(head,info);info.setOnClickListener(v->open(l));
            head.addView(button(l.favorite?"★":"☆",soft,l.favorite?0xffe0a124:muted,()->{l.favorite=!l.favorite;if(!save()){l.favorite=!l.favorite;}render();}));panel.addView(head);gap(panel,12);
            LinearLayout actions=row();addWeight(actions,button("ورود به سایت ↗",PURPLE,Color.WHITE,()->open(l)));space(actions,6);
            actions.addView(button("کپی",soft,ink,()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(l.name,l.url));toast("لینک کپی شد");}));space(actions,6);
            actions.addView(button("⋮",soft,ink,()->itemMenu(l)));panel.addView(actions);list.addView(panel);gap(list,9);
        }
    }
    private String url(String input){
        String s=input.trim();if(s.isEmpty()||s.matches(".*\\s.*"))throw new IllegalArgumentException("نشانی معتبر وارد کنید");
        if(!s.matches("(?i)^https?://.*")){if(s.contains("://")||s.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")&&!s.matches("^[a-zA-Z0-9.-]+:[0-9]+(/.*)?$"))throw new IllegalArgumentException("فقط HTTP و HTTPS");s="https://"+s;}
        Uri u=Uri.parse(s);if(u.getHost()==null||u.getHost().isEmpty()||u.getUserInfo()!=null)throw new IllegalArgumentException("نشانی معتبر وارد کنید");return s;
    }
    private void open(Link l){try{Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url(l.url)));i.addCategory(Intent.CATEGORY_BROWSABLE);startActivity(i);}catch(Exception e){toast("مرورگر مناسب پیدا نشد");}}
    private void edit(Link existing,String prefill){
        LinearLayout form=column();form.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);form.setPadding(dp(22),dp(12),dp(22),dp(8));
        EditText name=field("نام لینک",existing==null?"":existing.name,false), address=field("https://example.com",existing==null?prefill:existing.url,true), cat=field("دسته‌بندی (اختیاری)",existing==null?"":existing.category,false);
        form.addView(txt("نام",12,muted,true));form.addView(name);gap(form,10);form.addView(txt("نشانی اینترنتی",12,muted,true));form.addView(address);gap(form,10);form.addView(txt("دسته‌بندی",12,muted,true));form.addView(cat);
        AlertDialog dialog=new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(existing==null?"افزودن لینک":"ویرایش لینک").setView(form).setNegativeButton("انصراف",null).setPositiveButton("ذخیره",null).create();
        dialog.setOnShowListener(v->{dialog.getButton(-1).setTypeface(bold);dialog.getButton(-2).setTypeface(regular);dialog.getButton(-1).setOnClickListener(w->{
            try{String n=name.getText().toString().trim();if(n.isEmpty())throw new IllegalArgumentException("نام لینک را وارد کنید");String u=url(address.getText().toString());Link next=new Link(n,u);next.category=cat.getText().toString().trim();int pos=existing==null?-1:links.indexOf(existing);
            if(pos>=0){next.id=existing.id;next.favorite=existing.favorite;links.set(pos,next);}else links.add(0,next);
            if(!save()){if(pos>=0)links.set(pos,existing);else links.remove(next);return;}dialog.dismiss();query="";category="";favoritesOnly=false;screen();toast("لینک ذخیره شد");
            }catch(Exception e){address.setError(e.getMessage());}
        });});dialog.show();
    }
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    private void chooseCategory(){TreeSet<String> cats=new TreeSet<>();for(Link l:links)if(!l.category.isEmpty())cats.add(l.category);ArrayList<String> values=new ArrayList<>();values.add("همه دسته‌ها");values.addAll(cats);dialog().setTitle("دسته‌بندی").setItems(values.toArray(new String[0]),(d,n)->{category=n==0?"":values.get(n);screen();}).show();}
    private void itemMenu(Link l){dialog().setTitle(l.name).setItems(new String[]{"ویرایش","اشتراک‌گذاری","حذف"},(d,n)->{
        if(n==0)edit(l,"");if(n==1){Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,l.name+"\n"+l.url);startActivity(Intent.createChooser(i,"اشتراک‌گذاری"));}
        if(n==2)dialog().setMessage("این لینک حذف شود؟").setNegativeButton("انصراف",null).setPositiveButton("حذف",(x,y)->{int pos=links.indexOf(l);links.remove(l);if(!save())links.add(pos,l);render();}).show();
    }).show();}
    private JSONArray json() throws JSONException{JSONArray a=new JSONArray();for(Link l:links)a.put(l.json());return a;}
    private boolean save(){if(damaged){toast("ابتدا پشتیبان را بازیابی کنید");return false;}try{if(getSharedPreferences(STORE,0).edit().putString("links",json().toString()).commit())return true;}catch(Exception ignored){}toast("ذخیره ناموفق بود");return false;}
    private ArrayList<Link> parse(String text)throws Exception{
        Object o=new JSONTokener(text).nextValue();JSONArray a=o instanceof JSONArray?(JSONArray)o:((JSONObject)o).getJSONArray("links");if(a.length()>20000)throw new IOException("فایل بسیار بزرگ است");ArrayList<Link> result=new ArrayList<>();
        for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);String n=j.getString("name").trim();if(n.isEmpty())throw new IOException("نام خالی");Link l=new Link(n,url(j.getString("url")));l.category=j.optString("category","");l.favorite=j.optBoolean("favorite",false);result.add(l);}return result;
    }
    private void menu(){dialog().setTitle("مدیریت لینک‌یار").setItems(new String[]{"پشتیبان‌گیری","بازیابی پشتیبان","درباره برنامه"},(d,n)->{
        if(n==0){if(damaged){toast("اطلاعات قابل خواندن نیست");return;}startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"linkyar-backup.json"),EXPORT);}
        if(n==1)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),IMPORT);
        if(n==2){String license="Vazirmatn — SIL Open Font License 1.1";try(InputStream in=getAssets().open("OFL.txt")){license=read(in);}catch(Exception ignored){}dialog().setTitle("لینک‌یار PRO • ۱.۰").setMessage("مدیریت آفلاین لینک‌ها\n\n"+license).setPositiveButton("بستن",null).show();}
    }).show();}
    private String read(InputStream in)throws IOException{if(in==null)throw new IOException("فایل قابل خواندن نیست");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>10*1024*1024)throw new IOException("حجم فایل زیاد است");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        try{if(request==EXPORT){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException();out.write(new JSONObject().put("version",1).put("links",json()).toString(2).getBytes(StandardCharsets.UTF_8));}toast("پشتیبان ذخیره شد");}
        if(request==IMPORT){ArrayList<Link> imported;try(InputStream in=getContentResolver().openInputStream(uri)){imported=parse(read(in));}dialog().setTitle("بازیابی پشتیبان").setMessage(fa(imported.size())+" لینک یافت شد. با فهرست فعلی ادغام شوند؟").setNegativeButton("انصراف",null).setPositiveButton("بازیابی",(d,n)->{
            ArrayList<Link> previous=new ArrayList<>(links);boolean wasDamaged=damaged;HashSet<String> keys=new HashSet<>();for(Link l:links)keys.add(l.name+"\n"+l.url);for(Link l:imported)if(keys.add(l.name+"\n"+l.url))links.add(l);damaged=false;if(!save()){links.clear();links.addAll(previous);damaged=wasDamaged;}else toast("بازیابی انجام شد");screen();
        }).show();}
        }catch(Exception e){toast("عملیات ناموفق: "+(e.getMessage()==null?"خطای فایل":e.getMessage()));}
    }
}
