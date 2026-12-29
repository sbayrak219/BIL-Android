package com.bil.borsa;
import android.app.Activity;import android.os.Bundle;import android.os.Build;import android.content.Intent;import android.view.View;import android.graphics.Color;
public class MainActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.WHITE);getWindow().setNavigationBarColor(Color.WHITE);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);View blank=new View(this);blank.setBackgroundColor(Color.WHITE);setContentView(blank);Intent i=new Intent(this,RobotService.class);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}
}