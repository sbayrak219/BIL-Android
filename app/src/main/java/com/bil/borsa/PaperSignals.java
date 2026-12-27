package com.bil.borsa;
/** Experimental paper-only signals. No real-order route uses this class. */
public final class PaperSignals {
 public static int mask(double[] a){
  if(a==null||a.length<21)return 0;
  for(double x:a)if(!Double.isFinite(x)||x<=0)return 0;
  int n=a.length;double last=a[n-1],prev=a[n-2],fast=Strategy.mean(a,5,0),slow=Strategy.mean(a,20,0),prevFast=Strategy.mean(a,5,1);
  int m=Strategy.buy(a)?1:0;
  // Pullback recovery within an existing uptrend, not averaging down.
  if(fast>slow&&prev<=prevFast&&last>fast&&last>prev&&last/prev<=1.015&&last/slow<=1.025)m|=2;
  // New closing-price high over previous 10 bars, with trend and jump filters.
  double high=0;for(int i=n-11;i<n-1;i++)high=Math.max(high,a[i]);
  if(fast>slow&&last/high>=1.002&&last/prev<=1.015&&last/slow<=1.025)m|=4;
  return m;
 }
 public static String name(int m){String s="";if((m&1)!=0)s="Kesişim";if((m&2)!=0)s+=(s.isEmpty()?"":" + ")+"Geri çekilme";if((m&4)!=0)s+=(s.isEmpty()?"":" + ")+"Kırılım";return s;}
}
