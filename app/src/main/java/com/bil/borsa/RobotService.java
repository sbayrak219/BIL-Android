package com.bil.borsa;
import android.app.*;import android.content.*;import android.os.*;import java.util.concurrent.*;
public class RobotService extends Service {
 static volatile boolean running=false;static volatile String status="Piyasa bağlantısı kapalı";
 static final String CHANNEL="bil_robot";static final int ID=71;
 final Handler h=new Handler(Looper.getMainLooper());final ExecutorService worker=Executors.newSingleThreadExecutor();final Market market=new Market();final Engine engine=new Engine();int errors=0;boolean busy=false;boolean alive=true;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){if(i!=null&&"STOP".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}if(running)return START_NOT_STICKY;
 if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"BİL robot durumu",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(c);}
 status="Binance TR bağlantısı kuruluyor";running=true;try{startForeground(ID,notification());}catch(Exception e){running=false;status="Robot servisi başlatılamadı";stopSelf();return START_NOT_STICKY;}h.post(poll);return START_NOT_STICKY;}
 Notification notification(){PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,RobotService.class).setAction("STOP"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);return b.setSmallIcon(android.R.drawable.ic_popup_sync).setContentTitle("BİL • Sanal robot").setContentText(status).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Durdur",stop).build();}
 void notifyState(){if(running)try{getSystemService(NotificationManager.class).notify(ID,notification());}catch(Exception ignored){}}
 final Runnable poll=new Runnable(){public void run(){if(!alive||!running||busy)return;busy=true;worker.execute(()->{try{Market.Quote q=market.fetch();h.post(()->{busy=false;if(!alive||!running)return;errors=0;String action=engine.tick(q.price,q.closed,q.bar);status=action.isEmpty()?"Binance TR canlı mumları izleniyor":action;notifyState();if(engine.locked){stopSelf();return;}h.postDelayed(poll,15000);});}catch(Exception ex){h.post(()->{busy=false;if(!alive||!running)return;errors++;status="Veri alınamadı • işlem yok";notifyState();if(errors>=3){stopSelf();return;}h.postDelayed(poll,15000L*(1L<<errors));});}});}};
 @Override public void onDestroy(){alive=false;running=false;status="Piyasa bağlantısı kapalı";h.removeCallbacksAndMessages(null);worker.shutdownNow();stopForeground(true);super.onDestroy();}
}