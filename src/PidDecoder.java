package garage.lexcontrol.reader;
import java.util.Locale;
final class PidDecoder {
 static byte[] payload(String raw,int pid,int length) {
  if(raw==null || length<1 || length>4 || pid<0 || pid>255) throw new IllegalArgumentException("Invalid input");
  String line=raw.trim().toUpperCase(Locale.ROOT);
  if(!line.matches("[0-9A-F ]+")) throw new IllegalArgumentException("Malformed or multiple responses");
  String hex=line.replace(" ","");
  String prefix=String.format(Locale.ROOT,"41%02X",pid);
  if(!hex.startsWith(prefix)||hex.length()!=4+length*2) throw new IllegalArgumentException("Unexpected response");
  byte[] result=new byte[length];
  for(int i=0;i<length;i++) result[i]=(byte)Integer.parseInt(hex.substring(4+i*2,6+i*2),16);
  return result;
 }
 static long bitmap(String raw,int base){
  byte[] b=payload(raw,base,4);long result=0;
  for(byte v:b)result=(result<<8)|(v&255);
  return result;
 }
 static double value(String raw,int pid){
  int n;
  switch(pid){
   case 0x0C: case 0x10: case 0x42:n=2;break;
   case 0x04:case 0x05:case 0x06:case 0x07:case 0x08:case 0x09:case 0x0B:case 0x0D:case 0x0F:case 0x11:case 0x2F:n=1;break;
   default:throw new IllegalArgumentException("Unsupported PID");
  }
  byte[] b=payload(raw,pid,n);int a=b[0]&255;int ab=n==2?a*256+(b[1]&255):a;
  switch(pid){
   case 0x0C:return ab/4.0;
   case 0x10:return ab/100.0;
   case 0x42:return ab/1000.0;
   case 0x05:case 0x0F:return a-40;
   case 0x06:case 0x07:case 0x08:case 0x09:return (a-128)*100.0/128;
   case 0x04:case 0x11:case 0x2F:return a*100.0/255;
   default:return a;
  }
 }
}
