package com.bil.borsa;
import org.json.*;import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.math.*;
final class Market {
 static final String[] PAIRS={"BTC_TRY","ETH_TRY","BNB_TRY","SOL_TRY","XRP_TRY"};
 static final class HttpError extends IOException {final int code;HttpError(int c){super("HTTP "+c);code=c;}}
 static Object get(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");
  try{int code=c.getResponseCode();if(code!=200)throw new HttpError(code);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>4000000)throw new IOException("Yanıt çok büyük");}Object r=new JSONTokener(new String(out.toByteArray(),StandardCharsets.UTF_8)).nextValue();if(r instanceof JSONObject&&((JSONObject)r).has("code")){JSONObject o=(JSONObject)r;if(o.getInt("code")!=0)throw new IOException("API kodu "+o.getInt("code"));return o.get("data");}return r;}}finally{c.disconnect();}
 }
 static final class Pair {
  final String symbol,base;final int type,quotePrecision,basePrecision;final JSONArray filters;final boolean oco;
  Pair(JSONObject o)throws JSONException{symbol=o.getString("symbol");base=o.getString("baseAsset");type=o.getInt("type");quotePrecision=o.getInt("quotePrecision");basePrecision=o.getInt("basePrecision");filters=o.getJSONArray("filters");JSONArray kinds=o.getJSONArray("orderTypes");boolean stop=false,limit=false;for(int i=0;i<kinds.length();i++){stop|="STOP_LOSS_LIMIT".equals(kinds.optString(i));limit|="LIMIT".equals(kinds.optString(i))||"LIMIT_MAKER".equals(kinds.optString(i));}oco=o.optInt("ocoEnable",0)==1&&stop&&limit;if(basePrecision<0||basePrecision>18||quotePrecision<0||quotePrecision>18)throw new JSONException("Hassasiyet");}
  String endpoint(String path){return type==1?"https://api.binance.me"+path.replace("/api/v1/depth","/api/v3/depth")+"?symbol="+symbol.replace("_",""):"https://cloudme-tr.2meta.app"+path+"?symbol="+symbol;}
  Protection.Plan protection(BigDecimal cost,BigDecimal owned,double fee,double last)throws JSONException{
   if(!oco)throw new JSONException("OCO desteklenmiyor");
   BigDecimal min=null,max=null,tick=null;
   for(int i=0;i<filters.length();i++){JSONObject f=filters.getJSONObject(i);if("PRICE_FILTER".equals(f.getString("filterType"))){min=new BigDecimal(f.getString("minPrice"));max=new BigDecimal(f.getString("maxPrice"));tick=new BigDecimal(f.getString("tickSize"));break;}}
   if(min==null||max==null||tick==null||tick.signum()<=0)throw new JSONException("Fiyat adımı doğrulanamadı");
   return Protection.plan(cost,sellQty(owned),fee,BigDecimal.valueOf(last),min,max,tick,minNotional());
  }
  BigDecimal minNotional()throws JSONException{BigDecimal min=BigDecimal.ZERO;for(int i=0;i<filters.length();i++){JSONObject f=filters.getJSONObject(i);if(f.has("minNotional"))min=min.max(new BigDecimal(f.getString("minNotional")));}return min;}
  BigDecimal sellQty(BigDecimal owned)throws JSONException{BigDecimal q=owned.setScale(basePrecision,RoundingMode.DOWN);for(int i=0;i<filters.length();i++){JSONObject f=filters.getJSONObject(i);String t=f.getString("filterType");if(!t.equals("LOT_SIZE")&&!t.equals("MARKET_LOT_SIZE"))continue;BigDecimal step=new BigDecimal(f.optString("stepSize","0")),max=new BigDecimal(f.optString("maxQty","0"));if(max.signum()>0)q=q.min(max);if(step.signum()>0)q=q.divide(step,0,RoundingMode.DOWN).multiply(step);}
   for(int i=0;i<filters.length();i++){JSONObject f=filters.getJSONObject(i);String t=f.getString("filterType");if(!t.equals("LOT_SIZE")&&!t.equals("MARKET_LOT_SIZE"))continue;BigDecimal step=new BigDecimal(f.optString("stepSize","0")),min=new BigDecimal(f.optString("minQty","0"));if(q.compareTo(min)<0||(step.signum()>0&&q.remainder(step).signum()!=0))throw new JSONException("Miktar filtresi");}if(q.signum()<=0)throw new JSONException("Miktar yetersiz");return q;}
 }
 static Map<String,Pair> catalog(boolean paper)throws Exception{
  JSONObject obj=(JSONObject)get("https://www.binance.tr/open/v1/common/symbols");JSONArray list=obj.getJSONArray("list");
  Map<String,Pair> eligible=new TreeMap<>();
  for(int i=0;i<list.length();i++){
   JSONObject o=list.optJSONObject(i);if(o==null)continue;
   String name=o.optString("symbol"),base=o.optString("baseAsset");int type=o.optInt("type");
   if(!UniversePolicy.eligible(name,base,o.optString("quoteAsset"),type,o.optInt("spotTradingEnable",0)))continue;
   if(!paper&&!Arrays.asList(PAIRS).contains(name))continue;
   JSONArray kinds=o.optJSONArray("orderTypes");if(kinds==null)continue;
   boolean market=false;for(int k=0;k<kinds.length();k++)market|="MARKET".equals(kinds.optString(k));
   if(!market)continue;
   try{eligible.put(name,new Pair(o));}catch(JSONException bad){/* skip incomplete market metadata */}
  }
  Map<String,Pair> found=new LinkedHashMap<>();
  for(String name:PAIRS)if(eligible.containsKey(name))found.put(name,eligible.remove(name));
  if(paper)found.putAll(eligible);
  if(found.isEmpty())throw new IOException("Desteklenen TRY çifti yok");return found;
 }
 static final class Quote {final double[] closed;final long bar;final double price,open;final double[][] candles;Quote(double[] c,long b,double p,double o,double[][] k){closed=c;bar=b;price=p;open=o;candles=k;}}
 static Quote fetch(Pair pair)throws Exception{return fetch(pair,false);}
 static Quote fetch(Pair pair,boolean includeLive)throws Exception{JSONArray a=(JSONArray)get(pair.endpoint("/api/v1/klines")+"&interval=1m&limit=60");List<Double> closed=new ArrayList<>();List<double[]> candles=new ArrayList<>();long now=System.currentTimeMillis(),bar=0,prev=0;double price=0,open=0;
  for(int i=0;i<a.length();i++){JSONArray row=a.getJSONArray(i);long time=row.getLong(0),end=row.getLong(6);double o=row.getDouble(1),h=row.getDouble(2),l=row.getDouble(3),c=row.getDouble(4);if(time<=prev||time>now+5000||end<time||!Double.isFinite(c)||!Double.isFinite(o)||!Double.isFinite(h)||!Double.isFinite(l)||l<=0||h<Math.max(o,c)||l>Math.min(o,c))throw new IOException("Geçersiz mum");if(prev>0&&time-prev!=60000){closed.clear();candles.clear();}prev=time;price=c;if(end<now||includeLive){double v=row.getDouble(5);if(!Double.isFinite(v)||v<0)throw new IOException("Hacim geçersiz");closed.add(c);candles.add(new double[]{o,h,l,c,v});bar=time;open=o;}}
  if(closed.size()<21||now-prev>120000||now-bar>180000)throw new IOException("Veri eski veya eksik");double[] arr=new double[closed.size()];for(int i=0;i<arr.length;i++)arr[i]=closed.get(i);return new Quote(arr,bar,price,open,candles.toArray(new double[0][]));}
 static double[] book(Pair pair)throws Exception{JSONObject b=(JSONObject)get(pair.endpoint("/api/v1/depth")+"&limit=5");double bid=b.getJSONArray("bids").getJSONArray(0).getDouble(0),ask=b.getJSONArray("asks").getJSONArray(0).getDouble(0);if(!Double.isFinite(bid)||!Double.isFinite(ask)||bid<=0||ask<bid)throw new IOException("Emir defteri geçersiz");return new double[]{bid,ask};}
}