package garage.lexcontrol.reader;
import android.bluetooth.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
class Link {
 final long started=android.os.SystemClock.elapsedRealtime(); long last=-1, voltage=-1; boolean selected,confirmed; volatile boolean closed;
 final BluetoothSocket socket; final StringBuilder trace=new StringBuilder();
 Link(BluetoothDevice d)throws IOException{socket=d.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));}
 void close(){closed=true;try{socket.close();}catch(Exception ignored){}}
 synchronized String query(String q)throws Exception{
  try{return exchange(q);}catch(Exception e){close();throw e;}
 }
 private String exchange(String q)throws Exception{
  if(closed)throw new IOException("SAFE: закрыто");
  long now=android.os.SystemClock.elapsedRealtime();
  if(last>=0 && now-last<Safe.GAP)Thread.sleep(Safe.GAP-(now-last));
  now=android.os.SystemClock.elapsedRealtime();
  if(closed)throw new IOException("SAFE: закрыто");
  Safe.check(q,now,started,last,voltage,selected,confirmed);last=now;
  InputStream in=socket.getInputStream();
  socket.getOutputStream().write((q+"\r").getBytes(StandardCharsets.US_ASCII));
  StringBuilder s=new StringBuilder();long end=android.os.SystemClock.elapsedRealtime()+(q.equals("0100")?22000:6500);
  while(!closed && android.os.SystemClock.elapsedRealtime()<end && android.os.SystemClock.elapsedRealtime()-started<Safe.LIMIT){
   if(!socket.isConnected())throw new IOException("Связь прервана");
   if(in.available()==0){Thread.sleep(15);continue;}
   int b=in.read();if(b==-1)throw new IOException("Канал закрыт");
   if(b=='>'){String out=s.toString().trim();if(!Safe.reply(q,out))throw new IOException("SAFE: некорректный ответ "+q);if(q.equals("ATRV")){if(!Safe.voltage(out))throw new IOException("SAFE: напряжение вне диапазона");voltage=android.os.SystemClock.elapsedRealtime();} if(q.equals("ATTP3")){if(!out.equals("OK"))throw new IOException("SAFE: протокол отклонён");selected=true;} if(q.equals("ATDPN")){if(!Safe.protocol(out))throw new IOException("SAFE: другой протокол");confirmed=true;}if(trace.length()<4000)trace.append(q+"  →  "+out+"\n");return out;}
   if(b!=10&&b!=13&&(b<32||b>126))throw new IOException("SAFE: недопустимый байт");
   if(s.length()>=4096)throw new IOException("Слишком длинный ответ");
   s.append((char)b);
  }
  throw new IOException("Таймаут "+q+". Проверь адаптер и зажигание.");
 }
}
