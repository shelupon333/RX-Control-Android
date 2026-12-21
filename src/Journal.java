package garage.lexcontrol.reader;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.time.Instant;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Journal {
 private final Path file;
 private final Deque<String> lines=new ArrayDeque<>();
 private boolean failed;
 Journal(File dir){
  file=new File(dir,"events.txt").toPath();
  try{
   if(Files.exists(file))lines.addAll(Files.readAllLines(file,UTF_8));
  }catch(IOException e){failed=true;}
 }
 synchronized void record(String event){
  lines.addLast(Instant.now()+"  "+event.replace('\n',' ').replace('\r',' '));
  while(lines.size()>100)lines.removeFirst();
  save();
 }
 private void save(){
  try{
   Path temp=file.resolveSibling("events.tmp");
   Files.write(temp,lines,UTF_8);
   Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
   failed=false;
  }catch(IOException e){failed=true;}
 }
 synchronized boolean clear(){
  lines.clear();save();return !failed;
 }
 synchronized String report(){
  return "RX Control SAFE 0.6.0 • Отчёт о работе приложения\nСвязь с автомобилем отключена. Время UTC.\nДЕМО = синтетические данные. ВВОД = введено вручную.\n"+
    (failed?"Ошибка локального хранения. Часть событий может отсутствовать.\n":"")+String.join("\n",lines)+"\n";
 }
 void crash(Throwable error){
  StringBuilder note=new StringBuilder("СБОЙ ");
  for(int n=0;n<3 && error!=null;n++,error=error.getCause()){
   note.append(error.getClass().getName());
   int i=0;
   for(StackTraceElement frame:error.getStackTrace()){
    if(i++>=8)break;
    note.append(" / ").append(frame);
   }
   note.append(" ");
  }
  record(note.toString());
 }
}
