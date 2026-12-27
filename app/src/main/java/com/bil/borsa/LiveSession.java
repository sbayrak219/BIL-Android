package com.bil.borsa;
import android.content.*;import org.json.*;import java.math.*;import java.util.*;import java.util.function.BooleanSupplier;
final class LiveSession {
 final SharedPreferences prefs;final Account account;final BigDecimal perOrder,total;final String identity;double fee;
 String symbol="",pending="";BigDecimal qty=BigDecimal.ZERO,cost=BigDecimal.ZERO,spent=BigDecimal.ZERO,realized=BigDecimal.ZERO;
 long entered=0,lastBar=0;double high=0;boolean locked=false;
 LiveSession(Context c,Account account,BigDecimal perOrder,BigDecimal total)throws Exception{
  this.account=account;this.perOrder=perOrder;this.total=total;this.identity=account.identity();prefs=c.getSharedPreferences("live_journal",0);
  if(!prefs.getString("pending","").isEmpty()||prefs.getBoolean("locked",false))throw new IllegalStateException("Önceki emir belirsiz. Binance TR emirlerini kontrol et; yeni emir kilitli.");
  symbol=prefs.getString("symbol","");if(!symbol.isEmpty()){if(!identity.equals(prefs.getString("identity","")))throw new IllegalStateException("Önceki pozisyon için aynı API anahtarı gerekli");qty=new BigDecimal(prefs.getString("qty","0"));cost=new BigDecimal(prefs.getString("cost","0"));spent=new BigDecimal(prefs.getString("spent","0"));realized=new BigDecimal(prefs.getString("realized","0"));entered=prefs.getLong("entered",0);lastBar=prefs.getLong("lastBar",0);high=Double.parseDouble(prefs.getString("high","0"));if(qty.signum()<=0||cost.signum()<=0||entered<=0||!Double.isFinite(high))throw new IllegalStateException("Pozisyon kaydı hatalı");if(total.compareTo(spent)<0)throw new IllegalStateException("Önceki harcama sınırını karşılamıyor");}
  account.sync();JSONObject info=account.info();if(info.getInt("canTrade")!=1)throw new IllegalStateException("Hesapta işlem yetkisi yok");fee=Account.fee(info);save();
 }
 void save()throws Exception{if(!prefs.edit().putString("identity",identity).putString("symbol",symbol).putString("qty",qty.toPlainString()).putString("cost",cost.toPlainString()).putString("spent",spent.toPlainString()).putString("realized",realized.toPlainString()).putString("pending",pending).putBoolean("locked",locked).putLong("entered",entered).putLong("lastBar",lastBar).putString("high",String.valueOf(high)).commit())throw new IllegalStateException("Emir kaydı yazılamadı");}
 boolean exhausted(){return total.subtract(spent).compareTo(perOrder)<0||realized.compareTo(total.multiply(new BigDecimal("-.03")))<=0;}
 static BigDecimal d(JSONObject o,String k)throws JSONException{return new BigDecimal(o.getString(k));}
 static final class Fill{BigDecimal base=BigDecimal.ZERO,quote=BigDecimal.ZERO,baseFee=BigDecimal.ZERO,quoteFee=BigDecimal.ZERO;}
 Fill confirm(Market.Pair pair,String client,boolean buy)throws Exception{
  for(int attempt=0;attempt<6;attempt++){if(attempt>0)Thread.sleep(1800);JSONObject o=account.detail(client);if(!pair.symbol.equals(o.getString("symbol"))||o.getInt("side")!=(buy?0:1))throw new IOExceptionLike("Emir eşleşmedi");int status=o.getInt("status");if(status==-2||status==0||status==1||status==4)continue;if(status!=2&&status!=3&&status!=5&&status!=6)throw new IOExceptionLike("Emir durumu bilinmiyor");BigDecimal expected=d(o,"executedQty");if(expected.signum()==0)return new Fill();String id=o.getString("orderId");JSONArray trades=account.fills(pair.symbol,id);Fill f=new Fill();for(int i=0;i<trades.length();i++){JSONObject t=trades.getJSONObject(i);if(!id.equals(t.getString("orderId"))||!pair.symbol.equals(t.getString("symbol"))||t.getInt("isBuyer")!=(buy?1:0))throw new IOExceptionLike("İşlem kaydı eşleşmedi");BigDecimal b=d(t,"qty"),q=d(t,"quoteQty"),commission=d(t,"commission");if(b.signum()<=0||q.signum()<=0||commission.signum()<0)throw new IOExceptionLike("İşlem kaydı hatalı");f.base=f.base.add(b);f.quote=f.quote.add(q);String asset=t.getString("commissionAsset");if(asset.equals(pair.base))f.baseFee=f.baseFee.add(commission);else if(asset.equals("TRY"))f.quoteFee=f.quoteFee.add(commission);else if(commission.signum()>0)throw new IOExceptionLike("Üçüncü varlık komisyonu; manuel kontrol gerekli");}
   if(f.base.compareTo(expected)==0&&f.quote.signum()>0)return f;
  }throw new IOExceptionLike("Emir kesinleşmedi");
 }
 static final class IOExceptionLike extends Exception{IOExceptionLike(String s){super(s);}}
 Fill submit(Market.Pair pair,boolean buy,BigDecimal amount,BooleanSupplier permitted)throws Exception{
  if(!permitted.getAsBoolean())throw new InterruptedException("Robot durduruldu");
  pending="BIL"+UUID.randomUUID().toString().replace("-","").substring(0,25);save();
  if(!permitted.getAsBoolean()){pending="";save();throw new InterruptedException("Robot durduruldu");}
  // POST is never retried. A timeout or unknown result leaves the durable journal locked.
  try{account.order(pair.symbol,buy,amount,pending);}catch(Exception ignored){}
  try{return confirm(pair,pending,buy);}catch(Exception e){locked=true;save();throw new IOExceptionLike("Emir durumu belirsiz; Binance TR'de kontrol et");}
 }
 String tick(Market.Pair pair,Market.Quote q,BooleanSupplier permitted)throws Exception{
  if(locked||!permitted.getAsBoolean())return "";
  if(!symbol.isEmpty()&&!symbol.equals(pair.symbol))return "";
  if(symbol.isEmpty()){
   if(exhausted()||q.bar<=lastBar||!Strategy.buy(q.closed))return "";
   JSONObject info=account.info();fee=Account.fee(info);double[] book=Market.book(pair);if(!Strategy.acceptableSpread(book[0],book[1],fee))return "";
   BigDecimal amount=perOrder.min(total.subtract(spent)).setScale(pair.quotePrecision,RoundingMode.DOWN);BigDecimal reserve=amount.multiply(BigDecimal.valueOf(1+fee));
   if(reserve.compareTo(total.subtract(spent))>0)amount=total.subtract(spent).divide(BigDecimal.valueOf(1+fee),pair.quotePrecision,RoundingMode.DOWN);
   reserve=amount.multiply(BigDecimal.valueOf(1+fee));
   if(amount.signum()<=0||amount.compareTo(pair.minNotional().multiply(new BigDecimal("1.10")))<0||Account.free(info,"TRY").compareTo(reserve)<0)return "";
   lastBar=q.bar;Fill f=submit(pair,true,amount,permitted);
   if(f.base.signum()>0){qty=f.base.subtract(f.baseFee);cost=f.quote.add(f.quoteFee);if(qty.signum()<=0||cost.signum()<=0){locked=true;save();throw new IOExceptionLike("Alış kaydı hatalı");}symbol=pair.symbol;entered=System.currentTimeMillis();spent=spent.add(cost);high=0;}
   pending="";save();return symbol.isEmpty()?"Alış gerçekleşmedi":symbol+" • Gerçek alış doğrulandı";
  }
  double net=qty.doubleValue()*q.price*(1-fee-.0005)/cost.doubleValue()-1;high=Math.max(high,net);save();String reason=Strategy.exit(net,high,System.currentTimeMillis()-entered,Strategy.down(q.closed));if(reason.isEmpty())return "";
  JSONObject info=account.info();fee=Account.fee(info);BigDecimal amount=pair.sellQty(qty);if(Account.free(info,pair.base).compareTo(amount)<0)throw new IOExceptionLike("Robot pozisyon bakiyesi değişmiş; manuel kontrol");
  if(amount.multiply(BigDecimal.valueOf(q.price)).compareTo(pair.minNotional())<0)throw new IOExceptionLike("Satış asgari emir tutarı altında; manuel kontrol");
  Fill f=submit(pair,false,amount,permitted);if(f.base.signum()==0){pending="";locked=true;save();throw new IOExceptionLike("Satış gerçekleşmedi; manuel kontrol");}
  BigDecimal sold=f.base.add(f.baseFee);if(sold.compareTo(qty)>0){locked=true;save();throw new IOExceptionLike("Satış miktarı robot kaydını aştı");}
  BigDecimal basis=cost.multiply(sold).divide(qty,18,RoundingMode.HALF_UP);realized=realized.add(f.quote.subtract(f.quoteFee).subtract(basis));qty=qty.subtract(sold);cost=cost.subtract(basis);pending="";
  // Residual below market lot or notional is dust; do not sell pre-existing holdings.
  boolean dust=qty.signum()==0; if(!dust){try{dust=pair.sellQty(qty).multiply(BigDecimal.valueOf(q.price)).compareTo(pair.minNotional())<0;}catch(JSONException ex){dust=true;}}
  if(dust){symbol="";qty=BigDecimal.ZERO;cost=BigDecimal.ZERO;entered=0;high=0;}else{locked=true;save();throw new IOExceptionLike("Kısmi satış; kalan pozisyonu Binance TR'de kontrol et");}
  lastBar=q.bar;save();return pair.symbol+" • Gerçek satış doğrulandı ("+reason+")";
 }
}