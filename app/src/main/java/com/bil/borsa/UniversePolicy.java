package com.bil.borsa;
public final class UniversePolicy {
 public static boolean eligible(String symbol,String base,String quote,int type,int enabled){
  return base!=null&&!base.isEmpty()&&base.matches("[A-Z0-9]{1,32}")&&!"TRY".equals(base)&&"TRY".equals(quote)&&(type==1||type==3)&&enabled==1&&(base+"_TRY").equals(symbol);
 }
 public static int batchSize(int available,boolean held){return Math.min(Math.max(0,available),held?14:15);}
 public static int next(int cursor,int count,int size){return size<=0?0:Math.floorMod(cursor+count,size);}
}