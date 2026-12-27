package com.bil.borsa;
public final class Strategy {
 public static double mean(double[] a,int n,int offset){if(a==null||a.length<n+offset)return Double.NaN;double s=0;for(int i=a.length-n-offset;i<a.length-offset;i++){if(!Double.isFinite(a[i])||a[i]<=0)return Double.NaN;s+=a[i];}return s/n;}
 public static boolean buy(double[] a){return mean(a,5,0)>mean(a,20,0)&&mean(a,5,1)<=mean(a,20,1);}
 public static boolean down(double[] a){return mean(a,5,0)<mean(a,20,0);}
 public static String exit(double net,double high,long age,boolean down){if(!Double.isFinite(net)||!Double.isFinite(high))return "";if(net<=-.015)return "Zarar sınırı";if(net>=.025)return "Net kâr hedefi";if(high>=.004&&net<=high*.5)return "Kâr koruma";if(age>=900000)return "15 dakika sınırı";if(down)return "Trend dönüşü";return "";}
 public static boolean acceptableSpread(double bid,double ask,double fee){return Double.isFinite(bid)&&Double.isFinite(ask)&&Double.isFinite(fee)&&bid>0&&ask>=bid&&fee>=0&&fee<=.01&&(ask-bid)/bid<=.002&&2*fee+(ask-bid)/bid<.015;}
}