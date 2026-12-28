package com.bil.borsa;
import okhttp3.*;import org.json.*;import java.util.*;import java.util.concurrent.*;
final class LiveFeed {
 final OkHttpClient client=new OkHttpClient.Builder().pingInterval(30,TimeUnit.SECONDS).build();
 final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
 final Map<String,State> states=new ConcurrentHashMap<>();final List<WebSocket> sockets=new CopyOnWriteArrayList<>();volatile boolean stopped;
 static final class State {
 final TreeMap<Long,double[]> bars=new TreeMap<>();long event=0,seen=0;String signal="BEKLE";
 synchronized void clear(){bars.clear();event=0;seen=0;signal="BEKLE";}
 synchronized void accept(JSONObject d)throws Exception{JSONObject k=d.getJSONObject("k");if(!"1m".equals(k.getString("i")))return;long t=k.getLong("t"),e=d.getLong("E"),now=System.currentTimeMillis();if(e<event||Math.abs(now-e)>60000||t%60000!=0)return;
 double[] a={k.getDouble("o"),k.getDouble("h"),k.getDouble("l"),k.getDouble("c"),k.getDouble("v")};for(double v:a)if(!Double.isFinite(v))return;if(a[2]<=0||a[1]<Math.max(a[0],a[3])||a[2]>Math.min(a[0],a[3])||a[4]<0)return;
 if(!bars.isEmpty()&&t>bars.lastKey()+60000)bars.clear();if(!bars.isEmpty()&&t<bars.lastKey())return;bars.put(t,a);while(bars.size()>60)bars.pollFirstEntry();event=e;seen=android.os.SystemClock.elapsedRealtime();if(bars.size()>=21){CandleAnalysis.Result r=CandleAnalysis.analyze(bars.values().toArray(new double[0][]));signal=r.buy?"AL":r.sell?"SAT":"BEKLE";}}
 synchronized String read(){if(seen==0||android.os.SystemClock.elapsedRealtime()-seen>90000)return "VERİ BEKLENİYOR";return bars.size()<21?"CANLI • öğreniyor "+bars.size()+"/21":signal;}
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
