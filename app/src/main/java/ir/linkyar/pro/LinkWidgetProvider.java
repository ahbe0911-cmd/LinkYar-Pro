package ir.linkyar.pro;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;

/** Keeps a small, privacy-safe widget snapshot of pinned/favorite/recent links. */
public final class LinkWidgetProvider extends AppWidgetProvider {
    static final String OPEN_LINK="ir.linkyar.pro.v2.OPEN_LINK";
    static final String LINK_ID="link_id";
    static final String ADD_LINK="ir.linkyar.pro.v2.ADD_LINK";
    private static final String PREF="linkyar_widget_v3", SNAPSHOT="snapshot";
    private static final int[] ROWS={R.id.widget_row_1,R.id.widget_row_2,R.id.widget_row_3};
    private static final int[] TITLES={R.id.widget_title_1,R.id.widget_title_2,R.id.widget_title_3};
    private static final int[] ICONS={R.id.widget_icon_1,R.id.widget_icon_2,R.id.widget_icon_3};
    private static final Comparator<MainActivity.Link> ORDER=(a,b)->{
        int pin=Boolean.compare(b.pinned,a.pinned);if(pin!=0)return pin;
        int favorite=Boolean.compare(b.favorite,a.favorite);if(favorite!=0)return favorite;
        int recent=Long.compare(b.lastOpened,a.lastOpened);if(recent!=0)return recent;
        return Long.compare(b.createdAt,a.createdAt);
    };
    static Intent linkIntent(Context c,String id){
        return new Intent(c,MainActivity.class).setAction(OPEN_LINK)
          .setData(Uri.parse("linkyar://saved/"+Uri.encode(id))).putExtra(LINK_ID,id)
          .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    private static Intent homeIntent(Context c){return new Intent(c,MainActivity.class).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);}
    static void publish(Context c,Collection<MainActivity.Link> links){
        ArrayList<MainActivity.Link> top=new ArrayList<>(4);
        for(MainActivity.Link link:links){int i=0;while(i<top.size()&&ORDER.compare(top.get(i),link)<=0)i++;if(i<3){top.add(i,link);if(top.size()>3)top.remove(3);}}
        JSONArray out=new JSONArray();
        for(MainActivity.Link l:top){try{
            String host=Uri.parse(l.url).getHost();if(host==null)host=l.name;
            String h=host.replaceFirst("(?i)^www\\.","");String initial=h.isEmpty()?"↗":h.substring(0,1).toUpperCase(Locale.ROOT);
            out.put(new JSONObject().put("id",l.id).put("name",l.name).put("initial",initial));
        }catch(Exception ignored){}}
        SharedPreferences p=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);String value=out.toString();
        if(value.equals(p.getString(SNAPSHOT,"")))return;
        p.edit().putString(SNAPSHOT,value).apply();
        try{AppWidgetManager manager=AppWidgetManager.getInstance(c);int[] ids=manager.getAppWidgetIds(new ComponentName(c,LinkWidgetProvider.class));for(int id:ids)render(c,manager,id);}catch(Exception ignored){}
    }
    @Override public void onUpdate(Context c, AppWidgetManager manager,int[] ids){for(int id:ids)render(c,manager,id);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager manager,int id,Bundle options){render(c,manager,id);}
    private static void render(Context c,AppWidgetManager manager,int widgetId){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_links);
        PendingIntent home=PendingIntent.getActivity(c,9001,homeIntent(c),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);v.setOnClickPendingIntent(R.id.widget_header,home);
        JSONArray rows;
        try{rows=new JSONArray(c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString(SNAPSHOT,"[]"));}catch(Exception e){rows=new JSONArray();}
        Bundle options=manager.getAppWidgetOptions(widgetId);
        int height=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,150);int max=height>0&&height<134?2:3;
        for(int i=0;i<ROWS.length;i++){
            boolean show=i<max&&(i<rows.length()||(i==0&&rows.length()==0));v.setViewVisibility(ROWS[i],show?View.VISIBLE:View.GONE);
            if(!show)continue;
            JSONObject l=rows.optJSONObject(i);
            if(l==null){
                v.setTextViewText(TITLES[i],"افزودن لینک");v.setTextViewText(ICONS[i],"＋");PendingIntent add=PendingIntent.getActivity(c,9002,new Intent(c,MainActivity.class).setAction(ADD_LINK).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);v.setOnClickPendingIntent(ROWS[i],add);
            }else{
                String id=l.optString("id","");v.setTextViewText(TITLES[i],l.optString("name","لینک"));
                v.setTextViewText(ICONS[i],l.optString("initial","↗"));
                PendingIntent open=PendingIntent.getActivity(c,10000+Math.floorMod(id.hashCode(),100000),linkIntent(c,id),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                v.setOnClickPendingIntent(ROWS[i],open);
            }
        }
        manager.updateAppWidget(widgetId,v);
    }
}
