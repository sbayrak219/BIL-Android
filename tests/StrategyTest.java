package com.bil.borsa;
import java.util.Arrays;
public class StrategyTest{
 static void check(boolean v){if(!v)throw new AssertionError("Strategy test");}
 public static void main(String[] args){double[] a=new double[21];Arrays.fill(a,100);a[20]=110;check(Strategy.buy(a));a[20]=100;check(!Strategy.buy(a));a[20]=Double.NaN;check(!Strategy.buy(a));check(Strategy.exit(.004,.01,10,false).equals("Kâr koruma"));check(Strategy.exit(-.001,.01,10,false).equals("Kâr koruma"));check(Strategy.exit(-.02,.01,10,false).equals("Zarar sınırı"));check(Strategy.exit(0,0,900000,false).equals("15 dakika sınırı"));check(Strategy.exit(.026,.026,10,false).equals("Net kâr hedefi"));check(Strategy.acceptableSpread(100,100.1,.0015));check(!Strategy.acceptableSpread(100,101,.0015));check(!Strategy.acceptableSpread(100,100.1,.02));System.out.println("Strategy checks passed");}
}