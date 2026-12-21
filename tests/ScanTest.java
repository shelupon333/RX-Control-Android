package garage.lexcontrol.reader;
import java.io.*;

public class ScanTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void reject(byte[] bytes)throws IOException{
  try{Scan.read(new ByteArrayInputStream(bytes));throw new AssertionError();}
  catch(IOException expected){}
 }
 public static void main(String[] args)throws Exception{
  Scan demo=Scan.parse(Scan.SAMPLE);
  check(demo.accepted==5&&demo.rejected==1&&demo.codes.size()==2);
  String report=demo.report("ДЕМО");
  check(report.contains("P0171")&&report.contains("P0306")&&report.contains("Строка 6"));
  Scan.Series rpm=demo.series.get(Demo.Gauge.RPM);
  check(rpm.count==2&&rpm.low==742&&rpm.high==2500&&rpm.last==2500);
  Scan mixed=Scan.parse("\uFEFF410580\r\n43 40 02 80 03 c0 04\r43400200000000\n\nSECRET");
  check(mixed.accepted==3&&mixed.rejected==1&&!mixed.report("TXT").contains("SECRET"));
  check(String.join(",",mixed.codes).equals("C0002,B0003,U0004"));
  for(String raw:new String[]{"43 01 71 00 00 03 06","43 02 01 71 03 06 00 00","43 01 71","4301710000000000","4 10580","41 05 80>","410580\t","41 0C 0B","7E8 03 41 05 80"}){
   Scan bad=Scan.parse(raw);
   check(bad.accepted==0&&bad.rejected==1&&bad.codes.isEmpty()&&bad.series.isEmpty());
  }
  check(Scan.parse("410580").report("TXT").contains("неизвестно"));
  check(Scan.parse("43000000000000").report("TXT").contains("нет кодов"));
  check(Scan.parse("").accepted==0);
  check(Scan.parse("410580\n".repeat(9000)).accepted==9000);
  reject(new byte[]{(byte)0xff});
  reject(new byte[65537]);
  check(Scan.read(new ByteArrayInputStream(new byte[65536])).length()==65536);
  System.out.println(report);
  System.out.println("Scan checks passed");
 }
}
