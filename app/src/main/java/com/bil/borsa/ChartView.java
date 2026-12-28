package com.bil.borsa;
import android.content.Context;import android.graphics.*;import android.view.View;
public final class ChartView extends View {
 static final class Snapshot {final String symbol;final double[][] a;final CandleAnalysis.Result r;Snapshot(String s,double[][] x,CandleAnalysis.Result y){symbol=s;a=x;r=y;}}
 static volatile Snapshot latest;
 static void publish(String s,double[][] a,CandleAnalysis.Result r){latest=new Snapshot(s,a,r);}
 final Paint p=new Paint(3);
 public ChartView(Context c){super(c);}
 protected void onDraw(Canvas c){super.onDraw(c);c.drawColor(0xff14243a);float w=getWidth(),h=getHeight();Snapshot s=latest;p.setColor(-1);p.setTextSize(14*getResources().getDisplayMetrics().scaledDensity);if(s==null){c.drawText("Canlı mum verisi bekleniyor",10,30,p);return;}
 c.drawText(s.symbol+" | "+(s.r.trend==1?"Yükselen":s.r.trend==-1?"Düşen":"Belirsiz"),10,25,p);
 int n=s.a.length;double min=Double.MAX_VALUE,max=0,vmax=0;for(double[] a:s.a){min=Math.min(min,a[2]);max=Math.max(max,a[1]);vmax=Math.max(vmax,a[4]);}double span=Math.max(max-min,Math.max(max*1e-9,1e-12));float step=(w-20)/n;
 for(int i=0;i<n;i++){double[] a=s.a[i];float x=10+(i+.5f)*step;float top=40+(float)((max-a[1])/span*h*.52),bottom=40+(float)((max-a[2])/span*h*.52),o=40+(float)((max-a[0])/span*h*.52),cl=40+(float)((max-a[3])/span*h*.52);p.setColor(a[3]>=a[0]?0xff22c55e:0xffef4444);c.drawLine(x,top,x,bottom,p);c.drawRect(x-step*.32f,Math.min(o,cl),x+step*.32f,Math.max(Math.min(o,cl)+1,Math.max(o,cl)),p);c.drawRect(x-step*.32f,h-8-(float)(a[4]/Math.max(vmax,1e-12)*h*.18),x+step*.32f,h-8,p);if(s.r.labels[i]!=null){p.setColor(0xffffd54f);p.setTextSize(10*getResources().getDisplayMetrics().scaledDensity);c.drawText(s.r.labels[i],x,Math.max(39,top-3),p);}}
 p.setColor(-1);p.setTextSize(12*getResources().getDisplayMetrics().scaledDensity);c.drawText("Hacim | "+(s.r.volumeUp?"Güçlü":"Normal / zayıf"),10,h*.78f,p);
 }
}
