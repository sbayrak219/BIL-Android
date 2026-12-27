package com.bil.borsa;
import android.app.*;import android.content.*;import android.os.*;import java.util.*;import java.util.concurrent.*;import java.math.*;
public class RobotService extends Service {
 static volatile boolean running=false;static volatile String status="Piyasa bağlantısı kapalı";static volatile Config next;
 static final class Config{final Account account;final BigDecimal per,total;Config(Account a,BigDecimal p,BigDecimal t){account=a;per=p;total=t;}}
 static final String CHANNEL="bil_robot";static final int ID=71;
 final Handler h=new Handler(Looper.getMainLooper());final ExecutorService worker=Executors.newSingleThreadExecutor();volatile boolean alive=true;boolean busy=false,liveMode=false;int errors=0;long refresh=0;Map<String,Market.Pair> pairs=new LinkedHashMap<>();PaperBook paper;LiveSession live;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){if(i!=null&&"STOP".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}if(running){next=null;return START_NOT_STICKY;}
 Config config=next;next=null;liveMode=config!=null;if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"BİL robot durumu",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(c);}
 status="Binance TR bağlantısı kuruluyor";running=true;try{startForeground(ID,notification());}catch(Exception e){running=false;status="Robot servisi başlatılamadı";stopSelf();return START_NOT_STICKY;}
 worker.execute(()->{try{if(liveMode)live=new LiveSession(this,config.account,config.per,config.total);else paper=new PaperBook(this);h.post(()->{if(alive&&running)h.post(poll);});}catch(Exception ex){h.post(()->fail(ex.getMessage()));}});return START_NOT_STICKY;}
 Notification notification(){PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,RobotService.class).setAction("STOP"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);return b.setSmallIcon(android.R.drawable.ic_popup_sync).setContentTitle(liveMode?"BİL • GERÇEK İŞLEM":"BİL • Sanal robot").setContentText(status).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Durdur",stop).build();}
 void notifyState(){if(running)try{getSystemService(NotificationManager.class).notify(ID,notification());}catch(Exception ignored){}}
 void fail(String reason){if(!alive)return;status=reason==null?"Robot güvenlik nedeniyle durdu":reason;notifyState();stopSelf();}
 final Runnable poll=new Runnable(){public void run(){if(!alive||!running||busy)return;busy=true;worker.execute(()->{try{
  if(System.currentTimeMillis()-refresh>600000||pairs.isEmpty()){pairs=Market.catalog();refresh=System.currentTimeMillis();}
  String held=liveMode?live.symbol:paper.symbol;if(!held.isEmpty()&&!pairs.containsKey(held))throw new IllegalStateException("Pozisyonun piyasa bilgisi bulunamadı; Binance TR'yi kontrol et");
  if(liveMode&&held.isEmpty()&&live.exhausted())throw new IllegalStateException("Oturum harcama veya zarar sınırına ulaştı");
  if(!liveMode&&paper.engine.locked)throw new IllegalStateException("Sanal risk sınırı; robot durdu");
  int ok=0;String action="";for(Market.Pair pair:pairs.values()){if(!alive||!running)break;if(!held.isEmpty()&&!held.equals(pair.symbol))continue;Market.Quote q;try{q=Market.fetch(pair);}catch(Market.HttpError e){if(e.code==429||e.code==418)throw e;continue;}catch(Exception ex){continue;}ok++;
    action=liveMode?live.tick(pair,q,()->alive&&running&&!Thread.currentThread().isInterrupted()):paper.tick(pair,q);if(!action.isEmpty())break;
  }
  if(ok==0)throw new java.io.IOException("Güncel piyasa verisi alınamadı");
  final String msg=action.isEmpty()?(held.isEmpty()?ok+" TRY çifti izleniyor":held+" pozisyonu izleniyor"):action;
  h.post(()->{busy=false;if(!alive||!running)return;errors=0;status=msg;notifyState();h.postDelayed(poll,15000);});
 }catch(Exception ex){h.post(()->{busy=false;if(!alive||!running)return;errors++;if(ex instanceof IllegalStateException||ex instanceof LiveSession.IOExceptionLike||liveMode||(ex instanceof Market.HttpError&&(((Market.HttpError)ex).code==429||((Market.HttpError)ex).code==418))||errors>=3){fail(ex.getMessage());return;}status="Veri alınamadı • yeni işlem yok";notifyState();h.postDelayed(poll,15000L*(1L<<errors));});}});}};
 @Override public void onDestroy(){alive=false;running=false;if(status.endsWith("izleniyor")||status.contains("doğrulandı")||status.contains("kuruluyor"))status="Robot durdu; varsa açık pozisyon Binance TR'de kalır";h.removeCallbacksAndMessages(null);worker.shutdownNow();stopForeground(true);super.onDestroy();}
}