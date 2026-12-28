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
    private static final String USAGE="linkyar_usage_v2";
    private final ArrayList<Link> links=new ArrayList<>();
    private boolean dark=false, favoritesOnly=false, damaged=false;
    private int sortMode=0;
    private final String[] sortLabels={"جدیدترین","نام (الفبا)","بیشترین استفاده","آخرین استفاده"};
    private String query="";
    private final android.os.Handler searchHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable searchRender=this::render;
    private TextView allChip,favoriteChip,sortChip;
    private LinearLayout recovery;
    private TextView recoveryLabel;
    private ChromeSession browserSession;
    private FaviconCache favicon;
    private boolean gridMode=false,orderDirty=true;
    private ImageButton layoutToggle;
    private LinearLayout root;
    private AbsListView list;
    private final ArrayList<Link> ordered=new ArrayList<>();
    private final ArrayList<Link> visible=new ArrayList<>();
    private BaseAdapter adapter;
    private TextView count, filterLabel;
    private Typeface regular, bold;
    private int bg, card, ink, muted, line, soft;
    static class Link {
        String id=UUID.randomUUID().toString(), name, url, category="", tags="", notes="";
        boolean favorite, pinned;
        String searchCache=null, sortCache=null;
        String[] tokenCache;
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
        SharedPreferences settings=getSharedPreferences(STORE,0);
        if(settings.contains("google_email_hints")||settings.contains("preferred_google_email")||settings.contains("browser_mode"))
            settings.edit().remove("google_email_hints").remove("preferred_google_email").remove("browser_mode").apply();
        try {links.addAll(parse(getSharedPreferences(STORE,0).getString("links","[]")));}
        catch(Exception e){damaged=true;toast("اطلاعات قبلی قابل خواندن نیست؛ ابتدا پشتیبان بازیابی کنید.");}
        sortMode=Math.max(0,Math.min(sortLabels.length-1,getSharedPreferences(STORE,0).getInt("sort",0)));
        SharedPreferences usage=getSharedPreferences(USAGE,0);
        for(Link l:links){l.opens=Math.max(0,usage.getInt(l.id+":opens",l.opens));l.lastOpened=usage.getLong(l.id+":last",l.lastOpened);}
        browserSession=new ChromeSession(this,this::refreshRecovery);
        gridMode=settings.getBoolean("grid_mode",false);
        favicon=new FaviconCache(this,settings.getBoolean("site_icons",true));
        if(!damaged)publishWidget();
        screen();
        if(b==null) handleShared(getIntent());
    }
    @Override protected void onResume(){super.onResume();if(browserSession!=null)browserSession.connect();if(favicon!=null)favicon.setActive(true);if(adapter!=null)adapter.notifyDataSetChanged();refreshRecovery();}
    @Override protected void onPause(){if(favicon!=null)favicon.setActive(false);super.onPause();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleShared(i);}
    private void handleShared(Intent i){
        if(i==null)return;
        if(LinkWidgetProvider.ADD_LINK.equals(i.getAction())){setIntent(new Intent(this,MainActivity.class).setAction(Intent.ACTION_MAIN));root.post(()->edit(null,""));return;}
        if(LinkWidgetProvider.OPEN_LINK.equals(i.getAction())){
            String id=i.getStringExtra(LinkWidgetProvider.LINK_ID);
            setIntent(new Intent(this,MainActivity.class).setAction(Intent.ACTION_MAIN));
            for(Link l:links)if(l.id.equals(id)){root.post(()->{if(!isFinishing())open(l);});return;}
            toast("این لینک دیگر در کتابخانه موجود نیست");return;
        }
        if(!Intent.ACTION_SEND.equals(i.getAction()))return;
        String shared=i.getStringExtra(Intent.EXTRA_TEXT);
        if(shared!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)https?://[^\\s]+").matcher(shared);
            if(m.find())edit(null,m.group());else edit(null,shared.trim());}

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
        TextView v=txt(s,13,textColor,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(10),dp(8),dp(10),dp(8));v.setMinHeight(dp(44));v.setBackground(ripple(color,12,0));v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w->action.run());return v;
    }
    private android.graphics.drawable.RippleDrawable ripple(int color,int radius,int border){return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x22ffffff:0x227055d7),shape(color,radius,border),shape(Color.WHITE,radius,0));}
    private ImageButton iconButton(String glyph,String description,int color,int fill,Runnable action){
        ImageButton b=new ImageButton(this);b.setImageDrawable(new Glyph(glyph,color,dp(22)));b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setPadding(dp(10),dp(10),dp(10),dp(10));b.setBackground(ripple(fill,12,0));b.setContentDescription(description);b.setFocusable(true);b.setOnClickListener(v->action.run());return b;
    }
    private void screen(){
        searchHandler.removeCallbacks(searchRender);
        palette();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root=column();root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(bg);root.setPadding(dp(14),dp(8),dp(14),dp(6));setContentView(root);

        LinearLayout bar=row();
        ImageView logo=new ImageView(this);logo.setImageResource(getApplicationInfo().icon);logo.setScaleType(ImageView.ScaleType.CENTER_CROP);logo.setBackground(shape(soft,12,0));logo.setClipToOutline(true);bar.addView(logo,new LinearLayout.LayoutParams(dp(42),dp(42)));space(bar,9);
        LinearLayout branding=column();branding.addView(txt("لینک‌یار PRO",21,ink,true));TextView engine=txt("Chrome",11,muted,true);engine.setContentDescription("وضعیت مرورگر Chrome");engine.setTextDirection(View.TEXT_DIRECTION_LTR);engine.setOnClickListener(v->browserStatus());branding.addView(engine);addWeight(bar,branding);
        bar.addView(iconButton(dark?"sun":"moon","تغییر پوسته",ink,soft,()->{dark=!dark;getSharedPreferences(STORE,0).edit().putBoolean("dark",dark).apply();screen();}),new LinearLayout.LayoutParams(dp(44),dp(44)));
        space(bar,6);bar.addView(iconButton("more","تنظیمات",ink,soft,this::menu),new LinearLayout.LayoutParams(dp(44),dp(44)));root.addView(bar);gap(root,10);

        LinearLayout hero=row();GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT,new int[]{0xff2e2857,0xff7155d9});grad.setCornerRadius(dp(18));hero.setBackground(grad);hero.setPadding(dp(15),dp(12),dp(13),dp(12));hero.setMinimumHeight(dp(78));
        LinearLayout heroCopy=column();heroCopy.addView(txt("لینک‌های من",20,Color.WHITE,true));count=txt("",12,0xffe5e0ff,false);heroCopy.addView(count);addWeight(hero,heroCopy);space(hero,10);
        TextView add=button("＋ لینک جدید",Color.WHITE,0xff5b42c1,()->edit(null,""));add.setTextSize(13);hero.addView(add);root.addView(hero);gap(root,10);

        LinearLayout searchRow=row();LinearLayout searchBox=row();searchBox.setBackground(shape(card,14,line));searchBox.setPadding(dp(5),0,dp(4),0);
        ImageView searchIcon=new ImageView(this);searchIcon.setImageDrawable(new Glyph("search",muted,dp(19)));searchIcon.setPadding(dp(8),dp(8),dp(8),dp(8));searchBox.addView(searchIcon,new LinearLayout.LayoutParams(dp(36),dp(46)));
        EditText search=field("جست‌وجوی لینک…",query,false);search.setMinHeight(dp(0));search.setPadding(dp(3),0,dp(6),0);search.setBackgroundColor(Color.TRANSPARENT);search.setSingleLine(true);searchBox.addView(search,new LinearLayout.LayoutParams(0,dp(46),1));searchRow.addView(searchBox,new LinearLayout.LayoutParams(0,dp(46),1));space(searchRow,7);
        ImageButton quick=iconButton("open","باز کردن نشانی بدون ذخیره",Color.WHITE,PURPLE,this::openAddress);searchRow.addView(quick,new LinearLayout.LayoutParams(dp(46),dp(46)));root.addView(searchRow);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();searchHandler.removeCallbacks(searchRender);searchHandler.postDelayed(searchRender,90);}public void afterTextChanged(Editable e){}});

        gap(root,8);LinearLayout filters=row();
        LinearLayout segment=row();segment.setPadding(dp(3),dp(3),dp(3),dp(3));segment.setBackground(shape(soft,14,0));
        allChip=button("همه",Color.TRANSPARENT,ink,()->{favoritesOnly=false;updateChips();render();});allChip.setMinHeight(dp(38));allChip.setTextSize(12);addWeight(segment,allChip);
        favoriteChip=button("منتخب‌ها",Color.TRANSPARENT,ink,()->{favoritesOnly=true;updateChips();render();});favoriteChip.setMinHeight(dp(38));favoriteChip.setTextSize(12);addWeight(segment,favoriteChip);
        addWeight(filters,segment);space(filters,6);sortChip=button(sortLabels[sortMode]+" ▾",card,ink,this::chooseSort);sortChip.setTextSize(12);sortChip.setMinHeight(dp(44));addWeight(filters,sortChip);
        space(filters,6);layoutToggle=iconButton(gridMode?"list":"grid",gridMode?"نمایش فهرستی":"نمایش شبکه‌ای",PURPLE,soft,this::toggleLayout);filters.addView(layoutToggle,new LinearLayout.LayoutParams(dp(44),dp(44)));root.addView(filters);updateChips();

        recovery=column();recovery.setPadding(dp(10),dp(8),dp(10),dp(8));recovery.setBackground(shape(dark?0xff3d2c37:0xfffff2e7,13,0));recovery.setVisibility(View.GONE);
        recoveryLabel=txt("بارگذاری آخرین نشانی ناموفق بود",12,dark?0xffffd6bd:0xff965132,true);recovery.addView(recoveryLabel);gap(recovery,5);
        LinearLayout fix=row();addWeight(fix,button("تلاش دوباره",PURPLE,Color.WHITE,()->retryLast(false)));space(fix,6);addWeight(fix,button("Chrome کامل",card,ink,()->retryLast(true)));space(fix,6);fix.addView(iconButton("more","راهنمای اتصال",muted,Color.TRANSPARENT,this::browserStatus),new LinearLayout.LayoutParams(dp(40),dp(44)));recovery.addView(fix);root.addView(recovery);

        gap(root,5);filterLabel=txt("",11,muted,false);root.addView(filterLabel);
        configureList();root.setFocusableInTouchMode(true);root.requestFocus();render();refreshRecovery();
    }
    private void configureList(){
        if(gridMode){
            GridView grid=new GridView(this);grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(dp(144));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setHorizontalSpacing(dp(8));grid.setVerticalSpacing(dp(8));grid.setGravity(Gravity.CENTER);list=grid;
        }else{
            ListView rows=new ListView(this);rows.setDivider(null);rows.setDividerHeight(dp(6));rows.setItemsCanFocus(true);list=rows;
        }
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);list.setPadding(0,dp(4),0,dp(8));list.setClipToPadding(false);list.setCacheColorHint(Color.TRANSPARENT);list.setSelector(shape(Color.TRANSPARENT,0,0));
        adapter=new BaseAdapter(){
            public int getCount(){return visible.size();}
            public Object getItem(int i){return visible.get(i);}
            public long getItemId(int i){return visible.get(i).id.hashCode();}
            public View getView(int i,View old,android.view.ViewGroup parent){
                if(gridMode){GridCard v=old instanceof GridCard?(GridCard)old:new GridCard();v.bind(visible.get(i));return v;}
                LinkCard v=old instanceof LinkCard?(LinkCard)old:new LinkCard();v.bind(visible.get(i));return v;
            }
        };
        list.setAdapter(adapter);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void toggleLayout(){
        int first=list==null?0:list.getFirstVisiblePosition();gridMode=!gridMode;getSharedPreferences(STORE,0).edit().putBoolean("grid_mode",gridMode).apply();
        if(list!=null)root.removeView(list);
        configureList();if(layoutToggle!=null){layoutToggle.setImageDrawable(new Glyph(gridMode?"list":"grid",PURPLE,dp(22)));layoutToggle.setContentDescription(gridMode?"نمایش فهرستی":"نمایش شبکه‌ای");}
        render();if(first<visible.size())list.setSelection(first);
    }
    private void updateChips(){
        if(allChip==null||favoriteChip==null)return;
        allChip.setBackground(ripple(favoritesOnly?Color.TRANSPARENT:PURPLE,11,0));allChip.setTextColor(favoritesOnly?muted:Color.WHITE);
        favoriteChip.setBackground(ripple(favoritesOnly?PURPLE:Color.TRANSPARENT,11,0));favoriteChip.setTextColor(favoritesOnly?Color.WHITE:muted);
    }
    private void refreshRecovery(){
        if(recovery==null||browserSession==null)return;
        recovery.setVisibility(browserSession.failed()&&!browserSession.lastUrl().isEmpty()?View.VISIBLE:View.GONE);
    }
    private void retryLast(boolean full){
        if(browserSession==null||browserSession.lastUrl().isEmpty()){toast("هنوز نشانی باز نشده است");return;}
        BrowserRoutes.open(this,browserSession.lastUrl(),browserSession,full);
    }
    private void browserStatus(){
        String pack=BrowserRoutes.chromePackage(this);String version=BrowserRoutes.chromeVersion(this,pack);
        String session=browserSession!=null&&browserSession.ready()?"نشست Chrome آماده":browserSession!=null&&browserSession.binding()?"در حال آماده‌سازی Chrome":"باز کردن مستقیم Chrome";
        String message=(pack==null?"Chrome در دسترس نیست":"نسخه موتور: "+version+"\n"+session)
            +"\n\nشبکه: "+BrowserRoutes.networkStatus(this)
            +"\n\nوب‌سایت‌ها با Chrome نصب‌شده باز می‌شوند؛ حساب‌های ورود و انتخاب Google توسط خود سایت و Chrome مدیریت می‌شوند. به‌روزرسانی موتور از Google Play انجام می‌شود.";
        AlertDialog.Builder b=dialog().setTitle("موتور Chrome").setMessage(message).setNegativeButton("بستن",null).setPositiveButton("به‌روزرسانی",(d,n)->BrowserRoutes.updateChrome(this));
        if(browserSession!=null&&!browserSession.lastUrl().isEmpty())b.setNeutralButton("تلاش دوباره",(d,n)->retryLast(false));b.show();
    }
    private void openAddress(){
        EditText addr=field("https://example.com","",true);
        LinearLayout box=column();box.setPadding(dp(18),dp(8),dp(18),dp(5));box.addView(addr);
        AlertDialog d=dialog().setTitle("باز کردن نشانی").setView(box).setNegativeButton("انصراف",null).setNeutralButton("چسباندن",null).setPositiveButton("باز کردن",null).create();
        d.setOnShowListener(v->{
            d.getButton(-3).setOnClickListener(w->{String pasted=clipboardUrl();if(!pasted.isEmpty())addr.setText(pasted);});
            d.getButton(-1).setOnClickListener(w->{try{String value=BrowserRoutes.normalize(addr.getText().toString());if(BrowserRoutes.open(this,value,browserSession,false))d.dismiss();}catch(Exception e){addr.setError("نشانی معتبر وارد کنید");}});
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
            boolean found=false;if(l.tokenCache==null)l.tokenCache=norm(l.name+" "+l.tags+" "+l.url).split("[^\\p{L}\\p{N}]+");for(String candidate:l.tokenCache)if(distanceAtMostOne(word,candidate)){found=true;break;}
            if(!found)return false;
        }return true;
    }
    private boolean distanceAtMostOne(String a,String b){
        if(Math.abs(a.length()-b.length())>1)return false;int i=0,j=0,d=0;
        while(i<a.length()&&j<b.length()){if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}if(++d>1)return false;if(a.length()>=b.length())i++;if(b.length()>=a.length())j++;}
        return d+(a.length()-i)+(b.length()-j)<=1;
    }
    private void render(){
        if(list==null)return;count.setText(fa(links.size())+" لینک ذخیره‌شده");String q=norm(query);
        if(orderDirty){
            ordered.clear();ordered.addAll(links);
            Collections.sort(ordered,(a,b)->{
                int pin=Boolean.compare(b.pinned,a.pinned);if(pin!=0)return pin;
                int fav=Boolean.compare(b.favorite,a.favorite);if(fav!=0)return fav;
                if(sortMode==1){if(a.sortCache==null)a.sortCache=norm(a.name);if(b.sortCache==null)b.sortCache=norm(b.name);return a.sortCache.compareTo(b.sortCache);}
                if(sortMode==2)return Integer.compare(b.opens,a.opens);
                if(sortMode==3)return Long.compare(b.lastOpened,a.lastOpened);
                return Long.compare(b.createdAt,a.createdAt);
            });
            orderDirty=false;
        }
        visible.clear();for(Link l:ordered)if((!favoritesOnly||l.favorite)&&matches(l,q))visible.add(l);
        filterLabel.setText(visible.isEmpty()?(links.isEmpty()?"هنوز لینکی ذخیره نشده است؛ روی لینک جدید بزنید.":"نتیجه‌ای یافت نشد"):fa(visible.size())+" مورد");filterLabel.setVisibility(visible.isEmpty()||favoritesOnly||!query.isEmpty()?View.VISIBLE:View.GONE);adapter.notifyDataSetChanged();
    }
    private void chooseSort(){dialog().setTitle("مرتب‌سازی").setSingleChoiceItems(sortLabels,sortMode,(d,n)->{sortMode=n;orderDirty=true;getSharedPreferences(STORE,0).edit().putInt("sort",n).apply();d.dismiss();if(sortChip!=null)sortChip.setText(sortLabels[sortMode]+" ▾");render();}).show();}
    private void toggleFavorite(Link l){if(l==null)return;l.favorite=!l.favorite;if(!save())l.favorite=!l.favorite;render();}
    private void bindFavorite(ImageButton b,Link l){b.setImageDrawable(new Glyph(l.favorite?"star_fill":"star",l.favorite?0xffe0a124:muted,dp(21)));b.setContentDescription(l.favorite?"برداشتن از علاقه‌مندی‌ها":"افزودن به علاقه‌مندی‌ها");}
    private final class IconTile extends FrameLayout {
        final TextView symbol;final ImageView image;
        IconTile(int size){
            super(MainActivity.this);symbol=txt("",size>=48?20:17,Color.WHITE,true);symbol.setGravity(Gravity.CENTER);addView(symbol,new FrameLayout.LayoutParams(-1,-1));
            image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setPadding(dp(7),dp(7),dp(7),dp(7));image.setBackground(shape(Color.WHITE,12,line));image.setVisibility(View.GONE);addView(image,new FrameLayout.LayoutParams(-1,-1));
        }
        void bind(Link l){
            String host=Uri.parse(l.url).getHost();if(host==null)host=l.url;String mark=host.replaceFirst("(?i)^www\\.","");String initial=mark.isEmpty()?"↗":mark.substring(0,1).toUpperCase(Locale.ROOT);
            int[] tones={0xff7055d7,0xff127f83,0xffbf7039,0xff4b72cb,0xffb34f87};int tone=tones[Math.floorMod(host.hashCode(),tones.length)];
            int lighter=Color.rgb(Math.min(255,Color.red(tone)+34),Math.min(255,Color.green(tone)+30),Math.min(255,Color.blue(tone)+23));
            GradientDrawable tile=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{lighter,tone});tile.setCornerRadius(dp(12));symbol.setBackground(tile);symbol.setText(initial);
            if(favicon!=null)favicon.bind(l.url,image,symbol);
        }
    }
    private final class LinkCard extends LinearLayout {
        private final TextView name,address;
        private final IconTile tile;
        private final ImageButton fav,more;
        private Link current;
        LinkCard(){
            super(MainActivity.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setLayoutDirection(View.LAYOUT_DIRECTION_RTL);setPadding(dp(9),dp(6),dp(5),dp(6));setMinimumHeight(dp(65));setBackground(ripple(card,15,line));
            tile=new IconTile(42);addView(tile,new LinearLayout.LayoutParams(dp(42),dp(42)));space(this,10);
            LinearLayout info=column();name=txt("",15,ink,true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);info.addView(name);
            address=txt("",11,muted,false);address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);address.setSingleLine(true);address.setEllipsize(TextUtils.TruncateAt.END);info.addView(address);
            addWeight(this,info);info.setOnClickListener(v->{if(current!=null)open(current);});info.setOnLongClickListener(v->{if(current!=null)itemMenu(current);return true;});
            fav=iconButton("star","علاقه‌مندی",muted,Color.TRANSPARENT,()->toggleFavorite(current));addView(fav,new LinearLayout.LayoutParams(dp(44),dp(44)));
            more=iconButton("more","گزینه‌های لینک",muted,Color.TRANSPARENT,()->{if(current!=null)itemMenu(current);});addView(more,new LinearLayout.LayoutParams(dp(40),dp(44)));
            setOnClickListener(v->{if(current!=null)open(current);});setOnLongClickListener(v->{if(current!=null)itemMenu(current);return true;});
        }
        void bind(Link l){
            current=l;tile.bind(l);name.setText((l.pinned?"◆ ":"")+l.name);address.setText(l.url.replaceFirst("(?i)^https?://",""));
            bindFavorite(fav,l);more.setContentDescription("گزینه‌های "+l.name);setContentDescription(l.name+"، "+(Uri.parse(l.url).getHost()==null?"":Uri.parse(l.url).getHost()));
        }
    }
    private final class GridCard extends LinearLayout {
        private final IconTile tile;private final TextView name,address;private final ImageButton fav,more;private Link current;
        GridCard(){
            super(MainActivity.this);setOrientation(VERTICAL);setLayoutDirection(View.LAYOUT_DIRECTION_RTL);setPadding(dp(10),dp(8),dp(9),dp(10));setMinimumHeight(dp(126));setBackground(ripple(card,17,line));
            LinearLayout head=row();tile=new IconTile(45);head.addView(tile,new LinearLayout.LayoutParams(dp(45),dp(45)));head.addView(new View(MainActivity.this),new LinearLayout.LayoutParams(0,1,1));
            fav=iconButton("star","علاقه‌مندی",muted,Color.TRANSPARENT,()->toggleFavorite(current));fav.setPadding(dp(7),dp(7),dp(7),dp(7));head.addView(fav,new LinearLayout.LayoutParams(dp(37),dp(44)));
            more=iconButton("more","گزینه‌های لینک",muted,Color.TRANSPARENT,()->{if(current!=null)itemMenu(current);});more.setPadding(dp(7),dp(7),dp(7),dp(7));head.addView(more,new LinearLayout.LayoutParams(dp(33),dp(44)));addView(head);
            gap(this,7);name=txt("",14,ink,true);name.setMaxLines(2);name.setMinLines(2);name.setEllipsize(TextUtils.TruncateAt.END);addView(name);
            address=txt("",11,muted,false);address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setSingleLine(true);address.setEllipsize(TextUtils.TruncateAt.END);address.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);addView(address);
            setOnClickListener(v->{if(current!=null)open(current);});setOnLongClickListener(v->{if(current!=null)itemMenu(current);return true;});
        }
        void bind(Link l){
            current=l;tile.bind(l);name.setText((l.pinned?"◆ ":"")+l.name);String host=Uri.parse(l.url).getHost();address.setText(host==null?l.url:host);
            bindFavorite(fav,l);more.setContentDescription("گزینه‌های "+l.name);setContentDescription(l.name+"، "+(Uri.parse(l.url).getHost()==null?"":Uri.parse(l.url).getHost()));
        }
    }
    private String url(String input){return BrowserRoutes.normalize(input);}
    private String urlKey(String value){Uri u=Uri.parse(value);String host=u.getHost();String scheme=u.getScheme();String path=u.getEncodedPath();return (scheme==null?"":scheme.toLowerCase(Locale.ROOT))+"://"+(host==null?"":host.toLowerCase(Locale.ROOT))+(u.getPort()==-1?"":":"+u.getPort())+(path==null||path.isEmpty()?"/":path)+(u.getEncodedQuery()==null?"":"?"+u.getEncodedQuery())+(u.getEncodedFragment()==null?"":"#"+u.getEncodedFragment());}
    private void recordOpen(Link l){
        if(damaged)return;
        l.opens=l.opens==Integer.MAX_VALUE?l.opens:l.opens+1;l.lastOpened=System.currentTimeMillis();
        // Keep click statistics in independent preferences; no full-library serialization on navigation.
        getSharedPreferences(USAGE,0).edit().putInt(l.id+":opens",l.opens).putLong(l.id+":last",l.lastOpened).apply();
        publishWidget();if(sortMode>=2){orderDirty=true;render();}
    }
    private void open(Link l){if(BrowserRoutes.open(this,l.url,browserSession,false))recordOpen(l);}
    private void openChrome(Link l){if(BrowserRoutes.open(this,l.url,browserSession,true))recordOpen(l);}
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
    private void itemMenu(Link l){dialog().setTitle(l.name).setItems(new String[]{"باز کردن در لینک‌یار","باز کردن در Chrome کامل","ویرایش","کپی نشانی","اشتراک‌گذاری",l.pinned?"برداشتن سنجاق":"سنجاق کردن","میان‌بر صفحه اصلی","حذف"},(d,n)->{
        if(n==0)open(l);if(n==1)openChrome(l);if(n==2)edit(l,"");if(n==3)copyLink(l);
        if(n==4){Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,l.name+"\n"+l.url);startActivity(Intent.createChooser(i,"اشتراک‌گذاری"));}
        if(n==5){l.pinned=!l.pinned;if(!save())l.pinned=!l.pinned;render();}
        if(n==6)pinShortcut(l);
        if(n==7)dialog().setMessage("این لینک حذف شود؟").setNegativeButton("انصراف",null).setPositiveButton("حذف",(x,y)->{int pos=links.indexOf(l);links.remove(l);if(!save())links.add(pos,l);else getSharedPreferences(USAGE,0).edit().remove(l.id+":opens").remove(l.id+":last").apply();render();}).show();
    }).show();}
    private JSONArray json() throws JSONException{JSONArray a=new JSONArray();for(Link l:links)a.put(l.json());return a;}
    private void publishWidget(){try{LinkWidgetProvider.publish(this,links);}catch(Exception ignored){}}
    private boolean save(){if(damaged){toast("ابتدا پشتیبان را بازیابی کنید");return false;}try{if(getSharedPreferences(STORE,0).edit().putString("links",json().toString()).commit()){orderDirty=true;publishWidget();return true;}}catch(Exception ignored){}toast("ذخیره ناموفق بود");return false;}
    private ArrayList<Link> parse(String text)throws Exception{
        Object o=new JSONTokener(text).nextValue();JSONArray a=o instanceof JSONArray?(JSONArray)o:((JSONObject)o).getJSONArray("links");if(a.length()>20000)throw new IOException("فایل بسیار بزرگ است");ArrayList<Link> result=new ArrayList<>();HashSet<String> ids=new HashSet<>();
        for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);String n=j.getString("name").trim();if(n.isEmpty())throw new IOException("نام خالی");Link l=new Link(n,url(j.getString("url")));l.category=j.optString("category","");l.favorite=j.optBoolean("favorite",false);l.pinned=j.optBoolean("pinned",false);l.tags=j.optString("tags","");l.notes=j.optString("notes","");l.createdAt=j.optLong("createdAt",0);l.lastOpened=j.optLong("lastOpened",0);l.opens=Math.max(0,j.optInt("opens",0));String id=j.optString("id","");if(!id.isEmpty()&&ids.add(id))l.id=id;else ids.add(l.id);result.add(l);}return result;
    }
    private void pinShortcut(Link l){
        if(android.os.Build.VERSION.SDK_INT<26){toast("این قابلیت در اندروید ۸ به بالا در دسترس است");return;}
        try{
            android.content.pm.ShortcutManager manager=getSystemService(android.content.pm.ShortcutManager.class);
            if(manager==null||!manager.isRequestPinShortcutSupported()){toast("لانچر گوشی افزودن میان‌بر را پشتیبانی نمی‌کند");return;}
            String title=l.name;int length=title.codePointCount(0,title.length());if(length>25)title=title.substring(0,title.offsetByCodePoints(0,25));
            android.graphics.Bitmap cached=favicon==null?null:favicon.getCached(l.url);
            android.graphics.drawable.Icon icon=cached==null?android.graphics.drawable.Icon.createWithResource(this,R.drawable.ic_launcher):android.graphics.drawable.Icon.createWithBitmap(cached);
            android.content.pm.ShortcutInfo shortcut=new android.content.pm.ShortcutInfo.Builder(this,"link_"+l.id).setShortLabel(title).setLongLabel(title).setIcon(icon).setIntent(LinkWidgetProvider.linkIntent(this,l.id)).build();
            if(manager.requestPinShortcut(shortcut,null))toast("درخواست افزودن میان‌بر به صفحه اصلی ارسال شد");else toast("درخواست میان‌بر پذیرفته نشد");
        }catch(Exception e){toast("افزودن میان‌بر امکان‌پذیر نیست");}
    }
    private void addWidget(){
        publishWidget();
        if(android.os.Build.VERSION.SDK_INT>=26){
            try{
                android.appwidget.AppWidgetManager manager=android.appwidget.AppWidgetManager.getInstance(this);
                if(manager.isRequestPinAppWidgetSupported()&&manager.requestPinAppWidget(new ComponentName(this,LinkWidgetProvider.class),null,null)){toast("درخواست افزودن ویجت ارسال شد");return;}
            }catch(Exception ignored){}
        }
        dialog().setTitle("ویجت لینک‌ها").setMessage("در صفحه اصلی گوشی لمس طولانی کنید، Widgets را بزنید و ویجت لینک‌یار را اضافه کنید. سنجاق‌شده‌ها، منتخب‌ها و آخرین سایت‌ها در ویجت اولویت دارند.").setPositiveButton("متوجه شدم",null).show();
    }
    private void iconSettings(){
        boolean enabled=favicon!=null&&favicon.enabled();
        dialog().setTitle("لوگوی سایت‌ها").setMessage((enabled?"دریافت لوگو فعال است.":"دریافت لوگو غیرفعال است.")+"\nلوگو فقط از دامنه HTTPS خود سایت دریافت و در حافظه موقت گوشی ذخیره می‌شود؛ نشانی کامل لینک، کوکی یا رمز ارسال نمی‌شود. اگر لوگو در دسترس نباشد حرف اول دامنه نمایش داده می‌شود.")
          .setNegativeButton("بستن",null).setPositiveButton(enabled?"غیرفعال کردن":"فعال کردن",(d,n)->{
              getSharedPreferences(STORE,0).edit().putBoolean("site_icons",!enabled).apply();if(favicon!=null)favicon.setEnabled(!enabled);if(adapter!=null)adapter.notifyDataSetChanged();
          }).show();
    }
    private void menu(){dialog().setTitle("تنظیمات لینک‌یار").setItems(new String[]{"موتور Chrome و به‌روزرسانی","تلاش مجدد آخرین نشانی",gridMode?"نمایش فهرستی":"نمایش شبکه‌ای","لوگوی سایت‌ها","افزودن ویجت صفحه اصلی","ثبت لینک از کلیپ‌بورد","پشتیبان‌گیری","بازیابی پشتیبان","درباره برنامه"},(d,n)->{
        if(n==0)browserStatus();
        if(n==1)retryLast(false);
        if(n==2)toggleLayout();
        if(n==3)iconSettings();
        if(n==4)addWidget();
        if(n==5){String value=clipboardUrl();if(!value.isEmpty())edit(null,value);}
        if(n==6){if(damaged){toast("اطلاعات قابل خواندن نیست");return;}startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"linkyar-v3-backup.json"),EXPORT);}
        if(n==7)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),IMPORT);
        if(n==8){String license="Vazirmatn — SIL Open Font License 1.1";try(InputStream in=getAssets().open("OFL.txt")){license=read(in);}catch(Exception ignored){}dialog().setTitle("لینک‌یار PRO • ۳.۰").setMessage("مدیریت لینک‌ها؛ موتور واقعی Chrome، لوگوی سایت، نمایش شبکه‌ای و ویجت.\n\n"+license).setPositiveButton("بستن",null).show();}
    }).show();}
    @Override protected void onDestroy(){searchHandler.removeCallbacks(searchRender);if(browserSession!=null)browserSession.close();if(favicon!=null)favicon.close();super.onDestroy();}
    private String read(InputStream in)throws IOException{if(in==null)throw new IOException("فایل قابل خواندن نیست");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>10*1024*1024)throw new IOException("حجم فایل زیاد است");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        try{if(request==EXPORT){try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException();out.write(new JSONObject().put("version",2).put("links",json()).toString(2).getBytes(StandardCharsets.UTF_8));}toast("پشتیبان ذخیره شد");}
        if(request==IMPORT){ArrayList<Link> imported;try(InputStream in=getContentResolver().openInputStream(uri)){imported=parse(read(in));}dialog().setTitle("بازیابی پشتیبان").setMessage(fa(imported.size())+" لینک یافت شد. با فهرست فعلی ادغام شوند؟").setNegativeButton("انصراف",null).setPositiveButton("بازیابی",(d,n)->{
            ArrayList<Link> previous=new ArrayList<>(links);boolean wasDamaged=damaged;HashSet<String> keys=new HashSet<>();for(Link l:links)keys.add(urlKey(l.url));HashSet<String> existingIds=new HashSet<>();for(Link l:links)existingIds.add(l.id);for(Link l:imported)if(keys.add(urlKey(l.url))){if(!existingIds.add(l.id)){l.id=UUID.randomUUID().toString();existingIds.add(l.id);}links.add(l);}damaged=false;if(!save()){links.clear();links.addAll(previous);damaged=wasDamaged;}else toast("بازیابی انجام شد");screen();
        }).show();}
        }catch(Exception e){toast("عملیات ناموفق: "+(e.getMessage()==null?"خطای فایل":e.getMessage()));}
    }
}
