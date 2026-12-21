package garage.lexcontrol.probe;
import java.io.*;
import java.util.concurrent.atomic.*;
public class ProbeTest {
 static void check(String reply,String expected,boolean success,boolean cancel)throws IOException{
  ByteArrayOutputStream sent=new ByteArrayOutputStream();
  AtomicBoolean stop=new AtomicBoolean();
  boolean ok=false;
  try{
   Probe.run(new ByteArrayInputStream(reply.getBytes("US-ASCII")),sent,stop::get,
      line->{if(cancel&&line.startsWith("Заявленная"))stop.set(true);});
   ok=true;
  }catch(IOException expectedError){}
  if(ok!=success||!sent.toString("US-ASCII").equals(expected))throw new AssertionError(reply);
 }
 public static void main(String[] args)throws Exception{
  String id="ELM327 v1.5\r>",both="ATI\rATRV\r";
  check("ATI\r\r"+id+"ATRV\r12.6V\r>",both,true,false);
  check("ELM327 v2.1\n>13.00V>",both,true,false);
  check(id+"12.6V>","ATI\r",false,true);
  for(String bad:new String[]{"",">","? >","NO DATA>","ELM327 v1.5\rOK>","ELM327 v1.5","x".repeat(129)+">","\0>"})
   check(bad,"ATI\r",false,false);
  for(String bad:new String[]{"? >", "12.3V\r14.5V>","12V>","STOPPED>"})check(id+bad,both,false,false);
  System.out.println("Adapter-only tests passed");
 }
}
