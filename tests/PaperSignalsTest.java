package com.bil.borsa;
import java.util.Arrays;
public final class PaperSignalsTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  double[] flat=new double[21];Arrays.fill(flat,100);check(PaperSignals.mask(flat)==0,"flat");
  double[] cross=flat.clone();cross[20]=110;check((PaperSignals.mask(cross)&1)!=0,"cross");
  double[] rising=new double[21];for(int i=0;i<21;i++)rising[i]=100+i*.1;rising[20]=102.3;
  check((PaperSignals.mask(rising)&4)!=0,"breakout");
  double[] pull=rising.clone();pull[19]=101.5;pull[20]=101.95;
  check((PaperSignals.mask(pull)&2)!=0,"pullback");
  double[] bad=flat.clone();bad[0]=Double.NaN;check(PaperSignals.mask(bad)==0,"invalid");
  double[] down=new double[21];for(int i=0;i<21;i++)down[i]=110-i*.2;check(PaperSignals.mask(down)==0,"downtrend");
  check(!Strategy.buy(rising),"baseline unchanged");
  Engine e=new Engine();check(e.tick(102.3,rising,60000,PaperSignals.mask(rising)!=0).contains("SANAL ALIŞ"),"paper alternate buy");
  check(e.trades==1&&e.qty>0,"one entry");
  check(e.tick(90,rising,120000,false).contains("Zarar kes"),"stop retained");
  check(e.trades==2&&e.qty==0,"exit");
  System.out.println("Paper signal checks passed");
 }
}
