package garage.lexcontrol.probe;
import java.nio.file.*;
import java.util.*;
import static garage.lexcontrol.probe.StationaryTest.*;
public class LiveTest {
 static Wire rig(Live l,int... ids){
  Wire w=new Wire(ids);w.live=l;
  w.inject.put("010C",Wire.frame(12,16,3000)+">");
  w.inject.put("ATRV","14.1V>");
  return w;
 }
 public static void main(String[] args)throws Exception{
  for(Live group:Live.values()){
   Wire w=rig(group,12,13,4,16,17,5,11,15,6,7,8,9);
   w.run("ATPC",true);
   check(w.events.stream().filter(x->x.startsWith("PID ")).count()==360);
   check(!w.sent.contains("03")&&!w.sent.contains("04"));
   check(w.sent.contains("0104")==(group==Live.LOAD||group==Live.AIR||group==Live.ALL));
   check(w.sent.contains("0106")==(group==Live.MIX||group==Live.AIR||group==Live.FIRST||group==Live.ALL));
   check(w.sent.contains("0105")==(group==Live.WARM||group==Live.ALL));
   check(Collections.frequency(w.sent,"0100")==1);
  }
  Wire event=new Wire(1,3,4,5,6,7,8,9,12,13,14,15,16,17,19,20,21,24,28){
   int i;
   String answer(String q){return q.equals("0101")?Wire.frame(1,16,i++==0?0:0x81000000L)+">":super.answer(q);}
  };
  event.live=Live.ALL;event.inject.put("010C",Wire.frame(12,16,2600)+">");event.inject.put("ATRV","14.2V>");
  event.run("ATPC",true);
  check(event.events.stream().filter(x->x.startsWith("Событие")).count()==1);
  check(!event.sent.contains("04")&&!event.sent.contains("03"));
  check(!event.sent.contains("010A")&&!event.sent.contains("010B"));
  for(int id:event.advertised)check(event.sent.contains(Values.fmt("01%02X",id)));
  Wire few=rig(Live.LOAD,12,13,16);
  few.run("ATPC",true);
  check(Collections.frequency(few.sent,"0110")==120);
  rig(Live.LOAD,12,4).run("ATDPN",false);
  rig(Live.LOAD,12,13).run("ATDPN",false);
  Wire moving=rig(Live.LOAD,12,13,4);moving.inject.put("010D",Wire.frame(13,16,1)+">");moving.run("010D",false);
  Wire dead=rig(Live.MIX,12,13,6);dead.inject.put("010C",Wire.frame(12,16,0)+">");dead.run("010C",false);
  Wire low=rig(Live.WARM,13,12,5);low.inject.put("ATRV","12.0V>");low.run("ATRV",false);
  Wire high=rig(Live.WARM,13,12,5);high.inject.put("ATRV","15.1V>");high.run("ATRV",false);
  Wire swings=new Wire(12,13,4){
   int sample;
   String answer(String q){return q.equals("ATRV")?(sample++%2==0?"13.20V>":"15.00V>"):super.answer(q);}
  };
  swings.live=Live.LOAD;swings.inject.put("010C",Wire.frame(12,16,3000)+">");
  swings.run("ATPC",true);
  for(String v:new String[]{"13.19V>","15.01V>"}){
   Wire limit=rig(Live.LOAD,12,13,4);limit.inject.put("ATRV",v);limit.run("ATRV",false);
  }
  Wire bad=rig(Live.MIX,12,13,6);bad.inject.put("0106","NO DATA>");bad.run("0106",false);
  Live.Panel panel=new Live.Panel();
  panel.accept("+2100 мс • PID 0C • Обороты • 742.00 об/мин");
  check(panel.show(11000).contains("742.00"));
  check(!panel.show(12100).contains("742.00"));
  panel.accept("+2100 мс • PID 0D • Скорость • 0 км/ч");
  panel.accept("+3780 мс • PID 0D • Скорость • 0 км/ч");
  check(panel.show(3800).contains("цикл 1.68 с"));
  String report="ДЕМО • Нагрузка • учебный пример\nRX Control 0.9.0\nRX 300 / 1999 / Канада\nДанные вымышлены\n+105 мс • Версия со слов адаптера • ELM327 v1.5\n";
  for(int i=0;i<4;i++){
   int[] values={0,2968+40*i,43+6*i,322+12*i,26+i};
   int j=0;
   for(int id:new int[]{13,12,4,16,17}){
    int ms=4000+1200*(5*i+j);
    report+="+"+(ms-50)+" мс • Питание по ELM • 14.1V\n";
    report+="+"+ms+" мс • PID "+Values.fmt("%02X",id)+" • "+Values.describe(id,values[j++])+"\n";
   }
  }
  Results r=new Results(report+"ДЕМО • 20 замеров, данные вымышлены",false);
  check(r.rows.size()==41&&r.groups.size()==7);
  check(r.html().contains("<svg")&&r.csv().contains("14,1;")&&r.html().contains("742.00")&&r.html().contains("772.00")&&r.csv().contains("PID 04"));
  check(new Results(report,true).html().contains("Промежуточный"));
  check(new Results("<script>\n+1 мс • Сводка • P0750\n+2 мс • Сводка • P0755\nСТОП",false).html().contains("P0750"));
  check(!new Results("<script>",false).html().contains("<script>"));
  Results marked=new Results(report+"+18000 мс • Событие • Метка пользователя\n+19000 мс • PID 06 • STFT • ряд 1 • +2.3 %\nСТОП",false);
  check(marked.csv().contains("Метка пользователя")&&marked.html().contains("Показания рядом")&&marked.html().contains("+1000</td>"));
  Files.write(Paths.get("build/demo.html"),r.html().getBytes("UTF-8"));
  Files.write(Paths.get("build/demo.csv"),r.csv().getBytes("UTF-8"));
  System.out.println("Live profiles, automatic stops, sample age and report tests passed");
 }
}
