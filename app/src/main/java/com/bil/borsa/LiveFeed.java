package com.bil.borsa;
import okhttp3.*;import org.json.*;import java.util.*;import java.util.concurrent.*;
final class LiveFeed {
 final OkHttpClient client=new OkHttpClient.Builder().pingInterval(30,TimeUnit.SECONDS).build();
 final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
 final Map<String,State> states=new ConcurrentHashMap<>();final List<WebSocket> sockets=new CopyOnWriteArrayList<>();volatile boolean stopped;
 static final class State {
 volatile long seen;
 private long previousTime=-1; private double previousOpen,previousClose;
 volatile boolean pattern001,pattern002,pattern003,pattern004,pattern005,pattern006,pattern007,pattern008,pattern009,pattern010,pattern011;
 static boolean matches011(double o1,double c1,double o2,double c2){return o1>c1 && c2>o2 && o2<=c1 && c2>=o1 && c2-o2>o1-c1;}
 static boolean matches010(double o,double c,double h,double l){double range=h-l,body=Math.abs(o-c),upper=h-Math.max(o,c),lower=Math.min(o,c)-l;return range>0 && upper>=0 && lower>=0 && body<=range*0.05 && upper<=range*0.05 && lower>=range*0.90;}
 static boolean matches009(double o,double c,double h,double l){double body=c-o;return body>0 && h-c>=2*body && o-l<=body*0.1 && h>=c && l<=o;}
 static boolean matches008(double o,double c,double h,double l){double body=c-o;return body>0 && o-l>=2*body && h-c<=body*0.1 && h>=c && l<=o;}
 private long olderTime=-1; private double olderOpen,olderClose;
 static boolean matches007(double o1,double c1,double o2,double c2,double o3,double c3){double b=c1-o1;return b>0 && Math.abs(o2-c2)<=b*0.25 && Math.abs((o2+c2)/2-c1)<=b*0.25 && o3-c3>=b*0.5 && c3<(o1+c1)/2;}
 static boolean matches006(double o1,double c1,double o2,double c2){return c1>o1 && o2>c2 && o2<=c1 && c2>=o1 && o2-c2<=(c1-o1)*0.5;}
 static boolean matches005(double o1,double c1,double o2,double c2){return c1>o1 && o2>c2 && o2>=c1 && c2<=o1 && o2-c2>c1-o1;}
 static boolean matches004(double o,double c,double h,double l){double range=h-l,body=Math.abs(o-c),upper=h-Math.max(o,c),lower=Math.min(o,c)-l;return range>0 && upper>=0 && lower>=0 && body<=range*0.05 && lower<=range*0.05 && upper>=range*0.90;}
 static boolean matches003(double o,double c,double h,double l){double body=o-c;return body>0 && h-o>=2*body && c-l<=body*0.1 && h>=o && l<=c;}
 static boolean matches002(double o,double c,double h,double l){double body=o-c;return body>0 && c-l>=2*body && h-o<=body*0.1 && h>=o && l<=c;}
 static boolean matches001(double o1,double c1,double o2,double c2){return c1>o1 && c2<o2 && Math.min(c1,o2)-Math.max(o1,c2)>(c1-o1)/2.0;}
 synchronized void clear(){seen=0;previousTime=-1;pattern001=false;pattern002=false;pattern003=false;pattern004=false;pattern005=false;pattern006=false;pattern007=false;pattern008=false;pattern009=false;pattern010=false;pattern011=false;olderTime=-1;}
 synchronized void accept(JSONObject d)throws Exception{JSONObject k=d.getJSONObject("k");seen=android.os.SystemClock.elapsedRealtime();if(!k.getBoolean("x"))return;long t=k.getLong("t");double o=k.getDouble("o"),c=k.getDouble("c");if(t<=previousTime)return;pattern011=previousTime>=0 && t-previousTime==60000 && matches011(previousOpen,previousClose,o,c);if(pattern011)android.util.Log.i("BIL","011 Boga Yutma: "+d.optString("s",k.optString("s"))+" "+t);pattern010=matches010(o,c,k.getDouble("h"),k.getDouble("l"));if(pattern010)android.util.Log.i("BIL","010 Yusufcuk Doji: "+d.optString("s",k.optString("s"))+" "+t);pattern009=matches009(o,c,k.getDouble("h"),k.getDouble("l"));if(pattern009)android.util.Log.i("BIL","009 Ters Cekic: "+d.optString("s",k.optString("s"))+" "+t);pattern008=matches008(o,c,k.getDouble("h"),k.getDouble("l"));if(pattern008)android.util.Log.i("BIL","008 Cekic: "+d.optString("s",k.optString("s"))+" "+t);pattern007=olderTime>=0 && previousTime-olderTime==60000 && t-previousTime==60000 && matches007(olderOpen,olderClose,previousOpen,previousClose,o,c);if(pattern007)android.util.Log.i("BIL","007 Aksam Yildizi: "+d.optString("s",k.optString("s"))+" "+t);pattern006=previousTime>=0 && t-previousTime==60000 && matches006(previousOpen,previousClose,o,c);if(pattern006)android.util.Log.i("BIL","006 Ayi Harami: "+d.optString("s",k.optString("s"))+" "+t);pattern005=previousTime>=0 && t-previousTime==60000 && matches005(previousOpen,previousClose,o,c);if(pattern005)android.util.Log.i("BIL","005 Ayi Yutma: "+d.optString("s",k.optString("s"))+" "+t);pattern004=matches004(o,c,k.getDouble("h"),k.getDouble("l"));if(pattern004)android.util.Log.i("BIL","004 Mezar Tasi Doji: "+d.optString("s",k.optString("s"))+" "+t);pattern003=matches003(o,c,k.getDouble("h"),k.getDouble("l"));if(pattern003)android.util.Log.i("BIL","003 Kayan Yildiz: "+d.optString("s",k.optString("s"))+" "+t);pattern002=matches002(o,c,k.getDouble("h"),k.getDouble("l"));if(pattern002)android.util.Log.i("BIL","002 Asili Adam: "+d.optString("s",k.optString("s"))+" "+t);pattern001=previousTime>=0 && t-previousTime==60000 && matches001(previousOpen,previousClose,o,c);if(pattern001)android.util.Log.i("BIL","001 Karanlik Bulut Ortusu: "+d.optString("s",k.optString("s"))+" "+t);olderTime=previousTime;olderOpen=previousOpen;olderClose=previousClose;previousTime=t;previousOpen=o;previousClose=c;}
 }
 void start(Map<String,Market.Pair> pairs){for(int type:new int[]{1,3}){List<String> names=new ArrayList<>();for(Market.Pair p:pairs.values()){states.putIfAbsent(p.symbol,new State());if(p.type==type)names.add(p.symbol);}for(int i=0;i<names.size();i+=50){List<String> group=new ArrayList<>(names.subList(i,Math.min(i+50,names.size())));connect(type,group,2);}}}
 void connect(int type,List<String> group,int delay){if(stopped)return;String host=type==1?"wss://stream-cloud.binance.tr":"wss://stream-tr.2meta.app";Map<String,String> lookup=new HashMap<>();List<String> streams=new ArrayList<>();for(String s:group){String key=(type==1?s.replace("_",""):s).toLowerCase(Locale.ROOT)+"@kline_1m";lookup.put(key,s);streams.add(key);}
 WebSocket ws=client.newWebSocket(new Request.Builder().url(host+"/stream?streams="+String.join("/",streams)).build(),new WebSocketListener(){boolean ended=false;int retry=delay;
 @Override public void onMessage(WebSocket w,String msg){if(stopped||ended)return;try{JSONObject o=new JSONObject(msg);String s=lookup.get(o.getString("stream"));if(s!=null){states.get(s).accept(o.getJSONObject("data"));retry=2;}}catch(Exception ignored){}}
 synchronized void end(WebSocket w){if(ended)return;ended=true;sockets.remove(w);for(String s:group)states.get(s).clear();if(!stopped)try{timer.schedule(()->connect(type,group,Math.min(60,retry*2)),retry,TimeUnit.SECONDS);}catch(RejectedExecutionException ignored){}}
 @Override public void onFailure(WebSocket w,Throwable t,Response r){end(w);}
 @Override public void onClosed(WebSocket w,int c,String r){end(w);}
 @Override public void onClosing(WebSocket w,int c,String r){w.close(1000,null);}
 });sockets.add(ws);if(stopped)ws.cancel();}
 void close(){stopped=true;timer.shutdownNow();for(WebSocket w:sockets)w.cancel();client.dispatcher().executorService().shutdown();client.connectionPool().evictAll();}
}
