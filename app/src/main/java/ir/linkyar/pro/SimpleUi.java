package ir.linkyar.pro;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared emerald palette and accessible native controls. */
final class SimpleUi {
    final Context c;
    final boolean dark;
    final int bg,card,ink,muted,soft,line,green;
    final Typeface normal,bold;
    SimpleUi(Context c){
        this.c=c;dark=BrowserRoutes.dark(c);
        bg=dark?0xff101e1b:0xfff1f7f4;card=dark?0xff1a3029:Color.WHITE;
        ink=dark?0xffe6f4ed:0xff173b30;muted=dark?0xffa4c7b9:0xff527267;
        soft=dark?0xff274638:0xffdff2e9;line=dark?0xff355246:0xffdcebe3;
        green=dark?0xff37c7a2:0xff07866c;
        Typeface a,b;try{a=Typeface.createFromAsset(c.getAssets(),"Vazirmatn-Regular.ttf");b=Typeface.createFromAsset(c.getAssets(),"Vazirmatn-Bold.ttf");}
        catch(Exception e){a=Typeface.DEFAULT;b=Typeface.DEFAULT_BOLD;}normal=a;bold=b;
    }
    int dp(float n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    void window(Activity a){a.getWindow().setStatusBarColor(bg);a.getWindow().setNavigationBarColor(bg);
        a.getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
    LinearLayout column(){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    GradientDrawable shape(int color,int radius,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1),border);return d;}
    TextView text(String s,int size,int color,boolean strong){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(strong?bold:normal);t.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);return t;}
    TextView button(String s,int color,int textColor,Runnable action){TextView t=text(s,13,textColor,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(8),dp(8),dp(8));t.setMinHeight(dp(44));t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),shape(color,12,0),null));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
    void gap(LinearLayout parent,int n){parent.addView(new View(c),new LinearLayout.LayoutParams(1,dp(n)));}
    void space(LinearLayout parent,int n){parent.addView(new View(c),new LinearLayout.LayoutParams(dp(n),1));}
    void weight(LinearLayout parent,View item){parent.addView(item,new LinearLayout.LayoutParams(0,-2,1));}
}
