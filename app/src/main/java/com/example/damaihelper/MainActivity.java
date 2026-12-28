package com.example.damaihelper;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private TextView statusTv,countdownTv,logTv,saleTv;
    private Handler handler=new Handler(Looper.getMainLooper());
    private Runnable ticker;
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable cardBg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;}
    private Button button(String s,int bg,int fg){
        Button b=new Button(this);b.setText(s);b.setTextSize(15);b.setTextColor(fg);
        b.setBackground(cardBg(bg,12));b.setAllCaps(false);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
        lp.topMargin=dp(10);b.setLayoutParams(lp);return b;}
    private LinearLayout card(){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18),dp(16),dp(18),dp(16));l.setBackground(cardBg(Color.WHITE,16));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(14);l.setLayoutParams(lp);l.setElevation(dp(2));return l;}
    private View switchRow(String title,String sub,String key,boolean def){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,dp(8),0,dp(8));
        LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(title,16,0xFF222222,false));col.addView(text(sub,13,0xFF888888,false));
        row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        Switch sw=new Switch(this);sw.setChecked(Prefs.get(this).getBoolean(key,def));
        sw.setOnCheckedChangeListener((v,c)->Prefs.get(this).edit().putBoolean(key,c).apply());
        row.addView(sw);return row;}

    protected void onCreate(Bundle b){
        super.onCreate(b);
        if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xFFF5F5F7);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(28),dp(20),dp(28));scroll.addView(root);
        root.addView(text("🎫 大麦抢票助手",26,0xFFE02E24,true));
        TextView sub=text("无障碍卡点点击：立即购买 → 确认 → 提交订单，停在支付页",14,0xFF666666,false);
        sub.setPadding(0,dp(6),0,0);root.addView(sub);

        LinearLayout statusCard=card();
        statusTv=text("",17,0xFF222222,true);statusCard.addView(statusTv);
        countdownTv=text("",30,0xFFE02E24,true);countdownTv.setPadding(0,dp(8),0,0);
        statusCard.addView(countdownTv);
        saleTv=text("",14,0xFF666666,false);saleTv.setPadding(0,dp(6),0,0);
        statusCard.addView(saleTv);
        logTv=text("",13,0xFF888888,false);logTv.setPadding(0,dp(8),0,0);
        statusCard.addView(logTv);
        Button bTime=button("设置开售时间",0xFFE02E24,Color.WHITE);
        bTime.setOnClickListener(v->pickSaleTime());
        statusCard.addView(bTime);
        root.addView(statusCard);

        LinearLayout settings=card();
        settings.addView(text("设置",17,0xFF222222,true));
        settings.addView(switchRow("抢票开关","到开售时间自动点击购买/确认/提交","enabled",true));
        settings.addView(switchRow("悬浮时钟","在大麦页面显示毫秒级校准时间","overlay",true));
        settings.addView(switchRow("开抢前1分钟提醒","三声提示音+震动+通知","remind1min",true));
        settings.addView(switchRow("震动提醒","点击时震动","vibrate",true));
        TextView cal=text("时间校准："+TimeSync.source+"，偏差 "+TimeSync.offsetMs+"ms",13,0xFF888888,false);
        cal.setPadding(0,dp(10),0,0);settings.addView(cal);
        Button bCal=button("校准 NTP 时间",Color.WHITE,0xFF222222);
        bCal.setOnClickListener(v->{cal.setText("校准中…");
            TimeSync.syncNtp(()->runOnUiThread(()->cal.setText(
                "时间校准："+TimeSync.source+"，偏差 "+TimeSync.offsetMs+"ms")));});
        settings.addView(bCal);
        root.addView(settings);

        Button b1=button("① 开启无障碍服务（必须）",0xFFE02E24,Color.WHITE);
        b1.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(b1);
        Button b2=button("② 允许后台运行（电池优化白名单）",Color.WHITE,0xFF222222);
        b2.setOnClickListener(v->{try{startActivity(new Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));}
            catch(Exception e){startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}});
        root.addView(b2);
        Button b3=button("③ 打开大麦",0xFF07C160,Color.WHITE);
        b3.setOnClickListener(v->{
            Intent i=getPackageManager().getLaunchIntentForPackage("cn.damai");
            if(i!=null)startActivity(i);
            else Toast.makeText(this,"未检测到大麦 App",Toast.LENGTH_SHORT).show();});
        root.addView(b3);

        LinearLayout help=card();
        help.addView(text("使用方法",17,0xFF222222,true));
        TextView h=text("1. 开启无障碍，允许通知和后台运行\n"
            +"2. 在大麦里选好演出，预约抢票设置好场次/票价/观演人\n"
            +"3. 在本 App 设置开售时间，提前停在大麦演出详情页\n"
            +"4. 到点自动点击：立即购买 → 确认 → 提交订单\n"
            +"5. 停在支付页，付款自己完成\n\n"
            +"⚠ 自动化可能触发大麦风控/安全验证，风险自行承担。",14,0xFF444444,false);
        h.setPadding(0,dp(10),0,0);h.setLineSpacing(dp(4),1f);help.addView(h);
        root.addView(help);

        LinearLayout about=card();
        about.addView(text("关于",17,0xFF222222,true));
        String ver="";try{ver=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){}
        TextView verTv=text("当前版本 v"+ver,14,0xFF666666,false);
        verTv.setPadding(0,dp(8),0,0);about.addView(verTv);
        Button bUpdate=button("检查更新",0xFFE02E24,Color.WHITE);
        bUpdate.setOnClickListener(v->UpdateChecker.check(this,true));
        about.addView(bUpdate);
        root.addView(about);

        setContentView(scroll);
        UpdateChecker.check(this,false);
        try{startForegroundService(new Intent(this,KeepAliveService.class));}catch(Exception ignored){}
    }
    private void pickSaleTime(){
        Calendar c=Calendar.getInstance();
        long saved=Prefs.get(this).getLong("sale_time",0);
        if(saved>0)c.setTimeInMillis(saved);
        new DatePickerDialog(this,(v,y,mo,d)->{
            new TimePickerDialog(this,(v2,hh,mm)->{
                Calendar s=Calendar.getInstance();
                s.set(y,mo,d,hh,mm,0);s.set(Calendar.MILLISECOND,0);
                Prefs.get(this).edit().putLong("sale_time",s.getTimeInMillis()).apply();
                Toast.makeText(this,"开售时间已设置",Toast.LENGTH_SHORT).show();
            },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),true).show();
        },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();
    }
    private boolean accessibilityOn(){
        String s=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s!=null&&s.contains(getPackageName());}
    private void refresh(){
        boolean on=accessibilityOn();
        statusTv.setText(on?"● 服务运行中":"● 服务未开启");
        statusTv.setTextColor(on?0xFF07C160:0xFFE02E24);
        long sale=Prefs.get(this).getLong("sale_time",0);
        if(sale<=0){countdownTv.setText("未设置开售时间");saleTv.setText("");}
        else{
            long remain=(sale-TimeSync.now())/1000;
            if(remain<0)countdownTv.setText("已开售");
            else if(remain>=3600)countdownTv.setText(String.format(Locale.CHINA,"倒计时 %d小时%02d分",remain/3600,(remain%3600)/60));
            else countdownTv.setText(String.format(Locale.CHINA,"倒计时 %02d:%02d",remain/60,remain%60));
            saleTv.setText("开售："+new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.CHINA).format(new Date(sale)));
        }
        logTv.setText("最近动作："+Prefs.get(this).getString("last_log","暂无"));
    }
    protected void onResume(){super.onResume();
        ticker=new Runnable(){public void run(){refresh();handler.postDelayed(this,500);}};
        handler.post(ticker);}
    protected void onPause(){super.onPause();handler.removeCallbacks(ticker);}
}
