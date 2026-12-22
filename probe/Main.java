package garage.lexcontrol.probe;

import android.app.*;
import android.bluetooth.*;
import android.content.Intent;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.io.*;

public class Main extends Activity {
 static final String PERM="android.permission.BLUETOOTH_CONNECT";
 static final int CYAN=0xff87e3dc,WHITE=0xffe6edf7;
 final Handler ui=new Handler(Looper.getMainLooper());
 LinearLayout body;
 Button choose,stop,save;
 TextView status;
 String pending;
 Attempt active;
 History history;
 android.content.SharedPreferences prefs;
 Button archive,simulate;
 void persist(){
  prefs.edit().putString("runs",history.encode()).apply();
 }
 void record(String msg){
  history.add(msg);
  persist();
  status.setText(progress(history.current()));
 }
 AlertDialog.Builder addFormats(AlertDialog.Builder b,String snapshot){return b;}
 void showArchive(){
  if(active!=null)return;
  if(history.count()==0){toast("Сохранённых тестов пока нет");return;}
  new AlertDialog.Builder(this).setTitle("История • "+history.count()+" из 10")
   .setItems(history.titles(),(dialog,index)->{
    String snapshot=history.get(index);
    addFormats(new AlertDialog.Builder(this).setTitle("Отчёт").setMessage(snapshot),snapshot)
     .setPositiveButton("Сохранить TXT",(d,w)->exportReport(snapshot))
     .setNegativeButton("Закрыть",null).show();
   }).setNeutralButton("Очистить",(a,b)->new AlertDialog.Builder(this)
    .setTitle("Удалить историю тестов?").setMessage("Отдельно сохранённые TXT останутся.")
    .setPositiveButton("Удалить",(d,w)->{
     history.clear();persist();status.setText("История очищена");save.setEnabled(false);
    }).setNegativeButton("Отмена",null).show())
   .setNegativeButton("Закрыть",null).show();
 }
 String demo(Simulation s){return s.simulate(history::add);}
 void scenarios(){
  if(active!=null)return;
  Simulation[] choices=Simulation.values();
  String[] names=new String[choices.length];
  for(int i=0;i<names.length;i++)names[i]=choices[i].title;
  new AlertDialog.Builder(this).setTitle("Демо без Bluetooth")
   .setItems(names,(d,i)->{
    if(active!=null)return;
    history.begin("ДЕМО • "+names[i],Build.VERSION.SDK_INT);
    history.add("Имитатор • данные вымышлены, Bluetooth не используется.");
    String result=demo(choices[i]);
    history.finish(result);persist();
    status.setText(summary(history.get(0)));save.setEnabled(true);
   }).setNegativeButton("Отмена",null).show();
 }

 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 TextView label(String t,int size,int color){
  TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);
  v.setPadding(0,dp(8),0,dp(10));body.addView(v,-1,-2);return v;
 }
 Button button(String t,Runnable fn){
  Button b=new Button(this);b.setText(t);b.setAllCaps(false);
  b.setOnClickListener(v->fn.run());body.addView(b,-1,-2);return b;
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  prefs=getSharedPreferences("private_tests",MODE_PRIVATE);
  history=new History(prefs.getString("runs",""));persist();
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff0a131d);
  if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,i)->{
   android.graphics.Insets e=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
   v.setPadding(e.left,e.top,e.right,e.bottom);return i;
  });
  body=new LinearLayout(this);body.setOrientation(1);int p=dp(20);body.setPadding(p,p,p,p);
  scroll.addView(body);setContentView(scroll);
  header();
  choose=button("Выбрать сопряжённый адаптер",this::devices);
  stop=button("СТОП",()->finishTest(active,"Остановлено вручную"));stop.setEnabled(false);
  simulate=button("Проверить без адаптера  ·  6 сценариев",this::scenarios);
  archive=button("История проверок  ·  последние 10",this::showArchive);
  status=label(history.count()==0?"Ожидание выбора":summary(history.get(0)),16,CYAN);
  status.setBackgroundColor(0xff152535);status.setPadding(p,p,p,p);
  save=button("Сохранить отчёт TXT",this::export);save.setEnabled(history.count()>0);
  label("Закройте другие OBD-приложения. Выберите только свой адаптер. При уходе с экрана тест прекращается. Повторного подключения нет.",14,WHITE);
  label("Версия со слов адаптера не подтверждает подлинность. Остановка Bluetooth не отключает питание адаптера и не защищает от перенапряжения.",14,WHITE);
  if(state!=null)pending=state.getString("pending");
 }
 String progress(String report){return report;}
 String summary(String report){return report;}
 int limit(){return 12000;}
 void header(){
  label("RX CONTROL    /    0.7.2",15,CYAN);
  label("Проверка адаптера",26,WHITE);
  label("RX 300  ·  1999  ·  Канада\nПрофиль со слов владельца",15,CYAN);
  label("Bluetooth Classic  /  ELM327\nВерсия и три замера. Запросов к ЭБУ нет.\nЛимиты теста при выключенном моторе — 12,0–13,5 В, разброс менее 0,30 В.",16,WHITE);
 }
 void confirm(BluetoothDevice device,String name){
  new AlertDialog.Builder(this).setTitle(name).setMessage("Машина стоит, двигатель и зарядное устройство выключены, выбран именно адаптер ELM327? Не запускайте мотор во время теста. Один тест до 12 секунд.")
   .setNegativeButton("Отмена",null).setPositiveButton("Начать тест",(d,w)->start(device)).show();
 }
 void beginRun(){history.begin("АДАПТЕР • Bluetooth Classic",Build.VERSION.SDK_INT);}
 String runTest(InputStream in,OutputStream out,Probe.Guard guard,java.util.function.Consumer<String> log)throws IOException,InterruptedException{
  Probe.run(in,out,guard,log,()->Thread.sleep(750));
  return "Три показания в пределах теста. Проверка окончена. Исправность адаптера не подтверждена.";
 }
 void devices(){
  if(active!=null)return;
  save.setEnabled(true);
  if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(PERM)!=0){requestPermissions(new String[]{PERM},1);return;}
  try{
   BluetoothAdapter bt=getSystemService(BluetoothManager.class).getAdapter();
   if(bt==null||!bt.isEnabled()){status.setText("Включите Bluetooth в настройках телефона.");return;}
   List<BluetoothDevice> list=new ArrayList<>();
   List<String> names=new ArrayList<>();
   for(BluetoothDevice d:bt.getBondedDevices()){
    if(d.getType()==BluetoothDevice.DEVICE_TYPE_LE)continue;
    list.add(d);
    names.add((d.getName()==null?"Без имени":d.getName())+"  •  "+d.getAddress().substring(12));
   }
   if(list.isEmpty()){status.setText("Нет сопряжённых устройств Classic. Сначала выполните сопряжение в настройках Android. BLE и Wi-Fi не поддерживаются.");return;}
   new AlertDialog.Builder(this).setTitle("Выберите адаптер ELM327")
    .setItems(names.toArray(new String[0]),(dialog,i)->confirm(list.get(i),names.get(i)))
    .setNegativeButton("Отмена",null).show();
  }catch(RuntimeException e){status.setText("Не удалось получить список Bluetooth. Проверьте разрешения.");}
 }
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants){
  super.onRequestPermissionsResult(code,p,grants);
  if(code==1&&grants.length>0&&grants[0]==0)devices();
  else status.setText("Нет разрешения на подключение к устройствам поблизости.");
 }
 class Attempt implements Runnable {
  final BluetoothDevice device;
  volatile BluetoothSocket socket;
  final Probe.Guard guard=new Probe.Guard(this::close,limit());
  final Runnable timeout=()->finishTest(this,"Время вышло. Тест остановлен.");
  Attempt(BluetoothDevice d){device=d;}
  void close(){BluetoothSocket s=socket;if(s!=null)try{s.close();}catch(Exception ignored){}}
  final long started=SystemClock.elapsedRealtime();
  String timed(String msg){return "+"+(SystemClock.elapsedRealtime()-started)+" мс • "+msg;}
  void note(String msg){
   String event=timed(msg);
   ui.post(()->{if(active==this)record(event);});
  }
  public void run(){
   String result="Не удалось подключиться по Bluetooth Classic (SPP).";
   try{
    socket=device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
    guard.arm(5000);
    socket.connect();
    guard.done();
    note("Bluetooth подключён");
    result="Ответ отсутствует или не распознан. Проверка прервана.";
    result=runTest(socket.getInputStream(),socket.getOutputStream(),guard,this::note);
   }catch(Probe.Stop e){result="СТОП • "+e.getMessage()+". Проверьте адаптер и питание до повтора.";}
   catch(InterruptedException e){Thread.currentThread().interrupt();result="Тест прерван.";}
   catch(SecurityException denied){result="Нет доступа к Bluetooth.";}
   catch(IOException|RuntimeException failed){result+=" ("+failed.getClass().getSimpleName()+")";}
   finally{guard.close();close();}
   String end=guard.reason()==null?result:"СТОП • "+guard.reason();
   ui.post(()->finishTest(this,end));
  }
 }
 void start(BluetoothDevice d){
  if(active!=null||isFinishing()||isDestroyed())return;
  active=new Attempt(d);stop.setEnabled(true);save.setEnabled(false);choose.setEnabled(false);
  archive.setEnabled(false);simulate.setEnabled(false);
  beginRun();
  record("Подключение по SPP…");
  ui.postDelayed(active.timeout,limit());new Thread(active).start();
 }
 void finishTest(Attempt a,String msg){
  if(a==null||active!=a)return;
  a.guard.abort(msg);active=null;ui.removeCallbacks(a.timeout);a.close();
  history.finish(a.timed(msg));persist();status.setText(summary(history.get(0)));
  archive.setEnabled(true);simulate.setEnabled(true);stop.setEnabled(false);save.setEnabled(true);choose.setEnabled(true);
 }
 @Override protected void onPause(){finishTest(active,"Экран закрыт. Тест прерван.");super.onPause();}
 @Override protected void onSaveInstanceState(Bundle b){
  b.putString("pending",pending);super.onSaveInstanceState(b);
 }
 void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
 void export(){
  String text=status.getText().toString();
  if(history.count()>0&&text.equals(summary(history.get(0))))exportReport(history.get(0));
  else if(text.startsWith("ДЕМО")||text.startsWith("АДАПТЕР"))exportReport(text);
  else exportReport("RX Adapter Test "+History.VERSION+" • Android API "+Build.VERSION.SDK_INT+"\n"+text);
 }
 void exportReport(String text){
  saveAs(text+"\n","text/plain","txt");
 }
 void saveAs(String text,String mime,String extension){
  pending=text;
  try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType(mime).putExtra(Intent.EXTRA_TITLE,"RX-"+System.currentTimeMillis()+"."+extension),2);}
  catch(RuntimeException e){pending=null;toast("Нет приложения для сохранения файла");}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=2)return;
  String report=pending;pending=null;
  if(result!=RESULT_OK)return;
  if(report==null||data==null||data.getData()==null){toast("Повторите сохранение");return;}
  new Thread(()->{
   try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
    out.write(report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   }catch(Exception e){ui.post(()->toast("Ошибка записи файла"));return;}
   ui.post(()->toast("Отчёт сохранён"));
  }).start();
 }
}
