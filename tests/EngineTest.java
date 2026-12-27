package com.bil.borsa;
import java.util.Arrays;
public class EngineTest {
 static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);}
 public static void main(String[] a){Engine e=new Engine();double[] p=new double[21];Arrays.fill(p,100);p[20]=110;
 check(e.tick(110,p,1).contains("ALIŞ"),"buy");check(e.qty>0&&e.cash==45000,"allocation");check(e.tick(110,p,1).isEmpty(),"duplicate");check(e.tick(115,p,1).contains("SATIŞ"),"profit exit");check(e.realized>0&&e.qty==0,"net profit");check(e.tick(115,p,1).isEmpty(),"no reentry same bar");
 Engine f=new Engine();f.tick(110,p,1);check(f.tick(100,p,2).contains("Zarar kes"),"stop");check(f.realized<0,"loss");
 Engine g=new Engine();g.cash=48000;check(g.tick(110,p,1).contains("kilitlendi")&&g.locked,"lock");check(g.tick(110,p,2).isEmpty(),"locked blocks");check(new Engine().tick(Double.NaN,p,1).isEmpty(),"invalid price");Engine h=new Engine();h.tick(110,p,60000);check(h.tick(112,p,60000).isEmpty(),"peak tracking");check(h.tick(111.1,p,60000).contains("yarısını"),"trailing exit");
 Engine k=new Engine();k.tick(110,p,60000);check(k.tick(110,p,960000).contains("15 dakika"),"timeout");
 System.out.println("Engine checks passed");}
}