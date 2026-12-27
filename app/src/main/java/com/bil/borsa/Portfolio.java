package com.bil.borsa;
import java.util.*;
/** Paper-only shared cash ledger. No account or order API. */
public final class Portfolio {
 public static final int MAX=10;
 public double cash=Engine.START,realized=0,peak=Engine.START;
 public int buys=0,sells=0;public boolean locked=false;
 public final Map<String,Engine> positions=new LinkedHashMap<>();
 public final Map<String,Long> bars=new HashMap<>();
 public final Map<String,Double> marks=new HashMap<>();
 public double equity(){double v=cash;for(String s:positions.keySet())v+=positions.get(s).qty*marks.get(s)*(1-Engine.SLIP)*(1-Engine.FEE);return v;}
 public void risk(){double v=equity();peak=Math.max(peak,v);if(v<=peak*.97)locked=true;}
 public String tick(String s,double bid,double ask,double[] a,long bar,boolean entry){
  if(!Double.isFinite(bid)||!Double.isFinite(ask)||bid<=0||ask<bid||bar<=0||a==null||a.length<21)return "";
  for(double x:a)if(!Double.isFinite(x)||x<=0)return "";
  Engine e=positions.get(s);
  if(e!=null){marks.put(s,bid);risk();double r=e.qty*bid*(1-Engine.SLIP)*(1-Engine.FEE)/e.cost-1;e.peakNetReturn=Math.max(e.peakNetReturn,r);
   String why=locked?"Portföy risk sınırı":Strategy.exit(r,e.peakNetReturn,bar-e.entryBar,Strategy.down(a));
   if(!why.isEmpty()){double net=e.qty*bid*(1-Engine.SLIP)*(1-Engine.FEE);cash+=net;realized+=net-e.cost;sells++;positions.remove(s);marks.remove(s);bars.put(s,bar);risk();return "SANAL SATIŞ — "+why;}return "";
  }
  risk();if(locked||!entry||positions.size()>=MAX||bar<=bars.getOrDefault(s,0L)||!Strategy.acceptableSpread(bid,ask,Engine.FEE))return "";
  double cost=Math.min(cash,Math.min(Engine.START*.08,equity()*.08));if(cost<100)return "";
  e=new Engine();e.cost=cost;e.qty=cost*(1-Engine.FEE)/(ask*(1+Engine.SLIP));e.entryBar=bar;cash-=cost;positions.put(s,e);marks.put(s,bid);bars.put(s,bar);buys++;risk();return "SANAL ALIŞ";
 }
}