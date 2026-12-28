package com.bil.borsa;
public final class CandleAnalysis {
 public static final class Result {
 public final int trend; public final boolean strong,upperWick,lowerWick,volumeUp,buy,sell;
 public final String[] labels;
 Result(int t,boolean s,boolean u,boolean l,boolean v,boolean b,boolean e,String[] x){trend=t;strong=s;upperWick=u;lowerWick=l;volumeUp=v;buy=b;sell=e;labels=x;}
 }
 public static Result analyze(double[][] a){
 int n=a.length;String[] labels=new String[n];double ph=Double.NaN,lh=Double.NaN,pl=Double.NaN,ll=Double.NaN;
 for(int i=2;i<n-2;i++){
 boolean hi=true,lo=true;for(int j=i-2;j<=i+2;j++)if(j!=i){hi &= a[i][1]>a[j][1];lo &= a[i][2]<a[j][2];}
 if(hi){labels[i]=Double.isNaN(lh)?"H":a[i][1]>lh?"HH":"LH";ph=lh;lh=a[i][1];}
 if(lo){String x=Double.isNaN(ll)?"L":a[i][2]>ll?"HL":"LL";labels[i]=labels[i]==null?x:labels[i]+"/"+x;pl=ll;ll=a[i][2];}
 }
 int trend=lh>ph&&ll>pl?1:lh<ph&&ll<pl?-1:0;
 if(n<21)return new Result(0,false,false,false,false,false,false,labels);
 double[] c=a[n-1];double range=c[1]-c[2],body=Math.abs(c[3]-c[0]),avg=0,vol=0;
 for(int i=n-21;i<n-1;i++){avg+=Math.abs(a[i][3]-a[i][0])/20;vol+=a[i][4]/20;}
 boolean strong=range>0&&body/range>=.6&&body>=avg,upper=range>0&&c[1]-Math.max(c[0],c[3])>=range*.4,lower=range>0&&Math.min(c[0],c[3])-c[2]>=range*.4,v=vol>0&&c[4]>=vol*1.2;
 return new Result(trend,strong,upper,lower,v,trend==1&&strong&&v&&c[3]>c[0]&&!upper,trend==-1||(strong&&v&&c[3]<c[0]&&c[3]<ll),labels);
 }
}
