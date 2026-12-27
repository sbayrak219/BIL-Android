package com.bil.borsa;
import java.math.*;
public class ProtectionTest{
 static BigDecimal d(String x){return new BigDecimal(x);}
 static void check(boolean b){if(!b)throw new AssertionError("Protection test");}
 static void reject(Runnable r){boolean bad=false;try{r.run();}catch(IllegalArgumentException ex){bad=true;}check(bad);}
 public static void main(String[] args){
  Protection.Plan p=Protection.plan(d("100"),d("1"),.002,d("100"),d("0.01"),d("100000"),d("0.01"),d("10"));
  check(p.trigger.compareTo(d("98.70"))==0);check(p.limit.compareTo(d("98.40"))==0);check(p.target.compareTo(d("102.71"))==0);
  check(p.trigger.multiply(d("0.998")).compareTo(d("98.5"))>=0);
  reject(()->Protection.plan(d("100"),d("1"),.002,d("98"),d("0.01"),d("100000"),d("0.01"),d("10")));
  reject(()->Protection.plan(d("100"),d("1"),.002,d("100"),d("0.01"),d("100000"),d("0.01"),d("100")));
  reject(()->Protection.plan(d("100"),d("1"),Double.NaN,d("100"),d("0.01"),d("100000"),d("0.01"),d("10")));
  check(Protection.canContinue(0,0));check(Protection.canContinue(1,3));check(!Protection.canContinue(3,0));check(!Protection.canContinue(5,0));check(!Protection.canContinue(-2,0));check(!Protection.canContinue(2,0));check(Protection.terminal(2)&&Protection.terminal(3));check(!Protection.valid(99));
  System.out.println("Protection checks passed");
 }
}