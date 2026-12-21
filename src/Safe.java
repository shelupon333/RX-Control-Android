package garage.lexcontrol.reader;
import java.io.IOException;
import java.util.*;
final class Safe {
 static final long LIMIT=120000, GAP=1000, VOLT_AGE=15000;
 static final Set<String> ALLOWED=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("ATZ","ATE0","ATL0","ATH0","ATS1","ATTP3","ATDPN","ATRV","0100","0120","0140","010C","010D","0105","0104","010F","0110","0111","010E","0106","0107","0108","0109","010B","0142","0121","012F","03")));
 static boolean permits(String q){return ALLOWED.contains(q);}
 static boolean voltage(String raw){if(!raw.matches("[0-9]{1,2}(\\.[0-9]{1,2})?V"))return false;double v=Double.parseDouble(raw.substring(0,raw.length()-1));return v>=12&&v<=15.5;}
 static boolean reply(String q,String raw){
  if(raw==null||raw.isEmpty()||raw.length()>4096)return false;
  String u=raw.toUpperCase(Locale.ROOT);
  for(String bad:new String[]{"BUS ERROR","BUS INIT: ERROR","UNABLE TO CONNECT","STOPPED","BUFFER FULL","DATA ERROR","CAN ERROR","LV RESET","?"})if(u.contains(bad))return false;
  if(q.equals("ATZ"))return raw.matches("(?:ELM327|STN)[ -][A-Za-z0-9 ._-]{1,60}");
  if(q.equals("ATRV"))return voltage(raw);
  if(q.equals("ATDPN"))return protocol(raw);
  if(q.startsWith("AT"))return raw.equals("OK");
  return true;
 }
 static boolean protocol(String raw){return raw.equals("3");}
 static void check(String q,long now,long start,long last,long voltage,boolean selected,boolean confirmed)throws IOException{
  if(!permits(q)||now-start>=LIMIT||(last>=0&&now-last<GAP))throw new IOException("SAFE: команда или лимит заблокированы");
  if(!q.startsWith("AT")&&(!selected||now-voltage>=VOLT_AGE||voltage<0||(!confirmed&&!q.equals("0100"))))throw new IOException("SAFE: нет подтверждения протокола или напряжения");
 }
}
