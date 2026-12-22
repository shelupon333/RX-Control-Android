package garage.lexcontrol.probe;
import android.app.*;
import android.bluetooth.BluetoothDevice;
import android.os.Build;
import android.widget.*;
import java.io.*;
import java.util.function.Consumer;

public final class Pilot extends Main {
 @Override String demo(Simulation s){return s.simulate(history::add,true);}
 @Override int limit(){return Stationary.LIMIT;}
 private RadioButton engine,box;
 private boolean transmission;
 private volatile Live runGroup;
 private RadioButton live;
 private Spinner group;
 private Live.Panel panel;
 private Stationary.Power meter=new Stationary.Power();
 private Button html,csv,guide,erase,mark;
 private volatile java.util.Set<String> approved;
 private BluetoothDevice checkedDevice;
 private String checkedReport;
 private long checkedAt;
 private long persistedAt;
 private int manual;
 private boolean eligible(){
  return active==null&&checkedDevice!=null&&checkedReport!=null&&history.count()>0&&checkedReport.equals(history.get(0))
   &&android.os.SystemClock.elapsedRealtime()-checkedAt<300000;
 }
 private void askErase(){
  if(!eligible()){toast("Сначала заново прочитайте ошибки и стоп-кадр");erase.setVisibility(8);return;}
  String list="";
  for(String line:checkedReport.split("\n"))if(line.contains(" • Список DTC • "))list=line.substring(line.lastIndexOf(" • ")+3);
  if(!list.matches("[PCBU][0-3][0-9A-F]{3}( [PCBU][0-3][0-9A-F]{3})*"))return;
  final java.util.Set<String> selected=new java.util.LinkedHashSet<>(java.util.Arrays.asList(list.split(" ")));
  final String reviewed=checkedReport;
  LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);
  CheckBox repaired=new CheckBox(this);
  repaired.setText("Ремонт выполнен, отчёт сохранён. Тот же RX и адаптер. Зажигание ON, мотор выключен, P, стояночный тормоз включён.");
  fields.addView(repaired);
  EditText word=new EditText(this);word.setSingleLine();word.setHint("Введите СТЕРЕТЬ");fields.addView(word);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Стереть все коды OBD-II?")
    .setMessage(list+"\nКоманда 04 удалит диагностические данные, включая стоп-кадр, и сбросит готовность мониторов. Выбрать один код или отменить отправку после передачи нельзя. Не запускайте мотор.")
    .setView(fields).setNegativeButton("Отмена",null).setPositiveButton("Стереть все",null).create();
  dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!eligible()||!reviewed.equals(checkedReport)||!box.isChecked()){dialog.dismiss();return;}
   if(!repaired.isChecked()||!word.getText().toString().trim().equals("СТЕРЕТЬ")){toast("Нужны отметка и слово СТЕРЕТЬ");return;}
   dialog.dismiss();
   BluetoothDevice target=checkedDevice;
   if(saving){toast("Дождитесь сохранения отчёта");return;}
   approved=selected;
   start(target);
  });
 }
 @Override protected void onPause(){
  super.onPause();
  checkedDevice=null;checkedReport=null;
  if(erase!=null)erase.setVisibility(8);
 }

 private int controls;
 private boolean saving;
 private final Runnable tick=new Runnable(){
  public void run(){
   if(active==null||panel==null)return;
   status.setText(meter.display()+panel.show(android.os.SystemClock.elapsedRealtime()-active.started));
   ui.postDelayed(this,500);
  }
 };
 @Override void record(String msg){
  meter.accept(msg);
  if(panel!=null)panel.accept(msg);
  if(panel==null){super.record(msg);return;}
  history.add(msg);
  long now=android.os.SystemClock.elapsedRealtime();
  if(now-persistedAt>=1000||msg.contains(" • Событие • ")){persist();persistedAt=now;}
  if(msg.contains(" • PID ")||msg.contains(" • Событие • "))status.setText(progress(history.current()));
 }
 @Override AlertDialog.Builder addFormats(AlertDialog.Builder b,String snapshot){
  return b.setNeutralButton("HTML / CSV",(d,i)->new AlertDialog.Builder(this)
    .setItems(new String[]{"Отчёт HTML","Таблица CSV"},(a,w)->report(snapshot,w==1,false)).show());
 }
 void capture(boolean table){
  if(active!=null)report(history.current(),table,true);
  else if(history.count()>0)report(history.get(0),table,false);
  else toast("Нет проверок для сохранения");
 }
 void report(String text,boolean table,boolean partial){
  if(saving){toast("Сохранение уже выполняется");return;}
  String ext=table?"csv":"html",mime=table?"text/csv":"text/html";
  if(Build.VERSION.SDK_INT<29){
   if(partial){toast("На Android 8–9 экспорт доступен после остановки. Запись ведётся в историю.");return;}
   Results result=new Results(text,false);
   saveAs(table?result.csv():result.html(),mime,ext);
   return;
  }
  saving=true;
  new Thread(()->{
   android.content.ContentResolver resolver=getContentResolver();
   android.net.Uri uri=null;
   String name="RX-"+(partial?"snapshot-":"report-")+System.currentTimeMillis()+"."+ext;
   try{
    Results result=new Results(text,partial);
    String content=table?result.csv():result.html();
    android.content.ContentValues attrs=new android.content.ContentValues();
    attrs.put("_display_name",name);attrs.put("mime_type",mime);
    attrs.put("relative_path",android.os.Environment.DIRECTORY_DOWNLOADS+"/RX-Control/");
    attrs.put("is_pending",1);
    uri=resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,attrs);
    if(uri==null)throw new IOException();
    try(OutputStream out=resolver.openOutputStream(uri,"w")){
     if(out==null)throw new IOException();
     out.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    attrs.clear();attrs.put("is_pending",0);
    if(resolver.update(uri,attrs,null,null)!=1)throw new IOException();
    ui.post(()->toast("Загрузки / RX-Control / "+name));
   }catch(Exception e){
    if(uri!=null)try{resolver.delete(uri,null,null);}catch(Exception ignored){}
    ui.post(()->toast("Ошибка сохранения. Повторите из истории после остановки."));
   }finally{ui.post(()->saving=false);}
  }).start();
 }

 @Override void header(){
  label("RX CONTROL   /   0.10.0   •   ТЕСТ",15,CYAN);
  label("RX 300 AWD  ·  1999  ·  Канада",19,WHITE);
  RadioGroup modes=new RadioGroup(this);

  engine=new RadioButton(this);engine.setId(android.view.View.generateViewId());engine.setText("Двигатель");
  box=new RadioButton(this);box.setId(android.view.View.generateViewId());box.setText("Ошибки двигателя и АКПП • стоп-кадр");
  live=new RadioButton(this);live.setId(android.view.View.generateViewId());live.setText("В реальном времени");
  modes.setOrientation(RadioGroup.VERTICAL);
  modes.addView(engine);modes.addView(box);modes.addView(live);body.addView(modes);
  group=new Spinner(this);
  group.setAdapter(new ArrayAdapter<Live>(this,android.R.layout.simple_spinner_dropdown_item,Live.values()));
  group.setMinimumHeight(dp(48));body.addView(group,-1,-2);group.setVisibility(android.view.View.GONE);
  engine.setChecked(true);
  TextView info=label("Снимок двигателя • при наличии кодов читается Mode 03.",15,CYAN);
  guide=button("Справочник АКПП • 16 кодов",this::showCodes);
  guide.setVisibility(android.view.View.GONE);
  modes.setOnCheckedChangeListener((buttons,id)->{
   group.setVisibility(id==live.getId()?android.view.View.VISIBLE:android.view.View.GONE);
   boolean gearbox=id==box.getId();
   if(erase!=null)erase.setVisibility(gearbox&&eligible()?0:8);
   guide.setVisibility(gearbox?android.view.View.VISIBLE:android.view.View.GONE);
   info.setText(id==live.getId()?"На улице, P, стояночный тормоз. Мотор уже работает на холостом ходу. Не ехать. Параметры обновляются по очереди. Для быстрой проверки выберите один ряд. События отмечаются при изменении MIL или числа кодов.":gearbox?"U140F • сохранённые коды через общий блок двигателя и АКПП. Доступны только ответы стандартного OBD-II. Стирание отдельно после ремонта.":"Снимок двигателя • при наличии кодов читается Mode 03.");
   if(active==null&&status!=null){
    status.setText("Выберите адаптер для нового теста. Предыдущий отчёт доступен в истории.");
    save.setEnabled(false);
   }
  });
  erase=button("После ремонта • стереть все коды OBD-II",this::askErase);
  erase.setTextColor(0xffffb785);erase.setVisibility(8);
  controls=body.getChildCount();
  mark=button("Отметить событие",()->{
   if(active!=null&&panel!=null&&manual<10){
    record(active.timed("Событие • Метка пользователя "+(++manual)));
    if(manual==10)mark.setEnabled(false);
   }
  });mark.setVisibility(8);
  html=button("Сохранить отчёт HTML",()->capture(false));
  csv=button("Сохранить таблицу CSV",()->capture(true));
  label("Во время теста сохраняется текущий срез, после — последний сеанс. До 2 минут.",14,WHITE);
 }
 void showCodes(){
  if(active!=null)return;
  java.util.List<String> entries=new java.util.ArrayList<>(Transmission.guide.keySet());
  entries.addAll(Transmission.related.keySet());
  String[] rows=new String[entries.size()];
  for(int i=0;i<rows.length;i++){
   String code=entries.get(i);
   String detail=Transmission.guide.get(code);
   if(detail==null)detail=Transmission.related.get(code);
   rows[i]=code+" • "+detail.split("\\.")[0];
  }
  new AlertDialog.Builder(this).setTitle("Справочник U140F")
    .setItems(rows,(dialog,i)->new AlertDialog.Builder(this).setTitle("Справка • не результат опроса")
      .setMessage(Transmission.explain(entries.get(i))+"\n\nИсточник • RM785E. Для Канады 1999 года сверить применимость. Один код не подтверждает поломку детали.")
      .setPositiveButton("Закрыть",null).show()).setNegativeButton("Назад",null).show();
 }
 @Override void start(BluetoothDevice d){
  if(active!=null||isFinishing()||isDestroyed())return;
  transmission=box.isChecked();
  runGroup=live.isChecked()?(Live)group.getSelectedItem():null;
  if(live.isChecked()&&runGroup==null){toast("Выберите группу");return;}
  checkedDevice=null;checkedReport=null;manual=0;mark.setEnabled(true);
  meter=new Stationary.Power();
  if(runGroup!=null)panel=new Live.Panel();
  live.setEnabled(false);group.setEnabled(false);
  engine.setEnabled(false);box.setEnabled(false);
  super.start(d);
  for(int i=0;i<controls;i++)body.getChildAt(i).setVisibility(android.view.View.GONE);
  ((ScrollView)body.getParent()).scrollTo(0,0);
  status.setKeepScreenOn(true);
  mark.setVisibility(panel==null?8:0);
  if(panel!=null)ui.post(tick);
  simulate.setVisibility(android.view.View.GONE);archive.setVisibility(android.view.View.GONE);
  choose.setVisibility(android.view.View.GONE);
  body.post(()->{if(active!=null)stop.requestRectangleOnScreen(new android.graphics.Rect(0,0,stop.getWidth(),stop.getHeight()));});
 }
 @Override void finishTest(Attempt a,String msg){
  boolean ending=a!=null&&a==active;
  if(ending&&approved!=null&&!msg.startsWith("Стирание подтверждено"))
   msg+=" • Результат не подтверждён. Прочитайте коды заново, без повторного стирания.";
  super.finishTest(a,msg);
  if(ending&&active==null&&box!=null){
   for(int i=0;i<controls;i++)body.getChildAt(i).setVisibility(android.view.View.VISIBLE);
   if(transmission&&approved==null&&msg.startsWith("Ответ 03 прочитан")&&history.get(0).contains(" • Список DTC • ")){
    checkedReport=history.get(0);checkedDevice=a.device;checkedAt=android.os.SystemClock.elapsedRealtime();
   }
   approved=null;erase.setVisibility(eligible()?0:8);mark.setVisibility(8);
   group.setVisibility(live.isChecked()?android.view.View.VISIBLE:android.view.View.GONE);
   guide.setVisibility(box.isChecked()?android.view.View.VISIBLE:android.view.View.GONE);
   ui.removeCallbacks(tick);panel=null;status.setKeepScreenOn(false);
   box.setEnabled(true);engine.setEnabled(true);live.setEnabled(true);group.setEnabled(true);
   simulate.setVisibility(android.view.View.VISIBLE);archive.setVisibility(android.view.View.VISIBLE);
   choose.setVisibility(android.view.View.VISIBLE);
  }
 }
 @Override void confirm(BluetoothDevice device,String name){
  CheckBox consent=new CheckBox(this);
  consent.setText("Подтверждаю автомобиль, адаптер и условия проверки");
  AlertDialog d=new AlertDialog.Builder(this).setTitle((live.isChecked()?"Монитор • ":box.isChecked()?"Коды OBD-II • ":"Двигатель • ")+name)
    .setMessage(live.isChecked()?"RX 300 AWD 1999, Канада, 1MZ-FE. Только на открытом воздухе, машина стоит, P и стояночный тормоз. Двигатель уже работает на холостом ходу. Закройте ScanMaster. Не начинайте движение. Лимиты теста 13,2–15,0 В включительно. Колебания внутри диапазона не прерывают опрос. Отмена при сомнениях в питании или адаптере.":"Только RX 300 AWD 1999, Канада, 1MZ-FE. Машина стоит, селектор P, стояночный тормоз включён. Зажигание ON, мотор выключен, зарядка отключена. Закройте ScanMaster. Не запускайте мотор во время опроса. Лимиты теста 12,0–15,0 В включительно. Колебания внутри диапазона не прерывают опрос.\n\nПриложение не отключает питание адаптера. При сомнениях в его исправности отмените проверку.")
    .setView(consent).setNegativeButton("Отмена",null)
    .setPositiveButton("Читать ЭБУ",(dialog,w)->{if(consent.isChecked())start(device);}).create();
  d.show();
  Button launch=d.getButton(AlertDialog.BUTTON_POSITIVE);
  launch.setEnabled(false);
  consent.setOnCheckedChangeListener((v,checked)->launch.setEnabled(checked));
 }
 @Override String progress(String report){
  if(panel!=null&&active!=null)return meter.display()+panel.show(android.os.SystemClock.elapsedRealtime()-active.started);
  int i=report.length();
  for(int n=0;n<4&&i>0;n++)i=report.lastIndexOf('\n',i-1);
  return meter.display()+"Идёт проверка • не запускайте мотор\n"+report.substring(i+1);
 }
 @Override String summary(String report){
  if(!report.startsWith("ЭБУ"))return report;
  java.util.Map<String,String> latest=new java.util.LinkedHashMap<>();
  StringBuilder values=new StringBuilder(),codes=new StringBuilder();
  String last="",sent="";int n=0;
  for(String row:report.split("\n")){
   last=row;
   if(row.contains(" • Событие • "))codes.append("\n").append(row);
   int mark=row.indexOf(" • Сводка • ");
   if(mark>=0)codes.append("\n\n").append(row.substring(mark+" • Сводка • ".length()));
   int i=row.indexOf(" • PID ");
   if(i>=0){latest.put(row.substring(i+3,i+9),row.substring(i+3));n++;}
   if(row.contains(" • TX • "))sent=row.substring(row.lastIndexOf(" • ")+3);
  }
  for(String entry:latest.values())values.append("\n").append(entry);
  return report.substring(0,report.indexOf('\n'))+"\n"+Stationary.Power.from(report).display()+last+
   (sent.isEmpty()?"":"\nПоследний запрос • "+sent)+codes+"\n\nПоследние значения • замеров "+n+values+
   "\n\nПодробности и исходные ответы в TXT.";
 }
 @Override void beginRun(){
  history.beginReport(approved!=null?"ЭБУ • Стирание OBD-II":runGroup!=null?"ЭБУ • монитор • "+runGroup:transmission?"ЭБУ • Коды и стоп-кадр • OBD-II":"ЭБУ • двигатель",Build.VERSION.SDK_INT,"RX Control 0.10.0",
    "1MZ-FE AWD • со слов владельца. ISO 9141-2 • "+(approved!=null?"После ремонта • 01, 03 и 04":runGroup!=null?"Mode 01 • холостой ход, стоянка.":transmission?"Mode 01, 03 и стоп-кадр 02 при сохранённых кодах.":"Mode 01, при наличии ошибок также 03. Двигатель выключен."));
 }
 @Override String runTest(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log)throws IOException,InterruptedException{
  java.util.Set<String> allowed=approved;
  if(allowed!=null)return Stationary.clearAfterRepair(in,out,guard,log,()->Thread.sleep(1000),allowed);
  Live selected=runGroup;
  if(selected!=null)return Stationary.monitor(in,out,guard,log,()->Thread.sleep(1000),selected,()->Thread.sleep(60));
  return Stationary.run(in,out,guard,log,()->Thread.sleep(1000),transmission);
 }
}
