package garage.lexcontrol.probe;

import java.util.*;

final class History {
 static final String VERSION="0.7.2";
 private final List<String> entries=new ArrayList<>();
 private String live="";
 private static final String SEP="\u001e";
 History(String saved){
  String[] rows=saved.split(SEP,-1);
  for(int i=1;i<rows.length&&entries.size()<10;i++)if(!rows[i].isEmpty())entries.add(rows[i]);
  if(!rows[0].isEmpty()){
   live=rows[0];
   finish("ПРЕРВАНО • завершение теста не зафиксировано");
  }
 }
 String encode(){return live+SEP+String.join(SEP,entries);}
 void begin(String mode,int api){
  beginReport(mode,api,"RX Adapter Test "+VERSION,"ЭБУ не опрашивался.");
 }
 void beginReport(String mode,int api,String name,String detail){
  if(!live.isEmpty())throw new IllegalStateException();
  live=mode+" • "+java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)
    +"\n"+name+" • Android API "+api
    +"\nRX 300 / 1999 / Канада (со слов владельца)\n"+detail;
 }
 void add(String line){
  if(live.isEmpty()||line.contains(SEP))throw new IllegalStateException();
  live+="\n"+line;
 }
 void finish(String reason){
  add(reason);
  entries.add(0,live);
  live="";
  if(entries.size()>10)entries.remove(10);
 }
 String current(){return live;}
 int count(){return entries.size();}
 String get(int i){return entries.get(i);}
 String[] titles(){
  String[] result=new String[count()];
  for(int i=0;i<count();i++){
   String t=get(i);
   result[i]=t.substring(0,t.indexOf('\n'))+"\n"+t.substring(t.lastIndexOf('\n')+1);
  }
  return result;
 }
 void clear(){entries.clear();}
}
