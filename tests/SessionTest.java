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
  s.stop();
  System.out.println("Session guard checks passed");
 }
}
