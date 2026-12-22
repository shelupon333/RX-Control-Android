package garage.lexcontrol.probe;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.function.*;
import java.util.Timer;
import java.util.TimerTask;

final class Probe {
 // Test policy for a parked car with engine off. Not ECU or battery specifications.
 static final int PILOT_MAX=1500;
 static final int LOW=1200,HIGH=1350,SPAN=30;
 static final class Stop extends IOException {
  Stop(String why){super(why);}
 }
 static final class Guard implements AutoCloseable {
  private final Timer timer=new Timer(true);
  private final Runnable disconnect;
  private TimerTask phase;
  private volatile String reason;
  private final long totalDeadline;
  private long deadline;
  private boolean closed;
  Guard(Runnable disconnect){this(disconnect,12000);}
  Guard(Runnable disconnect,int limit){
   totalDeadline=System.nanoTime()+limit*1000000L;
   this.disconnect=disconnect;
   timer.schedule(new TimerTask(){public void run(){abort("Общий лимит времени");}},limit);
  }
  synchronized void arm(long ms)throws Stop {
   check();
   deadline=System.nanoTime()+ms*1000000L;
   phase=new TimerTask(){public void run(){
    synchronized(Guard.this){if(phase==this)abort("Таймаут связи");}
   }};
   timer.schedule(phase,ms);
  }
  synchronized void check()throws Stop{
   if(System.nanoTime()-totalDeadline>=0)abort("Общий лимит времени");
   if(phase!=null&&System.nanoTime()-deadline>=0)abort("Таймаут связи");
   if(reason!=null||closed)throw new Stop(reason==null?"Сеанс закрыт":reason);
  }
  synchronized void done()throws Stop{
   check();phase.cancel();phase=null;
  }
  synchronized void abort(String why){
   if(closed)return;
   reason=why;close();
  }
  String reason(){return reason;}
  public synchronized void close(){
   if(closed)return;
   closed=true;timer.cancel();disconnect.run();
  }
 }
 interface Pause{void waitGap()throws InterruptedException;}
 static void run(InputStream in,OutputStream out,Guard guard,Consumer<String> log,Pause pause)throws IOException,InterruptedException{
  run(in,out,guard,log,pause,false);
 }
 static void run(InputStream in,OutputStream out,Guard guard,Consumer<String> log,Pause pause,boolean pilotDemo)throws IOException,InterruptedException{
  try{
   log.accept("Запрос версии • ATI");
   String id=exchange(in,out,guard,true);
   if(!id.matches("ELM327 +[vV]?[0-9]{1,2}\\.[0-9]{1,2}[a-zA-Z]?"))
    throw new Stop("Версия не распознана");
   log.accept("Заявленная версия • "+id);
   int min=Integer.MAX_VALUE,max=0;
   for(int i=1;i<=3;i++){
    guard.check();
    if(i>1)pause.waitGap();
    log.accept("Запрос напряжения "+i+" / 3");
    String volts=exchange(in,out,guard,false);
    if(!volts.matches("[0-9]{1,2}\\.[0-9]{1,2}V"))throw new Stop("Ошибка формата напряжения");
    int v=new java.math.BigDecimal(volts.substring(0,volts.length()-1)).movePointRight(2).intValueExact();
    log.accept("Замер "+i+" / 3  •  "+volts);
    min=Math.min(min,v);max=Math.max(max,v);
    if(i>1)log.accept(String.format(java.util.Locale.ROOT,"Разброс • %d,%02d В",(max-min)/100,(max-min)%100));
    if(v<LOW)throw new Stop("Показание ниже 12,0 В");
    if(v>(pilotDemo?PILOT_MAX:HIGH))throw new Stop(pilotDemo?"Показание выше 15,0 В":"Показание выше 13,5 В");
    if(!pilotDemo&&max-min>=SPAN)throw new Stop("Разброс показаний от 0,30 В");
   }
   guard.check();
  }finally{guard.close();}
 }
 private static String exchange(InputStream in,OutputStream out,Guard guard,boolean identity)throws IOException{
  guard.arm(1500);
  if(in.available()!=0)throw new Stop("Неожиданные данные перед запросом");
  String cmd=identity?"ATI":"ATRV";
  guard.check();
  out.write((cmd+"\r").getBytes(StandardCharsets.US_ASCII));
  out.flush();
  StringBuilder data=new StringBuilder();
  for(int n=0;n<128;n++){
   guard.check();
   int b=in.read();
   if(b=='>'){
    String value=data.toString().trim();
    if(value.startsWith(cmd+"\r")||value.startsWith(cmd+"\n"))value=value.substring(cmd.length()).trim();
    if(value.isEmpty()||value.contains("\r")||value.contains("\n")||in.available()!=0)
     throw new Stop("Неоднозначный ответ");
    guard.done();
    return value;
   }
   if(b<0)throw new Stop("Канал закрыт");
   if((b<32&&b!=13&&b!=10)||b>126)throw new Stop("Повреждённый ответ");
   data.append((char)b);
  }
  throw new Stop("Слишком длинный ответ");
 }
}
