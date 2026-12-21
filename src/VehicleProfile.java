package garage.lexcontrol.reader;
import java.util.Locale;
final class VehicleProfile {
 enum Market { USA, CANADA, EUROPE, OTHER, UNKNOWN }
 enum Chassis { MCU10, MCU15, UNKNOWN }
 final int year;
 final Market market;
 final Chassis chassis;
 VehicleProfile(int year, Market market, Chassis chassis) {
  this.year=year; this.market=market; this.chassis=chassis;
 }
 boolean candidate() {
  return year>=1998 && year<=2003 && market!=null && market!=Market.UNKNOWN &&
   chassis!=null && chassis!=Chassis.UNKNOWN;
 }
 // No vehicle profile has passed physical validation yet.
 boolean approvedForLiveDiagnostics() { return false; }
 String label() {
  return "RX 300 / "+year+" / "+chassis+" / "+market;
 }
 static boolean validVin(String vin) {
  return vin!=null && vin.toUpperCase(Locale.ROOT).matches("[A-HJ-NPR-Z0-9]{17}");
 }
 static boolean supportsPid(long bitmap,int base,int pid) {
  int offset=pid-base;
  return offset>=1 && offset<=32 && (bitmap & (1L<<(32-offset)))!=0;
 }
}
