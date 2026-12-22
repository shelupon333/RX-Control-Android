package garage.lexcontrol.probe;
import java.util.*;

enum Live {
 LOAD("Нагрузка",4,16,17),
 MIX("Смесь",6,7,8,9),
 WARM("Прогрев",5,15,11);
 private final String title;
 private final int[] extra;
 Live(String title,int... extra){this.title=title;this.extra=extra;}
 public String toString(){return title;}
 List<Integer> schedule(long mask)throws Probe.Stop{
  List<Integer> ids=new ArrayList<>();
  for(int id:new int[]{13,12}){
   if((mask&(1L<<(32-id)))==0)throw new Probe.Stop("Нет обязательного PID скорости или оборотов");
   ids.add(id);
  }
  for(int id:extra)if((mask&(1L<<(32-id)))!=0)ids.add(id);
  if(ids.size()<3)throw new Probe.Stop("Нет доступных показаний этой группы");
  return ids;
 }
 static final class Last {
  final long ms;
  final String value;
  Last(long ms,String v){this.ms=ms;value=v;}
 }
 final static class Panel {
  final Map<String,Last> rows=new LinkedHashMap<>();
  void accept(String line){
   String[] col=line.split(" • ",3);
   if(col.length!=3||!col[1].startsWith("PID ")||!col[0].matches("\\+[0-9]+ мс"))return;
   long ms=Long.parseLong(col[0].substring(1,col[0].indexOf(' ')));
   rows.put(col[1],new Last(ms,col[2]));
  }
  String show(long elapsed){
   StringBuilder b=new StringBuilder("Показания  /  "+elapsed/1000+" с");
   if(rows.isEmpty())return b.append("\nОжидание ответа ЭБУ…").toString();
   for(Map.Entry<String,Last> e:rows.entrySet()){
    Last last=e.getValue();long age=Math.max(0,elapsed-last.ms);
    b.append("\n\n").append(e.getKey()).append("   ·   ");
    if(age>=10000)b.append("нет свежих данных");
    else b.append(age/1000).append(" с назад\n").append(last.value);
   }
   return b.toString();
  }
 }
}
