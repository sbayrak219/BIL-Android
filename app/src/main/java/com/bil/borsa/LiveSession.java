package com.bil.borsa;
import android.content.*;import org.json.*;import java.math.*;import java.util.*;import java.util.function.BooleanSupplier;
final class LiveSession {
 final SharedPreferences prefs;final Account account;final BigDecimal perOrder,total;final String identity;double fee;
 String symbol="",pending="",stopId="",targetId="",listId="";BigDecimal protectedQty=BigDecimal.ZERO,trigger=BigDecimal.ZERO,limit=BigDecimal.ZERO,target=BigDecimal.ZERO;BigDecimal qty=BigDecimal.ZERO,cost=BigDecimal.ZERO,spent=BigDecimal.ZERO,realized=BigDecimal.ZERO;
 long entered=0,lastBar=0;double high=0;boolean locked=false;
 LiveSession(Context c,Account account,BigDecimal perOrder,BigDecimal total)throws Exception{
  this.account=account;this.perOrder=perOrder;this.total=total;this.identity=account.identity();prefs=c.getSharedPreferences("live_journal",0);
  if(!prefs.getString("pending","").isEmpty()||prefs.getBoolean("locked",false))throw new IllegalStateException("Önceki emir belirsiz. Binance TR emirlerini kontrol et; yeni emir kilitli.");
  symbol=prefs.getString("symbol","");if(symbol.isEmpty()&&identity.equals(prefs.getString("identity",""))){spent=new BigDecimal(prefs.getString("spent","0"));realized=new BigDecimal(prefs.getString("realized","0"));lastBar=prefs.getLong("lastBar",0);}if(!symbol.isEmpty()){if(!identity.equals(prefs.getString("identity","")))throw new IllegalStateException("Önceki pozisyon için aynı API anahtarı gerekli");qty=new BigDecimal(prefs.getString("qty","0"));cost=new BigDecimal(prefs.getString("cost","0"));spent=new BigDecimal(prefs.getString("spent","0"));realized=new BigDecimal(prefs.getString("realized","0"));entered=prefs.getLong("entered",0);lastBar=prefs.getLong("lastBar",0);high=Double.parseDouble(prefs.getString("high","0"));if(qty.signum()<=0||cost.signum()<=0||entered<=0||!Double.isFinite(high))throw new IllegalStateException("Pozisyon kaydı hatalı");stopId=prefs.getString("stopId","");targetId=prefs.getString("targetId","");listId=prefs.getString("listId","");protectedQty=new BigDecimal(prefs.getString("protectedQty","0"));trigger=new BigDecimal(prefs.getString("trigger","0"));limit=new BigDecimal(prefs.getString("limit","0"));target=new BigDecimal(prefs.getString("target","0"));if(stopId.isEmpty()||targetId.isEmpty()||listId.isEmpty()||protectedQty.signum()<=0||protectedQty.compareTo(qty)>0||trigger.signum()<=0||limit.signum()<=0||target.signum()<=0)throw new IllegalStateException("Önceki pozisyonun borsa koruması doğrulanmamış; Binance TR'de kontrol et");}
  account.sync();JSONObject info=account.info();if(info.getInt("canTrade")!=1)throw new IllegalStateException("Hesapta işlem yetkisi yok");fee=Account.fee(info);save();
 }
 void save()throws Exception{if(!prefs.edit().putString("identity",identity).putString("symbol",symbol).putString("qty",qty.toPlainString()).putString("cost",cost.toPlainString()).putString("spent",spent.toPlainString()).putString("realized",realized.toPlainString()).putString("pending",pending).putString("stopId",stopId).putString("targetId",targetId).putString("listId",listId).putString("protectedQty",protectedQty.toPlainString()).putString("trigger",trigger.toPlainString()).putString("limit",limit.toPlainString()).putString("target",target.toPlainString()).putBoolean("locked",locked).putLong("entered",entered).putLong("lastBar",lastBar).putString("high",String.valueOf(high)).commit())throw new IllegalStateException("Emir kaydı yazılamadı");}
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
   if(!pair.oco||exhausted()||q.bar<=lastBar||!Strategy.buy(q.closed))return "";
   JSONObject info=account.info();fee=Account.fee(info);double[] book=Market.book(pair);if(!Strategy.acceptableSpread(book[0],book[1],fee))return "";
   BigDecimal amount=perOrder.min(total.subtract(spent)).divide(BigDecimal.valueOf(1+fee),pair.quotePrecision,RoundingMode.DOWN);BigDecimal reserve=amount.multiply(BigDecimal.valueOf(1+fee));
   if(reserve.compareTo(total.subtract(spent))>0)amount=total.subtract(spent).divide(BigDecimal.valueOf(1+fee),pair.quotePrecision,RoundingMode.DOWN);
   reserve=amount.multiply(BigDecimal.valueOf(1+fee));
   if(amount.signum()<=0||amount.compareTo(pair.minNotional().multiply(new BigDecimal("1.10")))<0||Account.free(info,"TRY").compareTo(reserve)<0)return "";
   // Preflight using estimated ask fill and net base after commission; no unsupported OCO pair may open a position.
   try{BigDecimal estQty=amount.divide(BigDecimal.valueOf(book[1]*1.0005),pair.basePrecision,RoundingMode.DOWN).multiply(BigDecimal.valueOf(1-fee));pair.protection(reserve,estQty,fee,q.price);}catch(Exception e){return "";}
   lastBar=q.bar;Fill f=submit(pair,true,amount,permitted);
   if(f.base.signum()>0){qty=f.base.subtract(f.baseFee);cost=f.quote.add(f.quoteFee);if(qty.signum()<=0||cost.signum()<=0){locked=true;save();throw new IOExceptionLike("Alış kaydı hatalı");}symbol=pair.symbol;entered=System.currentTimeMillis();spent=spent.add(cost);high=0;}
   pending="";save();
   if(symbol.isEmpty())return "Alış gerçekleşmedi";
   // After confirmed buy the position is durable before attempting protection.
   // If interrupted before OCO confirmation, never open another position.
   if(!permitted.getAsBoolean())throw new IOExceptionLike("Alış gerçekleşti; OCO kurulmadı! Binance TR pozisyonunu kontrol et");
   try{placeProtection(pair,permitted);}catch(Exception e){locked=true;save();throw new IOExceptionLike("ALIM VAR • OCO belirsiz veya kurulamadı; Binance TR'yi hemen kontrol et");}
   return pair.symbol+" • Alış ve OCO kontrolü tamamlandı";
  }
  return monitor(pair);
 }
 void placeProtection(Market.Pair pair,BooleanSupplier permitted)throws Exception{
  JSONObject info=account.info();fee=Account.fee(info);Market.Quote current=Market.fetch(pair);
  Protection.Plan plan=pair.protection(cost,qty,fee,current.price);
  if(Account.free(info,pair.base).compareTo(plan.qty)<0)throw new IOExceptionLike("Koruma için bakiye yetersiz");
  if(!permitted.getAsBoolean())throw new InterruptedException("Robot durdu");
  String id="BIL"+UUID.randomUUID().toString().replace("-","").substring(0,24);
  listId=id+"L";stopId=id+"S";targetId=id+"T";protectedQty=plan.qty;trigger=plan.trigger;limit=plan.limit;target=plan.target;pending=listId;save();
  if(!permitted.getAsBoolean())throw new InterruptedException("Robot durdu");
  try{account.oco(pair.symbol,plan,listId,stopId,targetId);}catch(Exception ignored){}
  // Never resend an ambiguous OCO. Query both server-side legs.
  JSONObject[] legs=null;for(int n=0;n<5;n++){try{legs=legs(pair);break;}catch(Exception e){if(n==4)throw e;Thread.sleep(1500);}}
  int s=legs[0].getInt("status"),t=legs[1].getInt("status");
  if(!Protection.canContinue(s,t)&&!(Protection.terminal(s)&&Protection.terminal(t)))throw new IOExceptionLike("OCO aktif değil");
  pending="";save();
  if(Protection.terminal(s)&&Protection.terminal(t))settle(pair,legs);
 }
 JSONObject[] legs(Market.Pair pair)throws Exception{
  JSONObject s=account.detail(stopId),t=account.detail(targetId);
  verifyLeg(s,pair,stopId,true);verifyLeg(t,pair,targetId,false);
  String group=s.getString("orderListId");if(group.isEmpty()||group.equals("-1")||!group.equals(t.getString("orderListId")))throw new IOExceptionLike("OCO grup kimliği eşleşmedi");
  return new JSONObject[]{s,t};
 }
 void verifyLeg(JSONObject o,Market.Pair pair,String id,boolean stop)throws Exception{
  int type=o.getInt("type"),state=o.getInt("status");
  if(!id.equals(o.getString("clientId"))||!pair.symbol.equals(o.getString("symbol"))||o.getInt("side")!=1||(stop?type!=4:type!=1&&type!=7)||!Protection.valid(state)||d(o,"origQty").compareTo(protectedQty)!=0||d(o,"price").compareTo(stop?limit:target)!=0)throw new IOExceptionLike("OCO emir bilgisi eşleşmedi");
  if(stop&&o.has("stopPrice")&&d(o,"stopPrice").compareTo(trigger)!=0)throw new IOExceptionLike("Stop tetik fiyatı eşleşmedi");
  BigDecimal executed=d(o,"executedQty");if(executed.signum()<0||executed.compareTo(protectedQty)>0)throw new IOExceptionLike("OCO miktarı hatalı");
 }
 String monitor(Market.Pair pair)throws Exception{
  if(stopId.isEmpty()||targetId.isEmpty())throw new IOExceptionLike("Korumasız pozisyon; Binance TR'yi kontrol et");
  JSONObject[] legs=legs(pair);int s=legs[0].getInt("status"),t=legs[1].getInt("status");
  if(Protection.terminal(s)&&Protection.terminal(t))return settle(pair,legs);
  if(!Protection.canContinue(s,t))throw new IOExceptionLike("Stop emri aktif değil veya durum belirsiz; yeni alış kilitli");
  return "";
 }
 String settle(Market.Pair pair,JSONObject[] legs)throws Exception{
  BigDecimal filled=d(legs[0],"executedQty").add(d(legs[1],"executedQty"));
  if(filled.signum()<=0||filled.compareTo(protectedQty)>0)throw new IOExceptionLike("OCO kapandı; satış miktarı doğrulanamadı");
  Fill stop=confirm(pair,stopId,false),take=confirm(pair,targetId,false);
  BigDecimal sold=stop.base.add(take.base).add(stop.baseFee).add(take.baseFee);
  if(sold.signum()<=0||sold.compareTo(qty)>0)throw new IOExceptionLike("OCO satış miktarı robot kaydını aştı");
  BigDecimal leftover=qty.subtract(sold);
  // Only fully covered positions or exchange dust may close the journal.
  if(leftover.signum()>0&&leftover.compareTo(qty.multiply(new BigDecimal("0.005")))>0)throw new IOExceptionLike("Kısmi OCO satış; kalan pozisyonu kontrol et");
  BigDecimal net=stop.quote.add(take.quote).subtract(stop.quoteFee).subtract(take.quoteFee).subtract(cost);
  realized=realized.add(net); // treat any dust as zero conservatively
  qty=BigDecimal.ZERO;cost=BigDecimal.ZERO;symbol="";stopId="";targetId="";listId="";protectedQty=BigDecimal.ZERO;trigger=BigDecimal.ZERO;limit=BigDecimal.ZERO;target=BigDecimal.ZERO;entered=0;high=0;pending="";save();
  return pair.symbol+" • OCO satış doğrulandı, net "+net.setScale(2,RoundingMode.HALF_UP)+" TL";
 }
}