package com.bil.borsa;
import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;import javax.crypto.Mac;import javax.crypto.spec.SecretKeySpec;import org.json.*;
final class Account {
 static String sign(String secret,String query)throws Exception{
  Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
  StringBuilder hex=new StringBuilder();for(byte b:mac.doFinal(query.getBytes(StandardCharsets.UTF_8)))hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return hex.toString();
 }
 static String check(String key,String secret)throws Exception{
  String query="asset=TRY&recvWindow=5000&timestamp="+System.currentTimeMillis();
  URL u=new URL("https://www.binance.tr/open/v1/account/spot/asset?"+query+"&signature="+sign(secret,query));
  HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);c.setRequestProperty("X-MBX-APIKEY",key);c.setRequestProperty("Accept","application/json");
  try{int status=c.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>200000)throw new IOException("Yanıt çok büyük");}JSONObject o=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));if(o.getInt("code")!=0)throw new IOException("API hatası");return o.getJSONObject("data").getString("free");}}
  finally{c.disconnect();}
 }
}