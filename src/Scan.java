package garage.lexcontrol.reader;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class Scan {
 static final int LIMIT=65536;
 static final String SAMPLE="41 0C 0B 98\n41 05 80\n41 07 86\n41 0C 27 10\n43 01 71 03 06 00 00\nNO DATA";
 static final class Series {
  int count;
  double low,high,last;
  void add(double v){
   if(count++==0)low=high=v;
   low=Math.min(low,v);high=Math.max(high,v);last=v;
  }
 }
 final Map<Demo.Gauge,Series> series=new EnumMap<>(Demo.Gauge.class);
 final Set<String> codes=new LinkedHashSet<>();
 int accepted,rejected,dtcFrames;
 StringBuilder errors=new StringBuilder();

 static String read(InputStream input)throws IOException{
  if(input==null)throw new IOException();
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  byte[] buffer=new byte[4096];
  for(int n;(n=input.read(buffer))!=-1;){
   if(n==0||out.size()+n>LIMIT)throw new IOException();
   out.write(buffer,0,n);
  }
  return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString();
 }
 static Scan parse(String text){
  if(text.length()>LIMIT||text.getBytes(StandardCharsets.UTF_8).length>LIMIT)
   throw new IllegalArgumentException("Лимит файла — 64 КиБ.");
  Scan result=new Scan();
  String[] lines=text.replaceFirst("^\uFEFF","").split("\\r\\n|\\r|\\n",-1);
  for(int i=0;i<lines.length;i++){
   String line=lines[i];
   if(line.matches(" *"))continue;
   try{
    result.accept(line);
    result.accepted++;
   }catch(IllegalArgumentException ex){
    if(++result.rejected<=10)result.errors.append("Строка ").append(i+1).append(" — ")
      .append(line.matches(" *NO DATA *")?"нет данных":"неподдерживаемый формат или повреждённый ответ").append('\n');
   }
  }
  if(result.codes.size()>64)throw new IllegalArgumentException("Больше 64 разных кодов. Разделите запись на части.");
  return result;
 }
 private void accept(String line){
  if(line.length()>64||!line.matches(" *([0-9a-fA-F]{2} *)+"))throw new IllegalArgumentException();
  String hex=line.replace(" ","").toUpperCase(Locale.ROOT);
  if(hex.startsWith("41")&&hex.length()>=6){
   int pid=Integer.parseInt(hex.substring(2,4),16);
   for(Demo.Gauge g:Demo.Gauge.values())if(pid==g.pid){
    double v=PidDecoder.value(line,pid);
    series.computeIfAbsent(g,k->new Series()).add(v);
    return;
   }
  }
  // Legacy Mode 03: three two-byte slots. Reject count-prefixed and partial frames.
  if(!hex.startsWith("43")||hex.length()!=14)throw new IllegalArgumentException();
  List<String> frame=new ArrayList<>();
  boolean padding=false;
  for(int i=2;i<14;i+=4){
   int word=Integer.parseInt(hex.substring(i,i+4),16);
   if(word==0){padding=true;continue;}
   if(padding)throw new IllegalArgumentException();
   frame.add(String.format(Locale.ROOT,"%c%04X","PCBU".charAt(word>>>14),word&0x3fff));
  }
  codes.addAll(frame);
  dtcFrames++;
 }
 String summary(){return "Принято строк — "+accepted+" • отклонено — "+rejected+" • разных кодов — "+codes.size();}
 String report(String source){
  StringBuilder out=new StringBuilder("RX Control SAFE 0.6.0  /  ").append(source)
    .append("\nРазбор сохранённых ответов. Автомобиль и источник данных не подтверждены.\n")
    .append(summary()).append("\n\n");
  if(rejected>0)out.append("Разбор неполный. Показаны первые 10 замечаний.\n").append(errors).append('\n');
  if(accepted==0)return out.append("Нет подходящих строк. Нужны ответы 41 или 43 без заголовков.").toString();
  for(Map.Entry<Demo.Gauge,Series> entry:series.entrySet()){
   Demo.Gauge g=entry.getKey();Series s=entry.getValue();
   out.append(g.title).append(" • ").append(g.format(s.last)).append('\n');
   if(s.count>1)out.append("Последнее принятое из ").append(s.count).append(" • мин. ").append(g.format(s.low))
     .append(" • макс. ").append(g.format(s.high)).append('\n');
   out.append('\n');
  }
  if(dtcFrames==0)out.append("Ответов 43 не распознано. Наличие ошибок неизвестно.");
  else if(codes.isEmpty())out.append("В принятых строках 43 нет кодов. Это не подтверждает исправность автомобиля.");
  else{
   out.append("Формат 43 без счётчика. Для CAN расшифровка недостоверна.\nКоды из записи • ").append(String.join(", ",codes)).append("\nСправочник RX 300 1MZ-FE • RM785E. Сверьте с годом и рынком.\n");
   for(String code:codes)out.append('\n').append(code).append(" • ")
    .append(Guide.codes.getOrDefault(code,"Нет в справочнике. Уточните блок и версию автомобиля.")).append('\n');
  }
  return out.toString();
 }
}
