package garage.lexcontrol.probe;

import java.io.*;
import java.util.function.Consumer;
import java.nio.charset.StandardCharsets;

// In-memory scripted replies. No Android device or Bluetooth socket is involved.
enum Simulation {
 NORMAL("Три стабильных замера","12.60V>","12.61V>","12.59V>"),
 LOW("Низкое показание","11.8V>"),
 HIGH("Высокое показание","12.6V>","15.1V>"),
 SWING("Разброс 0,30 В","12.6V>","12.9V>","12.7V>"),
 DROP("Обрыв на втором замере","12.6V>","12."),
 GARBAGE("Два ответа подряд","12.6V>12.7V>");
 final String title;
 private final String[] readings;
 Simulation(String title,String... values){this.title=title;readings=values;}
 public String toString(){return title;}
 String simulate(Consumer<String> log){
  return simulate(log,false);
 }
 String simulate(Consumer<String> log,boolean pilot){
  class Wire extends InputStream{
   ByteArrayInputStream data=new ByteArrayInputStream(new byte[0]);
   public int available(){return data.available();}
   public int read(){return data.read();}
  }
  Wire wire=new Wire();
  OutputStream sink=new OutputStream(){
   int index;
   public void write(int value)throws IOException{throw new IOException();}
   public void write(byte[] command)throws IOException{
    String expected=index==0?"ATI\r":"ATRV\r";
    if(!expected.equals(new String(command,StandardCharsets.US_ASCII))||index>readings.length)
     throw new IOException();
    String reply=index==0?"ELM327 v1.5>":readings[index-1];
    wire.data=new ByteArrayInputStream(reply.getBytes(StandardCharsets.US_ASCII));
    index++;
   }
  };
  try{
   Probe.run(wire,sink,new Probe.Guard(()->{}),log,()->{},pilot);
   return "ДЕМО • три замера в пределах теста";
  }catch(Probe.Stop stop){return "ДЕМО • СТОП • "+stop.getMessage();}
  catch(InterruptedException e){Thread.currentThread().interrupt();return "ДЕМО • прервано";}
  catch(IOException e){return "ДЕМО • ошибка имитатора";}
 }
}
