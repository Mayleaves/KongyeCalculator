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
    @Override public void onCreate(Bundle args) {super.onCreate(args);start();}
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
        ActivityMonitor monitor=addMonitor("com.kongye.calculator.MainActivity",null,false);
        Intent intent=launcherIntent(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        runOnMainSync(()->getTargetContext().startActivity(intent));
        activity=waitForMonitorWithTimeout(monitor,10000);removeMonitor(monitor);
        check(activity!=null,"Launcher did not open MainActivity");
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
            for(int round=0;round<2;round++) {
                js("window.themeSessionMarker='keep';replaceExpression('7+8');return true;");
                for(int i=0;i<8;i++) {
                    js("document.getElementById('toggle-theme').click();return true;");
                    SystemClock.sleep(450);
                    check(!activity.isFinishing()&&!activity.isDestroyed(),"Desktop-launched activity closed on theme toggle "+i);
                    check(Boolean.TRUE.equals(js("return window.themeSessionMarker==='keep'&&serializeTokens(tokens)==='7+8';")),"Expression or WebView lost on theme toggle");
                    boolean nowDark=Boolean.TRUE.equals(js("return theme==='dark';"));
                    PackageManager pm=getTargetContext().getPackageManager();
                    ComponentName enabled=new ComponentName(getTargetContext(),"com.kongye.calculator.Launcher"+(nowDark?"Dark":"Light"));
                    ComponentName disabled=new ComponentName(getTargetContext(),"com.kongye.calculator.Launcher"+(nowDark?"Light":"Dark"));
                    check(pm.getComponentEnabledSetting(enabled)!=PackageManager.COMPONENT_ENABLED_STATE_DISABLED,"Matching icon is not enabled");
                    check(pm.getComponentEnabledSetting(disabled)==PackageManager.COMPONENT_ENABLED_STATE_DISABLED,"Old icon remains enabled");
                    if(round==0&&i<2)screenshot("qa-theme-"+(nowDark?"dark":"light"));
                }
                // Re-enter from Home with the current icon without replacing the live calculator.
                getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
                SystemClock.sleep(300);
                Intent reopen=launcherIntent(Intent.FLAG_ACTIVITY_NEW_TASK);
                runOnMainSync(()->getTargetContext().startActivity(reopen));SystemClock.sleep(700);
                check(!activity.isFinishing()&&!activity.isDestroyed(),"Home/icon reentry replaced calculator");
                check(Boolean.TRUE.equals(js("return themeSessionMarker==='keep'&&serializeTokens(tokens)==='7+8';")),"Home/icon reentry lost current expression");
                if(round==0) {
                    js("document.getElementById('toggle-theme').click();return true;");SystemClock.sleep(300);
                    runOnMainSync(()->activity.finish());waitForIdleSync();launch();
                    check(Boolean.TRUE.equals(js("return tokens.length===0;")),"Cold launch restored a draft");
                }
            }
            report.putString("stream","PASS: both desktop aliases, 17 theme toggles, same live Activity/WebView/expression, single matching icon, Home/reentry and cold relaunch\n");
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
