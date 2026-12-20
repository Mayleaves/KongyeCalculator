package com.kongye.calculator;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.graphics.Bitmap;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Launch through the actual desktop aliases: direct MainActivity tests miss task removal. */
public final class ThemeDeviceTest extends Instrumentation {
    private WebView web;
    private Activity activity;
    private boolean returnOnly;
    @Override public void onCreate(Bundle args) {super.onCreate(args);returnOnly=args!=null&&"true".equals(args.getString("returnOnly"));start();}
    private WebView findWeb(View view) {
        if (view instanceof WebView) return (WebView)view;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){WebView found=findWeb(group.getChildAt(i));if(found!=null)return found;}
        }
        return null;
    }
    private Object js(String body) throws Exception {
        CountDownLatch ready=new CountDownLatch(1);
        String[] result=new String[1];
        runOnMainSync(()->web.evaluateJavascript("JSON.stringify((()=>{try{"+body+"}catch(e){return {jsError:e.stack}}})())",value->{result[0]=value;ready.countDown();}));
        if(!ready.await(10,TimeUnit.SECONDS))throw new AssertionError("WebView evaluation timed out");
        Object outer=new JSONTokener(result[0]).nextValue();
        if(!(outer instanceof String))throw new AssertionError("JavaScript failed: "+result[0]+" in "+body);
        return new JSONTokener((String)outer).nextValue();
    }
    private void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private void screenshot(String name) throws Exception {
        Bitmap bitmap=getUiAutomation().takeScreenshot();
        check(bitmap!=null,"Screenshot unavailable");
        try(FileOutputStream output=new FileOutputStream(new File(getTargetContext().getExternalFilesDir(null),name+".png"))){bitmap.compress(Bitmap.CompressFormat.PNG,100,output);}
        bitmap.recycle();
    }


    private Intent launcherIntent(int flags) {
        PackageManager pm=getTargetContext().getPackageManager();
        ComponentName dark=new ComponentName(getTargetContext(),"com.kongye.calculator.LauncherDark");
        boolean night=pm.getComponentEnabledSetting(dark)==PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(new ComponentName(getTargetContext(),"com.kongye.calculator.Launcher"+(night?"Dark":"Light"))).addFlags(flags);
    }
    private void launch() throws Exception {
        web=null;
        CountDownLatch created=new CountDownLatch(1);
        android.app.Application app=(android.app.Application)getTargetContext().getApplicationContext();
        android.app.Application.ActivityLifecycleCallbacks callback=new android.app.Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity value,Bundle state) {
                if(value.getComponentName().getClassName().equals("com.kongye.calculator.MainActivity")) {activity=value;created.countDown();}
            }
            @Override public void onActivityStarted(Activity value) {}
            @Override public void onActivityResumed(Activity value) {}
            @Override public void onActivityPaused(Activity value) {}
            @Override public void onActivityStopped(Activity value) {}
            @Override public void onActivitySaveInstanceState(Activity value,Bundle state) {}
            @Override public void onActivityDestroyed(Activity value) {}
        };
        activity=null;app.registerActivityLifecycleCallbacks(callback);
        Intent intent=launcherIntent(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        runOnMainSync(()->getTargetContext().startActivity(intent));
        created.await(10,TimeUnit.SECONDS);app.unregisterActivityLifecycleCallbacks(callback);
        check(activity!=null,"Launcher did not open canonical MainActivity");
        for(int i=0;i<100&&web==null;i++) {runOnMainSync(()->web=findWeb(activity.getWindow().getDecorView()));SystemClock.sleep(60);}
        check(web!=null,"WebView unavailable");
        for(int i=0;i<100;i++) {if(Boolean.TRUE.equals(js("return document.documentElement.dataset.ready==='true'")))break;SystemClock.sleep(60);}
        SystemClock.sleep(2300);
        check(activity.getComponentName().getClassName().equals("com.kongye.calculator.MainActivity"),"Calculator still uses an icon alias component");
        android.app.ActivityManager tasks=getTargetContext().getSystemService(android.app.ActivityManager.class);
        check(tasks.getAppTasks().stream().anyMatch(task -> {
            ComponentName root=task.getTaskInfo().baseIntent.getComponent();
            return root!=null&&root.getClassName().equals("com.kongye.calculator.MainActivity");
        }),"Task identity still belongs to a switchable icon alias");
    }
    @Override public void onStart() {
        Bundle report=new Bundle();String original=null,savedState=null;
        try {
            launch();
            original=(String)js("return theme;");
            savedState=(String)js("return JSON.stringify({history,lastAnswer,previousAnswer});");
            if(returnOnly) {
                js("window.themeSessionMarker='keep';replaceExpression('7+8');return true;");
                for(int i=0;i<3;i++) {
                    js("document.getElementById('toggle-theme').click();return true;");SystemClock.sleep(900);
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);SystemClock.sleep(2400);
                    screenshot("qa-back-desktop-"+i);
                    if(activity.isFinishing()||activity.isDestroyed()) {
                        launch();
                        check(Boolean.TRUE.equals(js("return tokens.length===0;")),"A completed Back exit restored the old draft");
                        js("window.themeSessionMarker='keep';replaceExpression('7+8');return true;");
                    } else {
                        Intent reopen=launcherIntent(Intent.FLAG_ACTIVITY_NEW_TASK);
                        runOnMainSync(()->getTargetContext().startActivity(reopen));SystemClock.sleep(1100);
                        check(Boolean.TRUE.equals(js("return themeSessionMarker==='keep'&&serializeTokens(tokens)==='7+8';")),"Back/icon reentry lost calculator state");
                    }
                }
                report.putString("stream","PASS: 3 theme changes followed by actual Back-to-desktop and launcher-icon reentry\n");
            } else for(int round=0;round<2;round++) {
                js("window.themeSessionMarker='keep';replaceExpression('7+8');return true;");
                ComponentName foregroundIcon=launcherIntent(0).getComponent();
                for(int i=0;i<9;i++) {
                    js("document.getElementById('toggle-theme').click();return true;");
                    SystemClock.sleep(450);
                    check(!activity.isFinishing()&&!activity.isDestroyed(),"Desktop-launched activity closed on theme toggle "+i);
                    check(Boolean.TRUE.equals(js("return window.themeSessionMarker==='keep'&&serializeTokens(tokens)==='7+8';")),"Expression or WebView lost on theme toggle");
                    boolean nowDark=Boolean.TRUE.equals(js("return theme==='dark';"));
                    check(foregroundIcon.equals(launcherIntent(0).getComponent()),"Desktop component changed while calculator was visible");
                    check(getTargetContext().getSharedPreferences("calculator_shell",0).getBoolean(CalculatorApplication.ICON_PENDING,false),"Theme change did not defer the desktop icon");
                    android.app.ActivityManager tasks=getTargetContext().getSystemService(android.app.ActivityManager.class);
                    android.app.ActivityManager.TaskDescription description=tasks.getAppTasks().stream()
                        .map(task->task.getTaskInfo()).filter(info->info.id==activity.getTaskId()).findFirst().get().taskDescription;
                    check(description.getPrimaryColor()==android.graphics.Color.parseColor(nowDark?"#1C1F27":"#FFFFFF"),"Task appearance did not update with UI theme");
                    if(android.os.Build.VERSION.SDK_INT>=28) {
                        int resource=(Integer)android.app.ActivityManager.TaskDescription.class.getMethod("getIconResource").invoke(description);
                        check(resource==(nowDark?R.mipmap.ic_launcher_dark:R.mipmap.ic_launcher_light),"Wrong task theme icon resource");
                    }
                    if(round==0&&i<2)screenshot("qa-theme-"+(nowDark?"dark":"light"));
                }
                // A quick Home/reentry must cancel a queued icon swap rather than mutate the
                // launcher while the returning calculator is visible.
                getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
                SystemClock.sleep(350);
                check(foregroundIcon.equals(launcherIntent(0).getComponent()),"Desktop icon changed during return animation");
                Intent quickReopen=launcherIntent(Intent.FLAG_ACTIVITY_NEW_TASK);
                runOnMainSync(()->getTargetContext().startActivity(quickReopen));
                SystemClock.sleep(CalculatorApplication.ICON_SYNC_DELAY_MS+250);
                check(foregroundIcon.equals(launcherIntent(0).getComponent()),"Queued icon swap was not canceled on quick reentry");
                // Re-enter from Home with the current icon without replacing the live calculator.
                getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
                SystemClock.sleep(700);
                boolean expectedDark=Boolean.TRUE.equals(js("return theme==='dark';"));
                ComponentName expectedIcon=new ComponentName(getTargetContext(),"com.kongye.calculator.Launcher"+(expectedDark?"Dark":"Light"));
                for(int n=0;n<40&&!expectedIcon.equals(launcherIntent(0).getComponent());n++)SystemClock.sleep(100);
                check(expectedIcon.equals(launcherIntent(0).getComponent()),"Background transition did not synchronize desktop icon");
                ComponentName otherIcon=new ComponentName(getTargetContext(),"com.kongye.calculator.Launcher"+(expectedDark?"Light":"Dark"));
                check(getTargetContext().getPackageManager().getComponentEnabledSetting(otherIcon)==PackageManager.COMPONENT_ENABLED_STATE_DISABLED,"Background sync left duplicate desktop icons");
                check(!getTargetContext().getSharedPreferences("calculator_shell",0).getBoolean(CalculatorApplication.ICON_PENDING,true),"Icon sync is still pending in the background");
                Intent reopen=launcherIntent(Intent.FLAG_ACTIVITY_NEW_TASK);
                runOnMainSync(()->getTargetContext().startActivity(reopen));SystemClock.sleep(700);
                check(!activity.isFinishing()&&!activity.isDestroyed(),"Home/icon reentry replaced calculator");
                check(Boolean.TRUE.equals(js("return themeSessionMarker==='keep'&&serializeTokens(tokens)==='7+8';")),"Home/icon reentry lost current expression");
                if(round==0) {
                    runOnMainSync(()->activity.finish());waitForIdleSync();launch();
                    check(Boolean.TRUE.equals(js("return tokens.length===0;")),"Cold launch restored a draft");
                }
            }
            if(!returnOnly)report.putString("stream","PASS: both desktop aliases, 18 theme toggles, no foreground alias replacement, immediate task icons, quick reentry cancellation, single matching icon after background, live expression and Home/reentry preserved\n");
        } catch(Throwable e) {
            java.io.StringWriter trace=new java.io.StringWriter();e.printStackTrace(new java.io.PrintWriter(trace));
            report.putString("stream","FAIL: "+trace+"\n");
        } finally {
            if(original!=null&&web!=null&&!activity.isDestroyed()) {
                try {
                    js("setTheme("+JSONObject.quote(original)+");const before="+savedState+";history=before.history;lastAnswer=before.lastAnswer;previousAnswer=before.previousAnswer;replaceExpression('');retain();return true;");
                } catch(Exception ignored) {}
            }
        }
        finish(report.getString("stream").startsWith("PASS")?Activity.RESULT_OK:Activity.RESULT_CANCELED,report);
    }
}
