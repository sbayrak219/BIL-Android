package com.bil.borsa;
import java.util.*;
/** Paper-only shared cash ledger. No account or order API. */
public final class Portfolio {
 public static final int MAX=10;
 public double cash=Engine.START,realized=0,peak=Engine.START;
 public int buys=0,sells=0; public final Set<String> rising=new HashSet<>();public boolean locked=false;
 public final Map<String,Engine> positions=new LinkedHashMap<>();
 public final Map<String,Long> bars=new HashMap<>();
 public final Map<String,Double> marks=new HashMap<>();
 public double equity(){double v=cash;for(String s:positions.keySet())v+=positions.get(s).qty*marks.get(s)*(1-Engine.SLIP)*(1-Engine.FEE);return v;}
 public void risk(){double v=equity();peak=Math.max(peak,v);if(v<=peak*.97)locked=true;}
 public String tick(String s,double bid,double ask,double[] a,long bar,boolean entry,boolean red,boolean green){
  if(!Double.isFinite(bid)||!Double.isFinite(ask)||bid<=0||ask<bid||bar<=0||a==null||a.length<21)return "";
  for(double x:a)if(!Double.isFinite(x)||x<=0)return "";
  Engine e=positions.get(s);boolean fresh=bar>bars.getOrDefault(s,0L);
  if(e!=null){marks.put(s,bid);risk();double r=e.qty*bid*(1-Engine.SLIP)*(1-Engine.FEE)/e.cost-1;e.peakNetReturn=Math.max(e.peakNetReturn,r);
   String why=locked?"Portföy risk sınırı":r<=-.015?"Zarar kes":e.peakNetReturn>=.004&&r<=e.peakNetReturn*.5?"Kâr koruma":fresh&&red&&rising.contains(s)?"Yükseliş dönüşü":"";
   if(!why.isEmpty()){double net=e.qty*bid*(1-Engine.SLIP)*(1-Engine.FEE);cash+=net;realized+=net-e.cost;sells++;positions.remove(s);marks.remove(s);rising.remove(s);bars.put(s,bar);risk();return "SANAL SATIŞ — "+why;}
   if(fresh&&green){rising.add(s);bars.put(s,bar);if(r>.002){double part=e.cost<=100?1:.25;double net=e.qty*part*bid*(1-Engine.SLIP)*(1-Engine.FEE);cash+=net;realized+=net-e.cost*part;sells++;if(part==1){positions.remove(s);marks.remove(s);rising.remove(s);}else{e.qty*=1-part;e.cost*=1-part;}risk();return "SANAL SATIŞ — Kademeli";}return "";}
  }
  risk();if(!fresh||locked||!entry||!red||(e==null&&positions.size()>=MAX)||!Strategy.acceptableSpread(bid,ask,Engine.FEE))return "";
  bars.put(s,bar);
  double cap=Math.min(Engine.START*.08,equity()*.08);double cost=Math.min(cash,Math.min(200,cap-(e==null?0:e.cost)));if(cost<100)return "";
  if(e==null){e=new Engine();e.entryBar=bar;positions.put(s,e);}e.cost+=cost;e.qty+=cost*(1-Engine.FEE)/(ask*(1+Engine.SLIP));e.peakNetReturn=0;cash-=cost;marks.put(s,bid);buys++;risk();return "SANAL ALIŞ — Kademeli";
 }
}
