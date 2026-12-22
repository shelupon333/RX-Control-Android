package garage.lexcontrol.probe;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class StationaryTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static class Wire extends InputStream {
  final List<String> sent=new ArrayList<>(),events=new ArrayList<>();
  final Map<String,String> inject=new HashMap<>();
  final Set<Integer> advertised=new TreeSet<>();
  final Probe.Guard guard=new Probe.Guard(()->closed=true,Stationary.LIMIT);
  String failure="";
  boolean closed,abort,box;
  Live live;
  Set<String> consent;
  ByteArrayInputStream current=new ByteArrayInputStream(new byte[0]);
  public int available(){return current.available();}
  public int read(){return current.read();}
  Wire(int... pids){for(int p:pids)advertised.add(p);}
  static String frame(int pid,int source,long v){
   int sum=72+107+source+65+pid;
   StringBuilder b=new StringBuilder(Values.fmt("48 6B %02X 41 %02X",source,pid));
   for(int i=Values.width(pid)-1;i>=0;i--){
    int x=(int)(v>>>(8*i))&255;sum+=x;b.append(Values.fmt(" %02X",x));
   }
   return b+Values.fmt(" %02X",sum&255);
  }
  String answer(String q){
   if(inject.containsKey(q))return inject.get(q);
   if(q.equals("ATI")||q.equals("ATZ"))return q+"\rELM327 v1.5\r>";
   if(q.equals("ATDPN"))return "3\r>";
   if(q.equals("ATRV"))return "12.0V\r>";
   if(q.equals("020000"))return "NO DATA>";
   if(q.matches("ATE0|ATL0|ATH1|ATS1|ATM0|ATTP3|ATSW00|ATPC"))return "OK\r>";
   check(q.matches("01[0-5][0-9A-F]"));
   int p=Integer.parseInt(q.substring(2),16);
   check(p==0||advertised.contains(p));
   long v=p==66?12000:p==5?60:0;
   if(p%32==0)for(int id:advertised)if(id>p&&id<=p+32)v|=1L<<(32-id+p);
   return (p==0?"BUS INIT: ...OK\r":"")+frame(p,16,v)+"\r>";
  }
  final OutputStream writer=new OutputStream(){
   public void write(int v){throw new AssertionError();}
   public void write(byte[] bytes){
    check(!closed);
    String q=new String(bytes,StandardCharsets.US_ASCII);
    check(q.endsWith("\r"));
    q=q.substring(0,q.length()-1);
    if(q.startsWith("01")){
     check(sent.get(sent.size()-1).equals("ATRV"));
     if(live==null&&consent==null)check(!sent.contains(q));
    }
    sent.add(q);
    current=new ByteArrayInputStream(answer(q).getBytes(StandardCharsets.US_ASCII));
   }
  };
  void run(String last,boolean success)throws Exception{
   boolean ok=false;
   try{
    if(consent!=null)events.add(Stationary.clearAfterRepair(this,writer,guard,events::add,()->{},consent));
    else if(live!=null)events.add(Stationary.monitor(this,writer,guard,events::add,()->{},live));
    else events.add(Stationary.run(this,writer,guard,events::add,()->{if(abort&&sent.contains("0100"))guard.abort("STOP");},box));
    ok=true;
   }catch(IOException expected){failure=expected.getMessage();}
   if(!closed||ok!=success||!sent.get(sent.size()-1).equals(last))throw new AssertionError(sent+" "+events);
  }
 }
 static String dtc(int source,int x,int y,int z){
  int sum=72+107+source+67;
  String s=Values.fmt("48 6B %02X 43",source);
  for(int v:new int[]{x,y,z}){
   sum+=(v>>>8)+(v&255);s+=Values.fmt(" %02X %02X",v>>>8,v&255);
  }
  return s+Values.fmt(" %02X",sum&255);
 }
 static Wire box(int count,String payload)throws Exception{
  Wire w=new Wire(1,12,13,5);w.box=true;
  w.inject.put("0101",Wire.frame(1,16,(long)count<<24)+">");
  w.inject.put("03",payload+">");return w;
 }
 static void testBox()throws Exception{
  String first=dtc(16,0x0750,0x0301,0x0710);
  String second=dtc(16,0x1760,0,0);
  String zero=dtc(16,0,0,0);
  Wire mixed=box(4,first+"\r\n"+second);mixed.run("ATPC",true);
  check(mixed.sent.equals(Arrays.asList("ATI ATRV ATRV ATRV ATZ ATE0 ATL0 ATH1 ATS1 ATM0 ATTP3 ATDPN ATRV 0100 ATSW00 ATDPN ATRV 010C ATRV 010D ATRV 0101 ATRV 03 ATRV 020000 ATPC".split(" "))));
  check(mixed.events.stream().anyMatch(x->x.contains("АКПП • P0750")));
  check(mixed.events.stream().anyMatch(x->x.contains("Двигатель • P0301")));
  check(mixed.events.stream().anyMatch(x->x.contains("P1760")));
  box(0,zero).run("ATPC",true);
  box(1,zero).run("03",false);
  box(0,second).run("03",false);
  for(String raw:new String[]{"NO DATA","?",first.substring(0,first.length()-3),"43 00 00 00 00 00 00",dtc(24,0x0750,0,0),dtc(16,0,0x0750,0),second+"\r"+second,second.replace("43 ","41 "),second.substring(0,second.length()-2)+"FF"}){
   Wire invalid=box(1,raw);invalid.run("03",false);
   check(invalid.events.stream().noneMatch(x->x.contains("Сводка")));
  }
  Wire moving=box(1,second);moving.inject.put("010D",Wire.frame(13,16,5)+">");moving.run("010D",false);
  check(Transmission.guide.size()+Transmission.related.size()==16);
  System.out.println("Transmission Mode 03, source, empty response, count and mixed frame tests passed");
 }
 static String frozen(int p,int... data){
  int sum=72+107+16+66+p;
  String s=Values.fmt("48 6B 10 42 %02X 00",p);
  for(int v:data){sum+=v;s+=Values.fmt(" %02X",v);}
  return s+Values.fmt(" %02X>",sum&255);
 }
 static Wire repair(){
  Wire w=new Wire(1,12,13){
   String answer(String q){
    if(sent.contains("04")&&q.equals("0101"))return frame(1,16,0)+">";
    if(sent.contains("04")&&q.equals("03"))return dtc(16,0,0,0)+">";
    return super.answer(q);
   }
  };
  w.consent=Collections.singleton("P0171");w.inject.put("0101",Wire.frame(1,16,0x81000000L)+">");
  w.inject.put("03",dtc(16,0x0171,0,0)+">");w.inject.put("04","48 6B 10 44 07>");return w;
 }
 static void testRepair()throws Exception{
  Wire w=repair();w.run("ATPC",true);check(Collections.frequency(w.sent,"04")==1);
  check(w.events.stream().anyMatch(x->x.contains("Стирание подтверждено")));
  w=repair();w.consent=Collections.emptySet();
  try{Stationary.clearAfterRepair(w,w.writer,w.guard,w.events::add,()->{},w.consent);throw new AssertionError();}
  catch(Probe.Stop stop){check(w.sent.isEmpty());}
  w=repair();w.consent=Collections.singleton("P0301");w.run("03",false);check(!w.sent.contains("04"));
  w=repair();w.inject.put("04","NO DATA>");w.run("04",false);check(Collections.frequency(w.sent,"04")==1);
  for(int id:new int[]{12,13}){
   w=repair();String cmd=Values.fmt("01%02X",id);w.inject.put(cmd,Wire.frame(id,16,1)+">");w.run(cmd,false);check(!w.sent.contains("04"));
  }
  w=repair();w.advertised.remove(12);w.run("ATDPN",false);check(!w.sent.contains("04"));
  w=repair();w.inject.put("ATRV","11.9V>");w.run("ATRV",false);check(!w.sent.contains("04"));
  w=box(1,dtc(16,0x0171,0,0));w.inject.put("020000",frozen(0,0x42,0,0,0));
  w.inject.put("020200",frozen(2,1,0x71));w.inject.put("020700",frozen(7,192));w.run("ATPC",true);
  check(w.events.stream().anyMatch(x->x.contains("Кадр 0 • P0171")&&x.contains("+50.0")));
  check(!w.sent.contains("04"));
  w=box(1,dtc(16,0x0171,0,0));w.inject.put("020000","48 6B 10 42 00 00 42 00 00 00 00>");w.run("020000",false);
  w=box(1,dtc(16,0x0171,0,0));w.box=false;w.run("ATPC",true);check(w.sent.contains("03")&&!w.sent.contains("04"));
  System.out.println("Freeze frame, engine DTC and guarded single clear tests passed");
 }
 public static void main(String[] args)throws Exception{
  testBox();testRepair();
  for(String trace:new String[]{"12.4 12.3 12.3 12.3 12.2 12.2 12.2 12.1","12.8 12.8 12.7 12.7 12.6 12.6 12.6 12.5","12.0 15.0 12.0 14.5 13.0 14.9 12.0 15.0"}){
   Wire drift=new Wire(1,12,13,5){
    int next;
    String[] readings=trace.split(" ");
    String answer(String q){return q.equals("ATRV")?readings[next++]+"V>":super.answer(q);}
   };
   drift.run("ATPC",true);
   check(drift.sent.contains("0105"));
   Stationary.Power meter=Stationary.Power.from(String.join("\n",drift.events));
   check(meter.display().contains(trace.startsWith("12.0")?"3,00 В":"0,30 В"));
  }
  for(String bad:new String[]{"11.99V>","15.01V>","15V>","NO DATA>"}){
   Wire w=new Wire(5);w.inject.put("ATRV",bad);w.run("ATRV",false);
   check(!w.sent.contains("0100"));
  }
  Wire upper=box(0,dtc(16,0,0,0));upper.inject.put("ATRV","15.00V>");upper.run("ATPC",true);
  Wire over=box(0,dtc(16,0,0,0));over.inject.put("ATRV","15.01V>");over.run("ATRV",false);
  for(int mv:new int[]{11999,12000,15000,15001}){
   Wire ecu=new Wire(32,64,66,5);
   ecu.inject.put("0142",Wire.frame(66,16,mv)+">");
   boolean ok=mv>=12000&&mv<=15000;
   ecu.run(ok?"ATPC":"0142",ok);
  }
  check(Simulation.SWING.simulate(x->{},true).contains("три замера"));
  check(Simulation.HIGH.simulate(x->{},true).contains("выше"));
  System.out.println("Both voltage traces, swings, adapter and ECU limits passed");
  Wire full=new Wire();
  for(int p=1;p<96;p++)full.advertised.add(p);
  full.run("ATPC",true);
  check(full.sent.stream().filter(s->s.startsWith("01")).count()==96);
  check(full.events.stream().anyMatch(s->s.contains("93.")));
  Wire few=new Wire(5,12,13);few.run("ATPC",true);
  check(few.sent.equals(Arrays.asList("ATI ATRV ATRV ATRV ATZ ATE0 ATL0 ATH1 ATS1 ATM0 ATTP3 ATDPN ATRV 0100 ATSW00 ATDPN ATRV 010C ATRV 010D ATRV 0105 ATPC".split(" "))));
  check(few.events.contains("PID 05 • ОЖ • 20 °C"));
  check(Values.describe(7,134).contains("+4.7"));
  check(Values.describe(16,340).contains("3.40"));
  String good=Wire.frame(0,16,0x08000000);
  for(String raw:new String[]{"NO DATA>","BUS ERROR>","",good+"\r"+good+">",good+" 00>",good.substring(0,good.length()-2)+"FF>",Wire.frame(0,24,0x08000000)+">","41 00 08 00 00 00>"}){
   Wire w=new Wire(5);w.inject.put("0100",raw);w.run("0100",false);
  }
  for(String q:new String[]{"ATTP3","ATDPN","ATRV","ATI","ATH1","ATZ","ATSW00"}){
   Wire w=new Wire(5);w.inject.put(q,q.equals("ATRV")?"15.1V>":q.equals("ATDPN")?"A3>":"?>");w.run(q,false);
  }
  for(int p:new int[]{12,13,66}){
   Wire w=p==66?new Wire(32,64,66,5):new Wire(p,5);String q=Values.fmt("01%02X",p);
   w.inject.put(q,Wire.frame(p,16,1)+">");w.run(q,false);
  }
  Wire cancel=new Wire(5);cancel.abort=true;cancel.run("ATDPN",false);
  Wire wrong=new Wire(5);wrong.inject.put("0105",Wire.frame(6,16,80)+">");wrong.run("0105",false);
  System.out.println("Stationary simulated 93 PID sweep, sparse plan, stop, voltage, protocol, addressing, checksum and corruption tests passed");
 }
}
