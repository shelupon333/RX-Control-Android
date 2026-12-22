package garage.lexcontrol.probe;

import java.io.*;
import java.util.Locale;
import java.util.function.Consumer;
import java.nio.charset.StandardCharsets;

// One session. No terminal, protocol search, retries, or arbitrary request construction.
final class Stationary {
 static final int LIMIT=120000;
 private enum Cmd {
  ATI,ATRV,ATZ,ATE0,ATL0,ATH1,ATS1,ATM0,ATTP3,ATDPN,ATSW00,ATPC,
  DTC,PID;
  final String wire;
  Cmd(){wire=name();}

 }
 private final InputStream in;
 private final OutputStream out;
 private final Probe.Guard guard;
 private final Consumer<String> log;
 private final Probe.Pause gap;
 private Live live;
 private final Power power=new Power();
 static final class Power {
  int low=Integer.MAX_VALUE,high=0,last=-1,previous=-1;
  static String volts(int v){return Values.fmt("%d,%02d В",v/100,v%100);}
  void add(int v){
   previous=last;last=v;low=Math.min(low,v);high=Math.max(high,v);
  }
  String reason(int min,int max){
   if(last<min)return "ELM • "+volts(last)+" ниже "+volts(min);
   if(last>max)return "ELM • "+volts(last)+" выше "+volts(max);
   if(high-low<Probe.SPAN)return "";
   return "Разброс за сеанс "+volts(high-low)+" (порог "+volts(Probe.SPAN)+"). "+
    (Math.abs(last-previous)>=Probe.SPAN?"Порог достигнут и за один шаг":"Последний шаг "+volts(Math.abs(last-previous)));
  }
  String display(){
   if(last<0)return "";
   return "ELM • "+volts(last)+" • разброс "+volts(high-low)+"\nМин. "+volts(low)+" • макс. "+volts(high)+"\n";
  }
  void accept(String line){
   String tag="Питание по ELM • ";
   int pos=line.indexOf(tag);
   if(pos<0)return;
   String raw=line.substring(pos+tag.length());
   if(raw.matches("[0-9]{1,2}[.][0-9]{1,2}V"))add(parse(raw));
  }
  static int parse(String raw){return new java.math.BigDecimal(raw.substring(0,raw.length()-1)).movePointRight(2).intValueExact();}
  static Power from(String report){
   Power p=new Power();
   for(String line:report.split("\n"))p.accept(line);
   return p;
  }
 }
 private Stationary(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log,Probe.Pause gap){
  this.in=in;this.out=out;this.guard=guard;this.log=log;this.gap=gap;
 }
 static String run(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log,Probe.Pause gap)throws IOException,InterruptedException{
  return run(in,out,guard,log,gap,false);
 }
 static String run(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log,Probe.Pause gap,boolean transmission)throws IOException,InterruptedException{
  try{return new Stationary(in,out,guard,log,gap).read(transmission);}
  finally{guard.close();}
 }
 static String monitor(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log,Probe.Pause gap,Live profile)throws IOException,InterruptedException{
  try{
   Stationary session=new Stationary(in,out,guard,log,gap);
   session.live=java.util.Objects.requireNonNull(profile);
   return session.read(false);
  }finally{guard.close();}
 }
 private String read(boolean transmission)throws IOException,InterruptedException{
  String id=exchange(Cmd.ATI);
  if(!id.matches("ELM327 +[vV]?[0-9]{1,2}\\.[0-9]{1,2}[a-zA-Z]?"))throw new Probe.Stop("Неизвестный адаптер");
  log.accept("Версия со слов адаптера • "+id);
  voltage();pause();voltage();pause();voltage();
  if(!exchange(Cmd.ATZ).equals(id))throw new Probe.Stop("Версия после перезапуска не совпала");
  for(Cmd c:new Cmd[]{Cmd.ATE0,Cmd.ATL0,Cmd.ATH1,Cmd.ATS1,Cmd.ATM0,Cmd.ATTP3})ok(c);
  protocol();
  voltage();
  long[] masks=new long[3];
  masks[0]=frame(0);
  ok(Cmd.ATSW00);
  protocol();
  if(masks[0]==0)throw new Probe.Stop("Пустая маска");
  log.accept("ISO 9141-2 • получен ответ 0100");
  if(live!=null)return stream(masks[0]);
  if(transmission)return readTransmission(masks[0]);
  for(int page=1;page<3&&(masks[page-1]&1)!=0;page++){
   pause();voltage();masks[page]=frame(page*32);
  }
  if((masks[2]&1)!=0)log.accept("Есть PID выше 5F • вне данной версии");
  java.util.Set<Integer> plan=new java.util.LinkedHashSet<>();
  StringBuilder supported=new StringBuilder();
  for(int pid=1;pid<96;pid++)if(pid%32!=0&&(masks[pid/32]&(1L<<(32-pid%32)))!=0){
   supported.append(Values.fmt(" %02X",pid));
  }
  log.accept("Заявлены PID •"+supported);
  for(int pid:new int[]{12,13,66,1,5,15,16,17,3,6,7,8,9})plan.add(pid);
  for(int pid=1;pid<96;pid++)if(pid%32!=0)plan.add(pid);
  int count=0;
  for(int pid:plan){
   if((masks[pid/32]&(1L<<(32-pid%32)))==0)continue;
   pause();voltage();
   long value=frame(pid);
   log.accept(Values.fmt("PID %02X • ",pid)+Values.describe(pid,value));
   count++;
   if((pid==12||pid==13)&&value!=0)throw new Probe.Stop("Есть обороты или скорость");
   if(pid==66&&(value<12000||value>13500))throw new Probe.Stop("Питание ЭБУ вне границ теста");
  }
  ok(Cmd.ATPC);
  guard.check();
  return "Получено параметров • "+count+". Сеанс закрыт.";
 }
 private String stream(long mask)throws IOException,InterruptedException{
  java.util.List<Integer> ids=live.schedule(mask);
  StringBuilder plan=new StringBuilder("Группа • "+live+" • каналы");
  for(int pid:ids)plan.append(Values.fmt(" %02X",pid));
  log.accept(plan.toString());
  long start=System.nanoTime();
  int count=0;
  while(count<72&&System.nanoTime()-start<85000000000L){
   int pid=ids.get(count%ids.size());
   pause();voltage();
   long v=frame(pid);
   if(pid==13&&v!=0)throw new Probe.Stop("Обнаружено движение. Только на стоянке");
   if(pid==12&&v==0)throw new Probe.Stop("Мотор остановлен");
   log.accept(Values.fmt("PID %02X • ",pid)+Values.describe(pid,v));
   count++;
  }
  ok(Cmd.ATPC);guard.check();
  return "Запись завершена • замеров "+count;
 }
 private String readTransmission(long mask)throws IOException,InterruptedException{
  int expected=-1;
  for(int pid:new int[]{12,13,1}){
   if((mask&(1L<<(32-pid)))==0)continue;
   pause();voltage();
   long v=frame(pid);
   log.accept(Values.fmt("PID %02X • ",pid)+Values.describe(pid,v));
   if(pid==1)expected=(int)(v>>>24)&127;
   else if(v!=0)throw new Probe.Stop("Есть обороты или скорость");
  }
  pause();voltage();
  String raw=exchange(Cmd.DTC);
  java.util.Set<String> codes=Transmission.parse(raw,expected);
  for(String row:raw.split("[\\r\\n]+"))log.accept("RX • "+row);
  ok(Cmd.ATPC);guard.check();
  log.accept("Сводка • Сохранённые OBD-II • "+codes.size()+" всего"+(expected<0?" • без сверки 0101":""));
  for(String code:codes)log.accept("Сводка • "+Transmission.explain(code));
  log.accept("Сводка • Расшифровка U140F по RM785E ориентировочная. Полнота диагностики АКПП не подтверждена.");
  return codes.isEmpty()?"В ответе 03 нет сохранённых кодов.":"Ответ 03 прочитан • см. раздел АКПП";
 }
 private void pause()throws IOException,InterruptedException{
  guard.check();gap.waitGap();guard.check();
 }
 private void protocol()throws IOException{
  if(!exchange(Cmd.ATDPN).equals("3"))throw new Probe.Stop("Нет подтверждения ISO 9141-2");
 }
 private void ok(Cmd c)throws IOException{
  if(!exchange(c).equals("OK"))throw new Probe.Stop("Не подтверждена команда адаптера "+c.wire);
 }
 private void voltage()throws IOException{
  String raw=exchange(Cmd.ATRV);
  if(!raw.matches("[0-9]{1,2}\\.[0-9]{1,2}V"))throw new Probe.Stop("Недостоверный формат ATRV");
  int value=Power.parse(raw);
  power.add(value);
  log.accept("Питание по ELM • "+raw);
  int min=live==null?Probe.LOW:1320,max=live==null?Probe.HIGH:1500;
  String reason=power.reason(min,max);
  if(!reason.isEmpty())throw new Probe.Stop(reason);
 }
 private long frame(int pid)throws IOException{
  int n=Values.width(pid);
  String raw=exchange(Cmd.PID,pid);
  if(!raw.matches("[0-9A-Fa-f]{2}( +[0-9A-Fa-f]{2}){"+(n+5)+"}"))
   throw new Probe.Stop("Неожиданный формат кадра "+Values.fmt("01%02X",pid));
  String[] parts=raw.split(" +");
  int[] b=new int[parts.length];int sum=0;
  for(int i=0;i<b.length;i++){b[i]=Integer.parseInt(parts[i],16);if(i<b.length-1)sum+=b[i];}
  if((sum&255)!=b[b.length-1])throw new Probe.Stop("Контрольная сумма не совпала");
  if(b[0]!=72||b[1]!=107||b[2]!=16)throw new Probe.Stop("Неподтверждённый адрес блока");
  if(b[3]!=65||b[4]!=pid)throw new Probe.Stop("Ответ не соответствует запросу");
  log.accept("RX • "+raw.toUpperCase(Locale.ROOT));
  long result=0;
  for(int i=5;i<5+n;i++)result=result*256+b[i];
  return result;
 }
 private String exchange(Cmd c)throws IOException{
  if(c==Cmd.PID)throw new Probe.Stop("PID не задан");
  return exchange(c,-1);
 }
 private String exchange(Cmd c,int pid)throws IOException{
  if(c==Cmd.PID&&(pid<0||pid>=96))throw new Probe.Stop("Запрос запрещён");
  String wire=c==Cmd.PID?Values.fmt("01%02X",pid):c==Cmd.DTC?"03":c.wire;
  guard.arm(pid==0?10000:c==Cmd.ATZ?3500:1500);
  if(in.available()!=0)throw new Probe.Stop("Лишние данные перед запросом");
  log.accept("TX • "+wire);
  guard.check();
  out.write((wire+"\r").getBytes(StandardCharsets.US_ASCII));out.flush();
  StringBuilder data=new StringBuilder();
  for(int i=0;i<(c==Cmd.DTC?2048:160);i++){
   guard.check();
   int b=in.read();
   if(b=='>'){
    guard.check();
    if(in.available()!=0)throw new Probe.Stop("Лишний ответ");
    String raw=data.toString().trim();
    if(raw.startsWith(wire+"\r")||raw.startsWith(wire+"\n"))raw=raw.substring(wire.length()).trim();
    if(pid==0)raw=raw.replaceFirst("^BUS INIT: *\\.\\.\\. *OK[\\r\\n]+","");
    if(raw.isEmpty()||c!=Cmd.DTC&&(raw.contains("\r")||raw.contains("\n")))throw new Probe.Stop("Пустой или неоднозначный ответ "+wire);
    if(raw.matches("NO DATA|UNABLE TO CONNECT|BUS ERROR|STOPPED|DATA ERROR|BUS INIT: *\\.* *ERROR|\\?"))
     throw new Probe.Stop(wire+" • "+raw);
    guard.done();return raw;
   }
   if(b<0)throw new Probe.Stop("Обрыв связи");
   if((b<32&&b!=13&&b!=10)||b>126)throw new Probe.Stop("Повреждённые данные");
   data.append((char)b);
  }
  throw new Probe.Stop("Превышена длина ответа");
 }
}
