package garage.lexcontrol.reader;
import java.util.*;
final class DiagnosticSession {
 private final VehicleProfile profile;
 private final Map<Integer,Long> masks=new HashMap<>();
 private boolean active;
 DiagnosticSession(VehicleProfile profile){this.profile=profile;}
 synchronized void start(){
  if(profile==null||!profile.approvedForLiveDiagnostics())throw new IllegalStateException("Profile not validated");
  masks.clear();active=true;
 }
 synchronized void stop(){active=false;masks.clear();}
 synchronized void acceptBitmap(int base,String raw){
  if(!active)throw new IllegalStateException("Session inactive");
  try{
   if(base!=0 && (base!=32&&base!=64 || !supported(base)))throw new IllegalArgumentException("Unadvertised bitmap");
   masks.put(base,PidDecoder.bitmap(raw,base));
  }catch(RuntimeException e){stop();throw e;}
 }
 synchronized boolean supported(int pid){
  if(!active||pid<1||pid>96)return false;
  int base=((pid-1)/32)*32;
  Long mask=masks.get(base);
  return mask!=null&&VehicleProfile.supportsPid(mask,base,pid);
 }
 synchronized double decode(int pid,String raw){
  if(!supported(pid))throw new IllegalStateException("PID not advertised");
  try{return PidDecoder.value(raw,pid);}catch(RuntimeException e){stop();throw e;}
 }
}
