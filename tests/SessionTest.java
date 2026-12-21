package garage.lexcontrol.reader;
public class SessionTest {
 public static void main(String[] args) {
  DiagnosticSession s=new DiagnosticSession(new VehicleProfile(1999,VehicleProfile.Market.CANADA,VehicleProfile.Chassis.MCU15));
  boolean blocked=false;
  try{s.start();}catch(IllegalStateException expected){blocked=true;}
  if(!blocked||s.supported(12))throw new AssertionError("Unvalidated profile enabled");
  for(String q:new String[]{"04","08","0902","ATSH7E0","010C\r04","010c","ATSP0","ATMA"})
   if(Safe.permits(q))throw new AssertionError("Unexpected allowed command "+q);
  if(!Safe.permits("010C")||!Safe.voltage("12.0V")||Safe.voltage("15.6V")||Safe.voltage("11.9V"))throw new AssertionError("Guard");
  for(String raw:new String[]{"NO DATA","41 05 80","41 00 80","41 00 80 00 00 01 00","41 00 80 00 00 01\r41 00 80 00 00 01",null})
   if(Safe.reply("0100",raw))throw new AssertionError("Invalid bitmap accepted "+raw);
  if(!Safe.reply("0100","41 00 80 00 00 01")||!Safe.reply("010C","41 0C 0B 98")
    ||Safe.reply("010C","41 0C 00")||Safe.reply("0105","41 06 80")||Safe.reply("04","OK")
    ||Safe.reply("ATSH7E0","OK")||Safe.reply(null,"OK"))throw new AssertionError("Response matching");
  for(String q:new String[]{"03","010E","0121"})if(Safe.permits(q))throw new AssertionError("No live decoder");
  for(long voltage:new long[]{-1,99,1101}){
   try{Safe.check("0100",1100,100,-1,voltage,true,false);throw new AssertionError("Invalid sample time");}
   catch(java.io.IOException expected){}
  }
  s.stop();
  System.out.println("Session guard checks passed");
 }
}
