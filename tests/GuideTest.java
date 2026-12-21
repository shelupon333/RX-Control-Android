package garage.lexcontrol.reader;

import java.nio.file.*;

public class GuideTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  check(Guide.normalize(" p0171 ").equals("P0171"));
  check(Guide.normalize("0306").equals("P0306"));
  check(Guide.explain("P0306").contains("цилиндр 6"));
  check(Guide.explain("P0174").contains("ряд 2"));
  check(Guide.explain("P0307").contains("отсутствует"));
  for(String raw:new String[]{"", "123", "P0171 P0172", "P0171\n04", "SECRET", "P9999"})
   check(Guide.normalize(raw).isEmpty());
  for(String code:Guide.codes.keySet())check(Guide.explain(Guide.normalize(code)).contains("Что проверить"));
  check(Guide.frame("41 0C 0B 98").endsWith("742 об/мин"));
  check(Guide.frame("41 10 01 54").endsWith("3,40 г/с"));
  check(Guide.frame("410580").endsWith("88 °C"));
  for(Demo.Gauge g:Demo.Gauge.values())for(Demo.Scene scene:new Demo.Scene[]{Demo.Scene.IDLE,Demo.Scene.LOAD})
   check(Guide.frame(String.format("41 %02X %s",g.pid,scene==Demo.Scene.IDLE?g.idle:g.load)).endsWith(g.reading(scene)));
  for(String raw:new String[]{"41 0C 00","41 05 80\n41 05 80","4100AB","NO DATA","41 05 80 >","41058 0"}){
   try{Guide.frame(raw);throw new AssertionError();}catch(IllegalArgumentException expected){}
  }
  Path dir=Files.createTempDirectory("rx");
  Journal j=new Journal(dir.toFile());
  for(int i=0;i<101;i++)j.record("событие-"+i+"!");
  j.crash(new RuntimeException("SECRET"));
  j=new Journal(dir.toFile());
  String report=j.report();
  check(!report.contains("SECRET")&&report.contains("RuntimeException")&&report.contains("событие-100!")&&!report.contains("событие-1!")&&report.contains("событие-2!"));
  check(j.clear()&&!new Journal(dir.toFile()).report().contains("событие"));
  Files.delete(dir.resolve("events.txt"));Files.delete(dir);
  System.out.println(Guide.codes.size()+" DTCs, "+Demo.Gauge.values().length+" PIDs, validation and journal checks passed");
 }
}
