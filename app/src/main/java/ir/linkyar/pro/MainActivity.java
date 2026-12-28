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
    private static final int PURPLE=0xff07866c;
    private final ArrayList<Link> links=new ArrayList<>();
    private boolean dark=false, favoritesOnly=false, damaged=false;
    private int sortMode=0;
    private final String[] sortLabels={"جدیدترین","نام (الفبا)","بیشترین استفاده","آخرین استفاده"};
    private String query="";
    private final android.os.Handler searchHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable searchRender=this::render;
    private TextView modeButton;
    private LinearLayout root;
    private ListView list;
    private final ArrayList<Link> visible=new ArrayList<>();
    private BaseAdapter adapter;
    private TextView count, filterLabel;
    private Typeface regular, bold;
    private int bg, card, ink, muted, line, soft;
    static class Link {
        String id=UUID.randomUUID().toString(), name, url, category="", tags="", notes="";
        boolean favorite, pinned;
        String searchCache=null;
        long createdAt=System.currentTimeMillis(), lastOpened=0;
        int opens=0;
        Link(String n,String u){name=n;url=u;}
        JSONObject json() throws JSONException {
            return new JSONObject().put("id",id).put("name",name).put("url",url).put("category",category).put("favorite",favorite).put("pinned",pinned).put("tags",tags).put("notes",notes).put("createdAt",createdAt).put("lastOpened",lastOpened).put("opens",opens);
        }
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        try {regular=Typeface.createFromAsset(getAssets(),"Vazirmatn-Regular.ttf");bold=Typeface.createFromAsset(getAssets(),"Vazirmatn-Bold.ttf");}
        catch(Exception e){regular=Typeface.DEFAULT;bold=Typeface.DEFAULT_BOLD;}
        dark=getSharedPreferences(STORE,0).getBoolean("dark",(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        if(!getSharedPreferences(STORE,0).contains("dark"))getSharedPreferences(STORE,0).edit().putBoolean("dark",dark).apply();
        try {links.addAll(parse(getSharedPreferences(STORE,0).getString("links","[]")));}
        catch(Exception e){damaged=true;toast("اطلاعات قبلی قابل خواندن نیست؛ ابتدا پشتیبان بازیابی کنید.");}
        sortMode=Math.max(0,Math.min(sortLabels.length-1,getSharedPreferences(STORE,0).getInt("sort",0)));
        screen();
        if(b==null) handleShared(getIntent());
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleShared(i);}
    private void handleShared(Intent i){
        if(i==null||!Intent.ACTION_SEND.equals(i.getAction()))return;
        String shared=i.getStringExtra(Intent.EXTRA_TEXT);
        if(shared!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)https?://[^\\s]+").matcher(shared);
            if(m.find())edit(null,m.group());else edit(null,shared.trim());}

    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String fa(int n){return String.format(new Locale("fa","IR"),"%d",n);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void palette(){
        bg=dark?0xff101e1b:0xfff1f7f4; card=dark?0xff1a3029:Color.WHITE;
        ink=dark?0xffe6f4ed:0xff173b30; muted=dark?0xffa4c7b9:0xff527267;
        line=dark?0xff355246:0xffdcebe3; soft=dark?0xff274638:0xffdff2e9;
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
        searchHandler.removeCallbacks(searchRender);
        palette();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root=column();root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(bg);root.setPadding(dp(12),dp(8),dp(12),dp(7));setContentView(root);
        LinearLayout bar=row();LinearLayout branding=column();branding.addView(txt("لینک‌یار PRO",22,ink,true));count=txt("",11,muted,false);branding.addView(count);addWeight(bar,branding);
        TextView theme=compactAction(dark?"☀":"☾","تغییر پوسته",ink,()->{dark=!dark;getSharedPreferences(STORE,0).edit().putBoolean("dark",dark).apply();screen();});bar.addView(theme,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView menuButton=compactAction("⋮","تنظیمات",ink,this::menu);bar.addView(menuButton,new LinearLayout.LayoutParams(dp(44),dp(44)));root.addView(bar);gap(root,8);
        LinearLayout primary=row();addWeight(primary,button("＋ لینک جدید",PURPLE,Color.WHITE,()->edit(null,"")));space(primary,7);
        addWeight(primary,button("حساب‌های گوگل",soft,ink,()->startActivity(new Intent(this,GoogleAccountsActivity.class))));root.addView(primary);gap(root,7);
        LinearLayout searchRow=row();EditText search=field("جست‌وجوی لینک…",query,false);search.setMinHeight(dp(44));search.setSingleLine(true);searchRow.addView(search,new LinearLayout.LayoutParams(0,dp(44),1));space(searchRow,5);
        TextView quick=compactAction("↗","باز کردن نشانی بدون ذخیره",PURPLE,this::openAddress);quick.setBackground(shape(soft,12,0));searchRow.addView(quick,new LinearLayout.LayoutParams(dp(44),dp(44)));root.addView(searchRow);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();searchHandler.removeCallbacks(searchRender);searchHandler.postDelayed(searchRender,110);}public void afterTextChanged(Editable e){}});
        gap(root,6);LinearLayout filters=row();
        TextView favorites=button(favoritesOnly?"★ منتخب‌ها":"☆ همه لینک‌ها",favoritesOnly?PURPLE:soft,favoritesOnly?Color.WHITE:ink,()->{favoritesOnly=!favoritesOnly;screen();});favorites.setTextSize(12);addWeight(filters,favorites);space(filters,6);
        TextView sort=button(sortLabels[sortMode]+" ▾",soft,ink,this::chooseSort);sort.setTextSize(12);addWeight(filters,sort);space(filters,6);
        modeButton=button(modeLabel(),soft,ink,this::chooseMode);modeButton.setTextSize(12);filters.addView(modeButton);root.addView(filters);
        gap(root,5);filterLabel=txt("",11,muted,false);root.addView(filterLabel);
        list=new ListView(this);list.setDivider(null);list.setDividerHeight(dp(5));list.setPadding(0,dp(4),0,dp(7));list.setClipToPadding(false);list.setCacheColorHint(Color.TRANSPARENT);list.setItemsCanFocus(true);
        adapter=new BaseAdapter(){public int getCount(){return visible.size();}public Object getItem(int i){return visible.get(i);}public long getItemId(int i){return i;}public View getView(int i,View old,android.view.ViewGroup parent){LinkCard v=old instanceof LinkCard?(LinkCard)old:new LinkCard();v.bind(visible.get(i));return v;}};
        list.setAdapter(adapter);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));root.setFocusableInTouchMode(true);root.requestFocus();render();
    }
    private TextView compactAction(String label,String desc,int color,Runnable action){
        TextView t=txt(label,21,color,true);t.setGravity(Gravity.CENTER);t.setContentDescription(desc);t.setClickable(true);t.setFocusable(true);
        t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),shape(Color.TRANSPARENT,12,0),shape(Color.WHITE,12,0)));t.setOnClickListener(v->action.run());return t;
    }
    private String modeLabel(){return BrowserRoutes.CHROME.equals(BrowserRoutes.mode(this))?"Chrome ▾":"داخلی ▾";}
    private void chooseMode(){
        int selected=BrowserRoutes.CHROME.equals(BrowserRoutes.mode(this))?0:1;
        dialog().setTitle("روش باز کردن لینک").setSingleChoiceItems(new String[]{"Chrome درون‌برنامه‌ای (ورودهای قبلی)","مرورگر داخلی (نشست جدا)"},selected,(d,n)->{
            BrowserRoutes.prefs(this).edit().putString(BrowserRoutes.MODE,n==0?BrowserRoutes.CHROME:BrowserRoutes.INTERNAL).apply();
            if(modeButton!=null)modeButton.setText(modeLabel());d.dismiss();
        }).setNegativeButton("بستن",null).show();
    }
    private void openAddress(){
        EditText addr=field("https://example.com","",true);
        LinearLayout box=column();box.setPadding(dp(18),dp(8),dp(18),dp(5));box.addView(addr);
        AlertDialog d=dialog().setTitle("باز کردن نشانی").setView(box).setNegativeButton("انصراف",null).setNeutralButton("چسباندن",null).setPositiveButton("باز کردن",null).create();
        d.setOnShowListener(v->{
            d.getButton(-3).setOnClickListener(w->{String pasted=clipboardUrl();if(!pasted.isEmpty())addr.setText(pasted);});
            d.getButton(-1).setOnClickListener(w->{try{String value=BrowserRoutes.normalize(addr.getText().toString());if(BrowserRoutes.openPreferred(this,value))d.dismiss();}catch(Exception e){addr.setError("نشانی معتبر وارد کنید");}});
        });d.show();
    }
    private String clipboardUrl(){
        try{
            android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            if(cm!=null&&cm.hasPrimaryClip()&&cm.getPrimaryClip()!=null&&cm.getPrimaryClip().getItemCount()>0){
                CharSequence raw=cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if(raw!=null){String text=raw.toString().trim();java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)https?://[^\\s]+").matcher(text);if(m.find())text=m.group();return BrowserRoutes.normalize(text);}
            }
        }catch(Exception ignored){}toast("نشانی معتبری در کلیپ‌بورد نیست");return "";
    }
    private EditText field(String hint,String value,boolean url){
        EditText e=new EditText(this);e.setTypeface(regular);e.setTextSize(15);e.setTextColor(ink);e.setHintTextColor(muted);e.setHint(hint);e.setText(value);e.setSingleLine(true);e.setPadding(dp(14),dp(10),dp(14),dp(10));e.setMinHeight(dp(49));e.setBackground(shape(card,13,line));
        if(url){e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);e.setTextDirection(View.TEXT_DIRECTION_LTR);e.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);}
        return e;
    }
    private String norm(String x){
        String n=x.toLowerCase(Locale.ROOT).replace('ي','ی').replace('ى','ی').replace('ك','ک').replace('‌',' ').replace("ـ","");
        n=java.text.Normalizer.normalize(n,java.text.Normalizer.Form.NFKD).replaceAll("\\p{M}+","");
        StringBuilder b=new StringBuilder();for(char c:n.toCharArray()){int digit=Character.digit(c,10);b.append(digit>=0?(char)('0'+digit):c);}
        return b.toString().trim().replaceAll("\\s+"," ");
    }
    private boolean matches(Link l,String q){
        if(q.isEmpty())return true;if(l.searchCache==null)l.searchCache=norm(l.name+" "+l.url+" "+l.tags+" "+l.notes);String text=l.searchCache;
        for(String word:q.split(" ")){if(text.contains(word))continue;
            if(word.length()<4)return false;
            boolean found=false;for(String candidate:text.split("[^\\p{L}\\p{N}]+"))if(distanceAtMostOne(word,candidate)){found=true;break;}
            if(!found)return false;
        }return true;
    }
    private boolean distanceAtMostOne(String a,String b){
        if(Math.abs(a.length()-b.length())>1)return false;int i=0,j=0,d=0;
        while(i<a.length()&&j<b.length()){if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}if(++d>1)return false;if(a.length()>=b.length())i++;if(b.length()>=a.length())j++;}
        return d+(a.length()-i)+(b.length()-j)<=1;
    }
    private void render(){
        if(list==null)return;count.setText(fa(links.size())+" لینک ذخیره‌شده");visible.clear();String q=norm(query);
        for(Link l:links)if((!favoritesOnly||l.favorite)&&matches(l,q))visible.add(l);
        Collections.sort(visible,(a,b)->{
            int pin=Boolean.compare(b.pinned,a.pinned);if(pin!=0)return pin;
            int fav=Boolean.compare(b.favorite,a.favorite);if(fav!=0)return fav;
            if(sortMode==1)return norm(a.name).compareTo(norm(b.name));
            if(sortMode==2)return Integer.compare(b.opens,a.opens);
            if(sortMode==3)return Long.compare(b.lastOpened,a.lastOpened);
            return Long.compare(b.createdAt,a.createdAt);
        });
        filterLabel.setText(fa(visible.size())+" لینک"+(visible.isEmpty()?(links.isEmpty()?" • از لینک جدید شروع کنید":" • نتیجه‌ای یافت نشد"):""));adapter.notifyDataSetChanged();
    }
    private void chooseSort(){dialog().setTitle("مرتب‌سازی").setSingleChoiceItems(sortLabels,sortMode,(d,n)->{sortMode=n;getSharedPreferences(STORE,0).edit().putInt("sort",n).apply();d.dismiss();screen();}).show();}
    private final class LinkCard extends LinearLayout {
        private final TextView symbol,name,address,fav,more;
        private Link current;
        LinkCard(){
            super(MainActivity.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setLayoutDirection(View.LAYOUT_DIRECTION_RTL);setPadding(dp(8),dp(5),dp(5),dp(5));setMinimumHeight(dp(62));
            setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),shape(card,14,line),null));
            symbol=txt("",17,Color.WHITE,true);symbol.setGravity(Gravity.CENTER);addView(symbol,new LinearLayout.LayoutParams(dp(39),dp(39)));space(this,8);
            LinearLayout info=column();name=txt("",14,ink,true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);info.addView(name);
            address=txt("",11,muted,false);address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);address.setSingleLine(true);address.setEllipsize(TextUtils.TruncateAt.END);info.addView(address);
            addWeight(this,info);info.setOnClickListener(v->{if(current!=null)open(current);});
            fav=compactAction("☆","علاقه‌مندی",muted,()->{if(current!=null){current.favorite=!current.favorite;if(!save())current.favorite=!current.favorite;render();}});addView(fav,new LinearLayout.LayoutParams(dp(43),dp(44)));
            more=compactAction("⋮","گزینه‌های لینک",muted,()->{if(current!=null)itemMenu(current);});addView(more,new LinearLayout.LayoutParams(dp(40),dp(44)));
            setOnClickListener(v->{if(current!=null)open(current);});setOnLongClickListener(v->{if(current!=null)itemMenu(current);return true;});
        }
        void bind(Link l){
            current=l;String host=Uri.parse(l.url).getHost();if(host==null)host=l.url;
            int[] tones={0xff07866c,0xff127f83,0xffa66b3c,0xff4b72cb,0xffa34f87};
            String mark=host.replaceFirst("(?i)^www\\.","");String initial=mark.isEmpty()?"↗":mark.substring(0,1).toUpperCase(Locale.ROOT);
            symbol.setText(initial);symbol.setBackground(shape(tones[Math.floorMod(host.hashCode(),tones.length)],11,0));
            name.setText((l.pinned?"◆ ":"")+l.name);address.setText(l.url.replaceFirst("(?i)^https?://",""));
            fav.setText(l.favorite?"★":"☆");fav.setTextColor(l.favorite?0xffd99b26:muted);fav.setContentDescription(l.favorite?"برداشتن از علاقه‌مندی‌ها":"افزودن به علاقه‌مندی‌ها");
            setContentDescription(l.name+"، "+host);more.setContentDescription("گزینه‌های "+l.name);
        }
    }
    private String url(String input){return BrowserRoutes.normalize(input);}
    private String urlKey(String value){Uri u=Uri.parse(value);String host=u.getHost();String scheme=u.getScheme();String path=u.getEncodedPath();return (scheme==null?"":scheme.toLowerCase(Locale.ROOT))+"://"+(host==null?"":host.toLowerCase(Locale.ROOT))+(u.getPort()==-1?"":":"+u.getPort())+(path==null||path.isEmpty()?"/":path)+(u.getEncodedQuery()==null?"":"?"+u.getEncodedQuery())+(u.getEncodedFragment()==null?"":"#"+u.getEncodedFragment());}
    private void recordOpen(Link l){
        int prev=l.opens;long previous=l.lastOpened;l.opens=prev==Integer.MAX_VALUE?prev:prev+1;l.lastOpened=System.currentTimeMillis();if(!save()){l.opens=prev;l.lastOpened=previous;}render();
    }
    private void open(Link l){if(BrowserRoutes.openPreferred(this,l.url))recordOpen(l);}
    private void openChrome(Link l){if(BrowserRoutes.openChrome(this,Uri.parse(l.url)))recordOpen(l);else BrowserRoutes.chromeRequired(this);}
    private void openInternal(Link l){if(BrowserRoutes.openInternal(this,Uri.parse(l.url)))recordOpen(l);}
    private void copyLink(Link l){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(l.name,l.url));toast("لینک کپی شد");}
    private void edit(Link existing,String prefill){
        LinearLayout form=column();form.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);form.setPadding(dp(22),dp(12),dp(22),dp(8));
        String suggested="";if(existing==null&&!prefill.isEmpty()){try{String host=Uri.parse(url(prefill)).getHost();if(host!=null)suggested=host;}catch(Exception ignored){}}
        EditText name=field("نام لینک",existing==null?suggested:existing.name,false), address=field("https://example.com",existing==null?prefill:existing.url,true);
        EditText tags=field("برچسب‌ها (اختیاری)",existing==null?"":existing.tags,false),notes=field("یادداشت (اختیاری)",existing==null?"":existing.notes,false);notes.setSingleLine(false);notes.setMinLines(2);
        form.addView(txt("نام",12,muted,true));form.addView(name);gap(form,10);form.addView(txt("نشانی اینترنتی",12,muted,true));form.addView(address);gap(form,10);form.addView(txt("برچسب",12,muted,true));form.addView(tags);gap(form,10);form.addView(txt("یادداشت",12,muted,true));form.addView(notes);
        ScrollView formScroll=new ScrollView(this);formScroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(existing==null?"افزودن لینک":"ویرایش لینک").setView(formScroll).setNegativeButton("انصراف",null).setPositiveButton("ذخیره",null).create();
        dialog.setOnShowListener(v->{dialog.getButton(-1).setTypeface(bold);dialog.getButton(-2).setTypeface(regular);dialog.getButton(-1).setOnClickListener(w->{
            try{String n=name.getText().toString().trim();if(n.isEmpty())throw new IllegalArgumentException("نام لینک را وارد کنید");String u=url(address.getText().toString());for(Link other:links)if(other!=existing&&urlKey(other.url).equals(urlKey(u)))throw new IllegalArgumentException("این نشانی قبلاً ثبت شده است");
            Link next=new Link(n,u);next.category=existing==null?"":existing.category;next.tags=tags.getText().toString().trim();next.notes=notes.getText().toString().trim();int pos=existing==null?-1:links.indexOf(existing);
            if(pos>=0){next.id=existing.id;next.favorite=existing.favorite;next.pinned=existing.pinned;next.createdAt=existing.createdAt;next.lastOpened=existing.lastOpened;next.opens=existing.opens;links.set(pos,next);}else links.add(0,next);
            if(!save()){if(pos>=0)links.set(pos,existing);else links.remove(next);return;}dialog.dismiss();query="";favoritesOnly=false;screen();toast("لینک ذخیره شد");
            }catch(Exception e){address.setError(e.getMessage());}
        });});dialog.show();
    }
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    private void itemMenu(Link l){dialog().setTitle(l.name).setItems(new String[]{"باز کردن با Chrome","باز کردن در مرورگر داخلی","ویرایش","کپی نشانی","اشتراک‌گذاری",l.pinned?"برداشتن سنجاق":"سنجاق کردن","حذف"},(d,n)->{
        if(n==0)openChrome(l);if(n==1)openInternal(l);if(n==2)edit(l,"");if(n==3)copyLink(l);
        if(n==4){Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,l.name+"\n"+l.url);startActivity(Intent.createChooser(i,"اشتراک‌گذاری"));}
        if(n==5){l.pinned=!l.pinned;if(!save())l.pinned=!l.pinned;render();}
        if(n==6)dialog().setMessage("این لینک حذف شود؟").setNegativeButton("انصراف",null).setPositiveButton("حذف",(x,y)->{int pos=links.indexOf(l);links.remove(l);if(!save())links.add(pos,l);render();}).show();
    }).show();}
    private JSONArray json() throws JSONException{JSONArray a=new JSONArray();for(Link l:links)a.put(l.json());return a;}
    private boolean save(){if(damaged){toast("ابتدا پشتیبان را بازیابی کنید");return false;}try{if(getSharedPreferences(STORE,0).edit().putString("links",json().toString()).commit())return true;}catch(Exception ignored){}toast("ذخیره ناموفق بود");return false;}
    private ArrayList<Link> parse(String text)throws Exception{
        Object o=new JSONTokener(text).nextValue();JSONArray a=o instanceof JSONArray?(JSONArray)o:((JSONObject)o).getJSONArray("links");if(a.length()>20000)throw new IOException("فایل بسیار بزرگ است");ArrayList<Link> result=new ArrayList<>();HashSet<String> ids=new HashSet<>();
        for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);String n=j.getString("name").trim();if(n.isEmpty())throw new IOException("نام خالی");Link l=new Link(n,url(j.getString("url")));l.category=j.optString("category","");l.favorite=j.optBoolean("favorite",false);l.pinned=j.optBoolean("pinned",false);l.tags=j.optString("tags","");l.notes=j.optString("notes","");l.createdAt=j.optLong("createdAt",0);l.lastOpened=j.optLong("lastOpened",0);l.opens=Math.max(0,j.optInt("opens",0));String id=j.optString("id","");if(!id.isEmpty()&&ids.add(id))l.id=id;else ids.add(l.id);result.add(l);}return result;
    }
    private void menu(){dialog().setTitle("تنظیمات لینک‌یار").setItems(new String[]{"روش باز کردن لینک‌ها","حساب‌های گوگل","ثبت لینک از کلیپ‌بورد","پشتیبان‌گیری","بازیابی پشتیبان","درباره برنامه"},(d,n)->{
        if(n==0)chooseMode();
        if(n==1)startActivity(new Intent(this,GoogleAccountsActivity.class));
        if(n==2){String value=clipboardUrl();if(!value.isEmpty())edit(null,value);}
        if(n==3){if(damaged){toast("اطلاعات قابل خواندن نیست");return;}startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"linkyar-v2-backup.json"),EXPORT);}
        if(n==4)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),IMPORT);
        if(n==5){String license="Vazirmatn — SIL Open Font License 1.1";try(InputStream in=getAssets().open("OFL.txt")){license=read(in);}catch(Exception ignored){}dialog().setTitle("لینک‌یار PRO • ۲.۱").setMessage("مدیریت لینک‌ها و مرورگر درون‌برنامه‌ای\nنشست‌های ورود Chrome جدا از مرورگر داخلی نگهداری می‌شوند.\n\n"+license).setPositiveButton("بستن",null).show();}
    }).show();}
    @Override protected void onDestroy(){searchHandler.removeCallbacks(searchRender);super.onDestroy();}
    private String read(InputStream in)throws IOException{if(in==null)throw new IOException("فایل قابل خواندن نیست");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>10*1024*1024)throw new IOException("حجم فایل زیاد است");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        try{if(request==EXPORT){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException();out.write(new JSONObject().put("version",2).put("links",json()).toString(2).getBytes(StandardCharsets.UTF_8));}toast("پشتیبان ذخیره شد");}
        if(request==IMPORT){ArrayList<Link> imported;try(InputStream in=getContentResolver().openInputStream(uri)){imported=parse(read(in));}dialog().setTitle("بازیابی پشتیبان").setMessage(fa(imported.size())+" لینک یافت شد. با فهرست فعلی ادغام شوند؟").setNegativeButton("انصراف",null).setPositiveButton("بازیابی",(d,n)->{
            ArrayList<Link> previous=new ArrayList<>(links);boolean wasDamaged=damaged;HashSet<String> keys=new HashSet<>();for(Link l:links)keys.add(urlKey(l.url));HashSet<String> existingIds=new HashSet<>();for(Link l:links)existingIds.add(l.id);for(Link l:imported)if(keys.add(urlKey(l.url))){if(!existingIds.add(l.id)){l.id=UUID.randomUUID().toString();existingIds.add(l.id);}links.add(l);}damaged=false;if(!save()){links.clear();links.addAll(previous);damaged=wasDamaged;}else toast("بازیابی انجام شد");screen();
        }).show();}
        }catch(Exception e){toast("عملیات ناموفق: "+(e.getMessage()==null?"خطای فایل":e.getMessage()));}
    }
}
