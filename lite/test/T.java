package com.naveen.thirdeye.lite;
public class T { public static void main(String[] a) throws Exception {
 org.json.JSONObject o = Gemini.parseReply("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"action\\\":\\\"alarm\\\",\\\"hour\\\":6}\"}]}}]}");
 System.out.println(o.getInt("hour")==6 && Gemini.requestBody("x").contains("torch") ? "ALL OK" : "FAIL"); } }
