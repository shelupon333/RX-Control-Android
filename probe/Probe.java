package garage.lexcontrol.probe;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.function.*;

final class Probe {
 static void run(InputStream in,OutputStream out,BooleanSupplier cancelled,Consumer<String> log)throws IOException {
  if(cancelled.getAsBoolean())throw new InterruptedIOException();
  log.accept("Запрос версии • ATI");
  out.write("ATI\r".getBytes(StandardCharsets.US_ASCII));
  out.flush();
  String id=response(in,"ATI",cancelled);
  if(!id.matches("ELM327 +[vV]?[0-9]{1,2}\\.[0-9]{1,2}[a-zA-Z]?"))
   throw new IOException("Неизвестный ответ ATI");
  log.accept("Заявленная версия • "+id);
  if(cancelled.getAsBoolean())throw new InterruptedIOException();
  out.write("ATRV\r".getBytes(StandardCharsets.US_ASCII));
  out.flush();
  String volts=response(in,"ATRV",cancelled);
  if(!volts.matches("[0-9]{1,2}\\.[0-9]{1,2}V"))throw new IOException("Неизвестный ответ ATRV");
  log.accept("Показание адаптера • "+volts);
 }
 private static String response(InputStream in,String echo,BooleanSupplier cancelled)throws IOException{
  StringBuilder data=new StringBuilder();
  for(int n=0;n<128;n++){
   if(cancelled.getAsBoolean())throw new InterruptedIOException();
   int b=in.read();
   if(b=='>'){
    String value=data.toString().trim();
    if(value.startsWith(echo+"\r")||value.startsWith(echo+"\n"))value=value.substring(echo.length()).trim();
    if(value.isEmpty()||value.contains("\r")||value.contains("\n"))throw new IOException();
    return value;
   }
   if((b<32&&b!=13&&b!=10)||b>126)throw new IOException();
   data.append((char)b);
  }
  throw new IOException();
 }
}
