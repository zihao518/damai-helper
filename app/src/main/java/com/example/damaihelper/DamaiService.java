package com.example.damaihelper;
import android.accessibilityservice.*;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class DamaiService extends AccessibilityService {
    private ScheduledExecutorService exec;
    private Handler mainHandler=new Handler(Looper.getMainLooper());
    private volatile boolean inDamai=false;
    private volatile long lastAction=0;
    private volatile int stage=0; // 0等待开售 1已点购买 2已点确认 3完成
    private TextView overlayTv;private LinearLayout overlayRoot;
    private WindowManager wm;private boolean overlayShown=false,overlayDismissed=false;

    public void onServiceConnected(){
        exec=Executors.newSingleThreadScheduledExecutor();
        exec.scheduleAtFixedRate(this::tick,0,50,TimeUnit.MILLISECONDS);
        TimeSync.syncAsync();
    }
    private long saleTime(){return Prefs.get(this).getLong("sale_time",0);}
    private void tick(){
        try{
            AccessibilityNodeInfo root=getRootInActiveWindow();
            inDamai=root!=null&&"cn.damai".equals(String.valueOf(root.getPackageName()));
            long now=TimeSync.now();long sale=saleTime();
            updateOverlay(now,sale);
            if(!Prefs.get(this).getBoolean("enabled",true)||!inDamai||sale<=0)return;
            if(now<sale)return;
            if(now-lastAction<300)return;
            // 开售后按顺序找按钮点击: 立即购买/立即预订 -> 确认 -> 提交订单/立即提交
            String[][] stages={{"立即购买","立即预订","选座购买"},{"确认","确定"},{"提交订单","立即提交","确认提交"}};
            if(stage>=3)return;
            for(String kw:stages[stage]){
                if(clickText(kw)){lastAction=now;stage++;
                    Prefs.log(this,"已点击「"+kw+"」(阶段"+stage+"/3)");
                    vibrate(150);return;}
            }
            // 当前阶段按钮没出现, 也试下一阶段(页面可能跳步)
            if(stage<2){
                for(String kw:stages[stage+1]){
                    if(clickText(kw)){lastAction=now;stage+=2;
                        Prefs.log(this,"已点击「"+kw+"」(阶段"+stage+"/3)");return;}
                }
            }
        }catch(Exception ignored){}
    }
    private boolean clickText(String kw){
        AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null)return false;
        for(AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByText(kw)){
            if(n.getText()==null||!kw.equals(n.getText().toString().trim()))continue;
            Rect r=new Rect();n.getBoundsInScreen(r);
            if(r.width()<=0||r.height()<=0)continue;
            tap(r.centerX(),r.centerY());return true;
        }
        return false;
    }
    private void tap(int x,int y){
        Path p=new Path();p.moveTo(x,y);
        dispatchGesture(new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p,0,60)).build(),null,null);
    }
    private void vibrate(long ms){
        if(!Prefs.get(this).getBoolean("vibrate",true))return;
        Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);
        if(v!=null)v.vibrate(VibrationEffect.createOneShot(ms,VibrationEffect.DEFAULT_AMPLITUDE));
    }
    private void updateOverlay(long now,long sale){
        mainHandler.post(()->{
            if(!inDamai)overlayDismissed=false;
            boolean want=Prefs.get(this).getBoolean("overlay",true)&&inDamai&&!overlayDismissed;
            if(want&&!overlayShown){
                wm=(WindowManager)getSystemService(WINDOW_SERVICE);
                overlayRoot=new LinearLayout(this);
                overlayRoot.setOrientation(LinearLayout.HORIZONTAL);
                overlayRoot.setGravity(Gravity.CENTER_VERTICAL);
                GradientDrawable bg=new GradientDrawable();
                bg.setColor(0xE6E02E24);bg.setCornerRadius(40);
                overlayRoot.setBackground(bg);overlayRoot.setPadding(30,10,30,10);
                overlayTv=new TextView(this);
                overlayTv.setTextColor(Color.WHITE);overlayTv.setTextSize(16);
                overlayTv.setTypeface(Typeface.MONOSPACE);
                overlayTv.setText("00:00:00.00");
                overlayTv.setWidth((int)overlayTv.getPaint().measureText("00:00:00.00")+4);
                overlayRoot.addView(overlayTv);
                TextView close=new TextView(this);close.setText(" ✕");
                close.setTextColor(Color.WHITE);close.setTextSize(16);close.setPadding(16,0,4,0);
                close.setOnClickListener(v->{overlayDismissed=true;
                    try{wm.removeView(overlayRoot);}catch(Exception ignored){}overlayShown=false;});
                overlayRoot.addView(close);
                WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
                lp.gravity=Gravity.TOP|Gravity.START;lp.x=200;lp.y=90;
                final WindowManager.LayoutParams flp=lp;
                overlayTv.setOnTouchListener(new View.OnTouchListener(){
                    float dx,dy;int ox,oy;
                    public boolean onTouch(View v,MotionEvent e){
                        if(e.getAction()==MotionEvent.ACTION_DOWN){dx=e.getRawX();dy=e.getRawY();ox=flp.x;oy=flp.y;return true;}
                        if(e.getAction()==MotionEvent.ACTION_MOVE){
                            flp.x=ox+(int)(e.getRawX()-dx);flp.y=oy+(int)(e.getRawY()-dy);
                            try{wm.updateViewLayout(overlayRoot,flp);}catch(Exception ignored){}return true;}
                        return false;}});
                try{wm.addView(overlayRoot,lp);overlayShown=true;}catch(Exception ignored){}
            }else if(!want&&overlayShown){
                try{wm.removeView(overlayRoot);}catch(Exception ignored){}overlayShown=false;
            }
            if(overlayShown&&overlayTv!=null){
                java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("HH:mm:ss.SS",Locale.CHINA);
                overlayTv.setText(f.format(new Date(TimeSync.now())));
            }
        });
    }
    public void onAccessibilityEvent(AccessibilityEvent e){}
    public void onInterrupt(){}
    public void onDestroy(){
        if(exec!=null)exec.shutdownNow();
        mainHandler.post(()->{if(overlayShown)try{wm.removeView(overlayRoot);}catch(Exception ignored){}});
        super.onDestroy();
    }
}
