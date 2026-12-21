package garage.lexcontrol.reader;
public class DecoderTest {
 static void eq(double a,double b){if(Math.abs(a-b)>0.00001)throw new AssertionError(a+" != "+b);}
 static void reject(String raw,int pid,int n){try{PidDecoder.payload(raw,pid,n);}catch(IllegalArgumentException expected){return;}throw new AssertionError("Accepted invalid response");}
 public static void main(String[] args){
  eq(PidDecoder.value("41 0C 0B 98",12),742);
  eq(PidDecoder.value("41 05 80",5),88);
  eq(PidDecoder.value("41 06 80",6),0);
  eq(PidDecoder.value("41 07 00",7),-100);
  eq(PidDecoder.value("41 42 37 14",66),14.1);
  reject("41 0D 00",12,2);
  reject("41 0C 00",12,2);
  reject("41 0C 00 00 00",12,2);
  reject("41 0C 00 00\n41 0C 00 01",12,2);
  reject("NO DATA",12,2);
  reject(null,12,2);
  for(String raw:new String[]{"4 10C0B98","41 0C 0 B98","410C0B98\r","\000410C0B98","410C0B98"+" ".repeat(57)}) reject(raw,12,2);
  eq(PidDecoder.value(" 410c0b98 ",12),742);
  for(Demo.Gauge gauge:Demo.Gauge.values()){
   for(Demo.Scene scene:Demo.Scene.values())
    if(gauge.reading(scene).equals("Нет данных")!=(scene==Demo.Scene.LOST))throw new AssertionError(gauge);
  }
  if(!Demo.Gauge.RPM.reading(Demo.Scene.LOAD).equals("2500 об/мин")||!Demo.Gauge.LONG1.reading(Demo.Scene.IDLE).equals("+4,7 %"))throw new AssertionError("Demo values");
  for(int year=1998;year<=2003;year++)for(VehicleProfile.Market m:VehicleProfile.Market.values())for(VehicleProfile.Chassis c:VehicleProfile.Chassis.values()){
   VehicleProfile profile=new VehicleProfile(year,m,c);
   if(profile.approvedForLiveDiagnostics()||profile.candidate()!=(m!=VehicleProfile.Market.UNKNOWN&&c!=VehicleProfile.Chassis.UNKNOWN))throw new AssertionError(profile.label());
  }
  long mask=PidDecoder.bitmap("41 00 80 00 00 01",0);
  if(!VehicleProfile.supportsPid(mask,0,1)||!VehicleProfile.supportsPid(mask,0,32)||VehicleProfile.supportsPid(mask,0,2))throw new AssertionError("Bitmap");
  VehicleProfile p=new VehicleProfile(1999,VehicleProfile.Market.CANADA,VehicleProfile.Chassis.MCU15);
  if(!p.candidate()||p.approvedForLiveDiagnostics())throw new AssertionError("Profile gate");
  System.out.println("Decoder and profile checks passed");
 }
}
