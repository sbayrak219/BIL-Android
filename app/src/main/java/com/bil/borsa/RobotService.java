package com.bil.borsa;
import android.app.*;import android.content.*;import android.os.*;import java.util.concurrent.*;
public class RobotService extends Service {
 final ExecutorService worker=Executors.newSingleThreadExecutor();volatile boolean alive=true;volatile LiveFeed feed;boolean started=false;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){if(started)return START_NOT_STICKY;started=true;NotificationManager nm=getSystemService(NotificationManager.class);if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("bil_connection","BİL",NotificationManager.IMPORTANCE_LOW));Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"bil_connection"):new Notification.Builder(this);startForeground(71,b.setSmallIcon(android.R.drawable.ic_popup_sync).setOngoing(true).build());worker.execute(()->{while(alive){try{java.util.Map<String,Market.Pair> pairs=Market.catalog(true);LiveFeed f=new LiveFeed();feed=f;if(!alive){f.close();return;}f.start(pairs);return;}catch(Exception e){try{Thread.sleep(60000);}catch(InterruptedException stop){return;}}}});return START_NOT_STICKY;}
 @Override public void onDestroy(){alive=false;worker.shutdownNow();if(feed!=null)feed.close();stopForeground(true);super.onDestroy();}
}