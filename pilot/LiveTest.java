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
   check(w.events.stream().filter(x->x.startsWith("PID ")).count()==72);
   check(!w.sent.contains("03")&&!w.sent.contains("04"));
   check(w.sent.contains("0104")==(group==Live.LOAD));
   check(w.sent.contains("0106")==(group==Live.MIX));
   check(w.sent.contains("0105")==(group==Live.WARM));
   check(Collections.frequency(w.sent,"0100")==1);
  }
  Wire few=rig(Live.LOAD,12,13,16);
  few.run("ATPC",true);
  check(Collections.frequency(few.sent,"0110")==24);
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
  Files.write(Paths.get("build/demo.html"),r.html().getBytes("UTF-8"));
  Files.write(Paths.get("build/demo.csv"),r.csv().getBytes("UTF-8"));
  System.out.println("Live profiles, automatic stops, sample age and report tests passed");
 }
}
