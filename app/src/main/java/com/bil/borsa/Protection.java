package com.bil.borsa;
import java.math.*;
public final class Protection {
 public static final BigDecimal LOSS=new BigDecimal("0.015"),GAIN=new BigDecimal("0.025"),LIMIT_GAP=new BigDecimal("0.003");
 public static final class Plan {public final BigDecimal qty,trigger,limit,target;Plan(BigDecimal q,BigDecimal t,BigDecimal l,BigDecimal p){qty=q;trigger=t;limit=l;target=p;}}
 static BigDecimal round(BigDecimal x,BigDecimal min,BigDecimal tick,RoundingMode mode){return x.subtract(min).divide(tick,0,mode).multiply(tick).add(min).stripTrailingZeros();}
 static boolean priceOK(BigDecimal x,BigDecimal min,BigDecimal max){return x.signum()>0&&x.compareTo(min)>=0&&(max.signum()==0||x.compareTo(max)<=0);}
 public static Plan plan(BigDecimal cost,BigDecimal qty,double fee,BigDecimal last,BigDecimal min,BigDecimal max,BigDecimal tick,BigDecimal notional){
  if(cost.signum()<=0||qty.signum()<=0||last.signum()<=0||tick.signum()<=0||min.signum()<0||max.signum()<0||notional.signum()<0||!Double.isFinite(fee)||fee<0||fee>.01)throw new IllegalArgumentException("Koruma parametreleri geçersiz");
  BigDecimal denom=qty.multiply(BigDecimal.ONE.subtract(BigDecimal.valueOf(fee)));
  BigDecimal trigger=round(cost.multiply(BigDecimal.ONE.subtract(LOSS)).divide(denom,24,RoundingMode.CEILING),min,tick,RoundingMode.CEILING);
  BigDecimal limit=round(trigger.multiply(BigDecimal.ONE.subtract(LIMIT_GAP)),min,tick,RoundingMode.FLOOR);
  BigDecimal target=round(cost.multiply(BigDecimal.ONE.add(GAIN)).divide(denom,24,RoundingMode.CEILING),min,tick,RoundingMode.CEILING);
  if(!priceOK(trigger,min,max)||!priceOK(limit,min,max)||!priceOK(target,min,max)||limit.compareTo(trigger)>=0||trigger.compareTo(last)>=0||target.compareTo(last)<=0||qty.multiply(limit).compareTo(notional)<0)throw new IllegalArgumentException("Borsa koruma fiyatları uygun değil");
  return new Plan(qty,trigger,limit,target);
 }
 public static boolean active(int s){return s==0||s==1||s==-2||s==4;}
 public static boolean terminal(int s){return s==2||s==3||s==5||s==6;}
 public static boolean valid(int s){return active(s)||terminal(s);}
 public static boolean canContinue(int stop,int target){return (stop==0||stop==1)&&(target==0||target==1||target==3||target==5||target==6);}
}