package garage.lexcontrol.probe;
import java.util.*;

enum Live {
 AIR("Смесь и воздух",6,8,7,9,16,4,3,10,11),
 LOAD("Нагрузка",4,16,17),
 MIX("Смесь",6,7,8,9),
 WARM("Прогрев",5,15,11),
 FIRST("Быстро • ряд 1",6,7),
 SECOND("Быстро • ряд 2",8,9),
 ALL("Все доступные PID 01–1F",6,8,7,9,16,3,4,5,10,11,14,15,17,19,20,21,24);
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
  if(this==ALL)for(int id=2;id<32;id++)
   if(!ids.contains(id)&&(mask&(1L<<(32-id)))!=0)ids.add(id);
  if(ids.size()<3)throw new Probe.Stop("Нет доступных показаний этой группы");
  if((mask&0x80000000L)!=0)ids.add(2,1);
  return ids;
 }
 static final class Last {
  final long ms;
  final String value;
  Last(long ms,String v){this.ms=ms;value=v;}
 }
 final static class Panel {
  final Map<String,Last> rows=new LinkedHashMap<>();
  String notice="";
  long cycle;
  void accept(String line){
   String[] col=line.split(" • ",3);
   if(col.length==3&&col[1].equals("Событие"))notice=col[0]+" • "+col[2];
   if(col.length!=3||!col[1].startsWith("PID ")||!col[0].matches("\\+[0-9]+ мс"))return;
   long ms=Long.parseLong(col[0].substring(1,col[0].indexOf(' ')));
   if(col[1].equals("PID 0D")&&rows.containsKey(col[1]))cycle=ms-rows.get(col[1]).ms;
   rows.put(col[1],new Last(ms,col[2]));
  }
  String show(long elapsed){
   StringBuilder b=new StringBuilder("Показания  /  "+elapsed/1000+" с");
   if(cycle>0)b.append(Values.fmt("  •  цикл %.2f с",cycle/1000.0));
   if(!notice.isEmpty())b.append("\n").append(notice);
   if(rows.isEmpty())return b.append("\nОжидание ответа ЭБУ…").toString();
   for(Map.Entry<String,Last> e:rows.entrySet()){
    Last last=e.getValue();long age=Math.max(0,elapsed-last.ms);
    b.append("\n");
    if(age>=10000)b.append(e.getKey()).append(" • нет свежих данных");
    else b.append(last.value).append("  ·  ").append(age/1000).append(" с");
   }
   return b.toString();
  }
 }
}
