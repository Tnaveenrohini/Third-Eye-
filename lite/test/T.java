package com.naveen.thirdeye.lite;
public class T { public static void main(String[] a) throws Exception {
 org.json.JSONObject o = Ai.parseGemini("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"action\\\":\\\"alarm\\\",\\\"hour\\\":6}\"}]}}]}");
 System.out.println(o.getInt("hour")==6 && Ai.geminiBody("x").contains("torch") ? "ALL OK" : "FAIL"); } }
