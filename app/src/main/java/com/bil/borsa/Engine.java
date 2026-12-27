package com.bil.borsa;
public final class Engine {
 public static final double START=50000,FEE=.002,SLIP=.0005;
 public double cash=START,qty=0,cost=0,realized=0,peak=START;
 public long lastBar=0, entryBar=0;
 public double peakNetReturn=0;
 public int trades=0;
 public boolean locked=false;
 public double value(double p){return cash+qty*p*(1-SLIP)*(1-FEE);}
 public String tick(double price,double[] closed,long bar){return tick(price,closed,bar,Strategy.buy(closed));}
 public String tick(double price,double[] closed,long bar,boolean entrySignal){
  if(locked||!Double.isFinite(price)||price<=0||closed.length<21||bar<=0)return "";
  for(double d:closed)if(!Double.isFinite(d)||d<=0)return "";
  double equity=value(price);peak=Math.max(peak,equity);
  if(equity<=peak*.97){String s=qty>0?sell(price,"Risk sınırı"):"";locked=true;return s+" | Robot kilitlendi";}
  if(qty>0){
   double r=(value(price)-cash)/cost-1;peakNetReturn=Math.max(peakNetReturn,r);
   if(r<=-.015)return sell(price,"Zarar kes");
   if(r>=.025)return sell(price,"Net kâr hedefi");
   if(peakNetReturn>=.004&&r<=peakNetReturn*.5)return sell(price,"Kârın yarısını koru");
   if(entryBar>0&&bar-entryBar>=15*60*1000L)return sell(price,"15 dakika süre sınırı");
  }
  if(bar<=lastBar)return "";
  lastBar=bar;
  double fast=mean(closed,5,0),slow=mean(closed,20,0),prevFast=mean(closed,5,1),prevSlow=mean(closed,20,1);
  if(qty==0&&entrySignal&&cash>=100){cost=Math.min(cash*.10,START*.10);qty=cost*(1-FEE)/(price*(1+SLIP));cash-=cost;entryBar=bar;peakNetReturn=0;trades++;return "SANAL ALIŞ";}
  if(qty>0&&fast<slow)return sell(price,"Trend dönüşü");return "";
 }
 private double mean(double[] a,int n,int offset){double sum=0;for(int i=a.length-n-offset;i<a.length-offset;i++)sum+=a[i];return sum/n;}
 private String sell(double p,String reason){double net=qty*p*(1-SLIP)*(1-FEE);realized+=net-cost;cash+=net;qty=0;cost=0;entryBar=0;peakNetReturn=0;trades++;return "SANAL SATIŞ — "+reason;}
}