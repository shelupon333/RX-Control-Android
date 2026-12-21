package garage.lexcontrol.probe;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

public class ProbeTest {
 static final String ID="ATI\r\rELM327 v1.5\r>",V="ATRV\r12.6V\r>";
 static class Wire extends InputStream {
  ByteArrayInputStream current=new ByteArrayInputStream(new byte[0]);
  int count;
  boolean closed;
  final String[] replies;
  Wire(String[] replies){this.replies=replies;}
  public int available(){return current.available();}
  public int read(){return current.read();}
  OutputStream writer=new OutputStream(){
   public void write(int b){throw new AssertionError();}
   public void write(byte[] command){
    String wanted=count==0?"ATI\r":"ATRV\r";
    if(closed||count>=replies.length||!new String(command,StandardCharsets.US_ASCII).equals(wanted))
      throw new AssertionError("Unexpected write "+count);
    current=new ByteArrayInputStream(replies[count++].getBytes(StandardCharsets.US_ASCII));
   }
  };
 }
 static void test(boolean success,boolean cancel,String... replies)throws Exception{
  Wire w=new Wire(replies);
  Probe.Guard guard=new Probe.Guard(()->w.closed=true);
  boolean ok=false;
  try{
   Probe.run(w,w.writer,guard,line->{},()->{if(cancel)guard.abort("STOP");});
   ok=true;
  }catch(IOException expected){}
  if(!w.closed||ok!=success||w.count!=replies.length)throw new AssertionError(java.util.Arrays.toString(replies));
 }
 public static void main(String[] args)throws Exception{
  test(true,false,ID,V,V,V);
  test(true,false,"ELM327 v2.1\n>","12.0V>","12.29V>","12.1V>");
  test(true,false,ID,"13.5V>","13.50V>","13.4V>");
  test(false,true,ID,V);
  test(false,false,ID,V,"12.9V>");
  test(false,false,ID,V,"12.8V>","12.91V>");
  test(false,false,ID,V,"");
  test(false,false,ID,V,V,"19.9V>");
  for(String bad:new String[]{"",">","? >","NO DATA>","ELM327 v1.5\rOK>","ELM327 v1.5","x".repeat(129)+">","\0>",ID+V})
   test(false,false,bad);
  for(String bad:new String[]{"? >", "12.3V\r14.5V>","12V>","STOPPED>","0.0V>","11.99V>","13.51V>","19.9V>",V+V})
   test(false,false,ID,bad);
  CountDownLatch closed=new CountDownLatch(1);
  Probe.Guard guard=new Probe.Guard(closed::countDown);
  guard.arm(30);
  if(!closed.await(2,TimeUnit.SECONDS))throw new AssertionError("Deadline missed");
  try{guard.done();throw new AssertionError("Late completion");}catch(Probe.Stop expected){}
  System.out.println("Adapter voltage, disconnect, cancellation, deadline and command tests passed");
 }
}
