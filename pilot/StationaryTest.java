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
  boolean closed,abort;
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
     check(!sent.contains(q));
    }
    sent.add(q);
    current=new ByteArrayInputStream(answer(q).getBytes(StandardCharsets.US_ASCII));
   }
  };
  void run(String last,boolean success)throws Exception{
   boolean ok=false;
   try{
    events.add(Stationary.run(this,writer,guard,events::add,()->{if(abort&&sent.contains("0100"))guard.abort("STOP");}));
    ok=true;
   }catch(IOException expected){}
   if(!closed||ok!=success||!sent.get(sent.size()-1).equals(last))throw new AssertionError(sent+" "+events);
  }
 }
 public static void main(String[] args)throws Exception{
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
   Wire w=new Wire(5);w.inject.put(q,q.equals("ATRV")?"14.5V>":q.equals("ATDPN")?"A3>":"?>");w.run(q,false);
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
