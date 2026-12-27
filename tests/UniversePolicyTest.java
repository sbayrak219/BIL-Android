package com.bil.borsa;
import java.util.*;
public final class UniversePolicyTest{
 static void check(boolean ok){if(!ok)throw new AssertionError("Universe policy");}
 public static void main(String[] args){
  check(UniversePolicy.eligible("BTC_TRY","BTC","TRY",1,1));
  check(UniversePolicy.eligible("1000ABC_TRY","1000ABC","TRY",3,1));
  check(!UniversePolicy.eligible("BTC_USDT","BTC","USDT",1,1));
  check(!UniversePolicy.eligible("BTC_TRY","BTC","TRY",1,0));
  check(!UniversePolicy.eligible("BTC_TRY","BTC","TRY",2,1));
  check(!UniversePolicy.eligible("bad/?_TRY","bad/?","TRY",1,1));
  check(UniversePolicy.batchSize(0,true)==0);
  check(UniversePolicy.batchSize(303,false)==15);
  check(UniversePolicy.batchSize(302,true)==14);
  check(UniversePolicy.batchSize(3,false)==3);
  check(UniversePolicy.next(10,0,0)==0);
  for(boolean held:new boolean[]{false,true}){int size=303,cursor=0;Set<Integer> seen=new HashSet<>();int n=UniversePolicy.batchSize(size,held);for(int i=0;i<(size+n-1)/n;i++){for(int j=0;j<n;j++)seen.add((cursor+j)%size);cursor=UniversePolicy.next(cursor,n,size);}check(seen.size()==size);}
  System.out.println("Universe policy checks passed");
 }
}