package garage.lexcontrol.probe;
import java.util.*;

final class Results {
 static final class Row {
  final String time,source,key,data;
  Row(String t,String s,String k,String d){time=t;source=s;key=k;data=d;}
 }
 final String title,end,meta;
 final List<Row> rows=new ArrayList<>();
 final Map<String,List<Row>> groups=new LinkedHashMap<>();
 Results(String report,boolean partial){
  String[] lines=report.split("\n");
  title=lines[0];
  meta=lines.length>=3?lines[1]+" · "+lines[2]:"";
  end=partial?"Промежуточный снимок • тест продолжался":lines[lines.length-1];
  for(String line:lines){
   String[] p=line.split(" • ",3);
   if(p.length<2)continue;
   boolean timed=p[0].matches("\\+[0-9]+ мс");
   String t=timed?p[0]:"—";
   String tag=timed?p[1]:p[0],value=timed?(p.length==3?p[2]:""):line.substring(tag.length()+3);
   if(tag.matches("PID [0-9A-F]{2}")){
    int i=value.lastIndexOf(" • ");
    String key=i<0?tag:tag+" · "+value.substring(0,i);
    if(value.startsWith("Check Engine")||value.startsWith("O₂")){key=tag;i=-1;}
    add(new Row(t,"ЭБУ",key,i<0?value:value.substring(i+3)));
   }else if(tag.equals("Питание по ELM")||tag.startsWith("Замер ")){
    add(new Row(t,"Адаптер","Напряжение",value));
   }else if(tag.equals("Событие")){
    add(new Row(t,"Событие","Обнаружено",value));
   }else if(tag.equals("Сводка")){
    add(new Row(t,"OBD-II","Коды и примечания",value));
   }else if(tag.startsWith("Версия со слов")||tag.startsWith("Заявленная версия")){
    add(new Row(t,"Адаптер","Заявленная версия",value));
   }
  }
 }
 void add(Row r){
  rows.add(r);groups.computeIfAbsent(r.source+" / "+r.key,k->new ArrayList<>()).add(r);
 }
 static String esc(String s){
  return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
 }
 static String cell(String s){return "<td>"+esc(s)+"</td>";}
 static String quoted(String s){
  if(s.matches("^[=+@-].*"))s="'"+s;
  return "\""+s.replace("\"","\"\"")+"\"";
 }
 private static final java.util.regex.Pattern NUMBER=java.util.regex.Pattern.compile("([+-]?[0-9]+(?:\\.[0-9]+)?) *(В|V|г/с|%|км/ч|об/мин|кПа|°C)");
 static String graph(List<Row> rows){
  double[] y=new double[rows.size()],t=new double[rows.size()];
  int min=0,max=0;
  for(int i=0;i<rows.size();i++){
   Row r=rows.get(i);
   java.util.regex.Matcher m=NUMBER.matcher(r.data);
   if(!m.matches()||!r.time.matches("\\+[0-9]+ мс"))return "";
   y[i]=Double.parseDouble(m.group(1));t[i]=Double.parseDouble(r.time.replaceAll("[^0-9]",""));
   if(y[i]<y[min])min=i;if(y[i]>y[max])max=i;
  }
  double dt=t[t.length-1]-t[0];
  if(dt<=0)return "";
  StringBuilder points=new StringBuilder();
  for(int i=0;i<t.length;i++){
   double x=6+308*(t[i]-t[0])/dt;
   double v=max==min?40:71-62*(y[i]-y[min])/(y[max]-y[min]);
   points.append(Values.fmt("%.1f,%.1f ",x,v));
  }
  return "<div>Мин. "+esc(rows.get(min).data)+" &nbsp; · &nbsp; Макс. "+esc(rows.get(max).data)
   +"</div><svg style='display:block;width:100%;max-width:560px;background:#142938;border-radius:8px;margin:10px 0' viewBox='0 0 320 80' role='img' aria-label='Изменение значения по времени'><path d='M6 9H314 M6 40H314 M6 71H314' stroke='#385367'/><polyline fill='none' stroke='#80e5d5' stroke-width='2' points='"+points+"'/></svg>";
 }
 String csv(){
  StringBuilder b=new StringBuilder("\ufeffСеанс;Время от начала (мс);Источник;Параметр;Данные;Число;Единица;Результат\r\n");
  for(Row r:rows){
   java.util.regex.Matcher m=NUMBER.matcher(r.data);
   String numeric=m.matches()?m.group(1).replace("+","").replace(".",",")+";"+quoted(m.group(2)):";";
   b.append(quoted(title)).append(';').append(r.time.replaceAll("[^0-9]","")).append(';')
   .append(quoted(r.source)).append(';').append(quoted(r.key)).append(';').append(quoted(r.data)).append(';').append(numeric).append(';').append(quoted(end)).append("\r\n");
  }
  if(rows.isEmpty())b.append(quoted(title)).append(";;;;Нет замеров;;;").append(quoted(end)).append("\r\n");
  return b.toString();
 }
 static long millis(Row r){
  try{return Long.parseLong(r.time.replaceAll("[^0-9]",""));}catch(NumberFormatException ignored){return -1;}
 }
 String html(){
  StringBuilder b=new StringBuilder("<!doctype html><html lang=ru><meta charset=utf-8><meta name=viewport content='width=device-width, initial-scale=1'><title>RX Control • Отчёт</title><style>"+
   "body{max-width:950px;margin:auto;padding:16px;background:#0a141e;color:#eef6fa;font:15px/1.45 system-ui}h1{font-size:24px}h2{font-size:18px;margin-top:24px}small,th{color:#83e5da}section{padding:14px;background:#152838;border-radius:12px}table{border-collapse:collapse;width:100%;font-size:14px}td,th{padding:9px 5px;text-align:left;border-bottom:1px solid #456;vertical-align:top;overflow-wrap:anywhere}tr:nth-child(even){background:#152838}td:first-child{width:20%}summary{cursor:pointer;padding:12px 0;color:#83e5da}@media print{body,th,small,summary{color:black}body,section,tr:nth-child(even){background:white}tr{break-inside:avoid}}</style><body>");
  b.append("<small>RX CONTROL &nbsp; / &nbsp; ВРЕМЯ UTC</small><h1>").append(esc(title)).append("</h1><p>").append(esc(meta))
    .append("</p><section>").append(esc(end)).append("</section>");
  if(rows.isEmpty())b.append("<p>Подтверждённых показаний нет.</p>");
  int shown=0;
  for(Row event:rows)if(event.source.equals("Событие")&&shown++<20){
   long at=millis(event);
   b.append("<h2>Событие • ").append(esc(event.time)).append("</h2><section>").append(esc(event.data))
    .append("</section><p>До 10 секунд до и после обнаружения в пределах записи. Время относительно метки. Данные опрашиваются по очереди.</p><details open><summary>Показания рядом с событием</summary><table><tr><th>мс</th><th>Параметр</th><th>Значение</th></tr>");
   for(Row r:rows)if((r.source.equals("ЭБУ")||r.key.equals("Напряжение"))&&Math.abs(millis(r)-at)<=10000){
    long dt=millis(r)-at;
    b.append("<tr>"+cell((dt>0?"+":"")+dt)+cell(r.key)+cell(r.data)+"</tr>");
   }
   b.append("</table></details>");
  }
  if(shown>20)b.append("<p>Показаны первые 20 событий. Полная хронология в CSV и TXT.</p>");
  b.append("<h2>Последние полученные данные</h2><table><tr><th>Источник</th><th>Параметр</th><th>Данные</th></tr>");
  for(List<Row> group:groups.values()){
   Row last=group.get(group.size()-1);
   if(last.source.equals("OBD-II")){
    for(Row r:group)b.append("<tr>"+cell(r.source)+cell(r.key)+cell(r.data)+"</tr>");
   }else b.append("<tr>"+cell(last.source)+cell(last.key)+cell(last.data)+"</tr>");
  }
  b.append("</table><h2>Изменения по времени</h2><p>Время от начала сеанса. Датчики опрашиваются по очереди. У каждого графика свой масштаб от минимума до максимума.</p>");
  for(Map.Entry<String,List<Row>> e:groups.entrySet()){
   List<Row> series=e.getValue();
   if(series.size()<2||series.get(0).source.equals("OBD-II"))continue;
   b.append("<details open><summary>").append(esc(e.getKey())).append(" · ").append(series.size()).append("</summary>").append(graph(series)).append("<table><tr><th>Время</th><th>Данные</th></tr>");
   for(Row r:series)b.append("<tr>"+cell(r.time)+cell(r.data)+"</tr>");
   b.append("</table></details>");
  }
  return b.append("</body></html>").toString();
 }
}
