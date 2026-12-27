package com.bil.borsa;
import org.json.*;import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
final class Market {
 static final String SYMBOL="BTC_TRY";
 static class Candle {long time;double o,h,l,c;Candle(JSONArray a)throws JSONException{time=a.getLong(0);o=a.getDouble(1);h=a.getDouble(2);l=a.getDouble(3);c=a.getDouble(4);if(time<=0||!Double.isFinite(o)||!Double.isFinite(h)||!Double.isFinite(l)||!Double.isFinite(c)||l<=0||h<Math.max(o,c)||l>Math.min(o,c))throw new JSONException("Geçersiz mum");}}
 static class Quote {List<Candle> candles;double[] closed;long bar;double price;Quote(List<Candle> cs,double[] cl,long b,double p){candles=cs;closed=cl;bar=b;price=p;}}
 private int type=0;
 private Object get(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");
  try{int code=c.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>4000000)throw new IOException("Yanıt çok büyük");}Object result=new JSONTokener(new String(out.toByteArray(),StandardCharsets.UTF_8)).nextValue();if(result instanceof JSONObject){JSONObject o=(JSONObject)result;if(o.has("code")){if(o.getInt("code")!=0)throw new IOException("Borsa API hatası "+o.getInt("code"));return o.get("data");}}return result;}}finally{c.disconnect();}
 }
 Quote fetch()throws Exception{
  if(type==0){JSONObject symbols=(JSONObject)get("https://www.binance.tr/open/v1/common/symbols");JSONArray a=symbols.getJSONArray("list");for(int i=0;i<a.length();i++){JSONObject s=a.getJSONObject(i);if(SYMBOL.equals(s.getString("symbol"))){type=s.getInt("type");break;}}}
  String url;if(type==1)url="https://api.binance.me/api/v1/klines?symbol=BTCTRY";else if(type==3)url="https://cloudme-tr.2meta.app/api/v1/klines?symbol=BTC_TRY";else throw new IOException("BTC/TRY piyasa tipi desteklenmiyor: "+type);
  JSONArray a=(JSONArray)get(url+"&interval=1m&limit=60");List<Candle> cs=new ArrayList<>();List<Double> cl=new ArrayList<>();long now=System.currentTimeMillis(),bar=0,prev=0;
  for(int i=0;i<a.length();i++){JSONArray row=a.getJSONArray(i);Candle m=new Candle(row);if(m.time<=prev)throw new IOException("Mum sırası hatalı");prev=m.time;cs.add(m);if(row.getLong(6)<now){cl.add(m.c);bar=m.time;}}
  if(cs.isEmpty()||cl.size()<21||now-cs.get(cs.size()-1).time>120000||cs.get(cs.size()-1).time>now+5000)throw new IOException("Veri eski veya eksik");
  double[] arr=new double[cl.size()];for(int i=0;i<arr.length;i++)arr[i]=cl.get(i);return new Quote(cs,arr,bar,cs.get(cs.size()-1).c);
 }
}