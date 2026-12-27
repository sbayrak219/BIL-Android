package com.bil.borsa;
public class QualityTest {
 public static void main(String[] args){double[] a=new double[30];for(int i=0;i<a.length;i++)a[i]=100+i*.15+(i%2==0?.25:-.25);if(!Quality.pass(a))throw new AssertionError("trend");a[29]=90;if(Quality.pass(a))throw new AssertionError("drop");a[0]=Double.NaN;if(Quality.pass(a))throw new AssertionError("invalid");System.out.println("Quality checks passed");}
}