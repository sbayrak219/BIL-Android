package com.bil.borsa;
/** Experimental quality filter, paper only. Thresholds are hypotheses, not validated returns. */
public final class Quality {
 public static int score(double[] a){
  if(a==null||a.length<21)return 0;
  for(double x:a)if(!Double.isFinite(x)||x<=0)return 0;
  int n=a.length;double e5=a[0],e20=a[0],up=0,down=0,vol=0;
  for(int i=1;i<n;i++){e5+=(a[i]-e5)/3;e20+=(a[i]-e20)*2/21;if(i>=n-14){double r=a[i]/a[i-1]-1;up+=Math.max(0,r);down+=Math.max(0,-r);vol+=Math.abs(r);}}
  double rsi=up+down==0?50:100*up/(up+down);
  if(a[n-1]/a[n-2]<.99||vol/14>.012||rsi>80||rsi<40||e5<=e20)return 0;
  int s=40;if(rsi>=50&&rsi<=70)s+=20;if(a[n-1]>e5)s+=20;if(vol/14<=.004)s+=20;return s;
 }
 public static boolean pass(double[] a){return score(a)>=60;}
}