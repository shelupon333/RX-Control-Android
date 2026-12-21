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
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff0a131d);
  if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,i)->{
   android.graphics.Insets e=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
   v.setPadding(e.left,e.top,e.right,e.bottom);return i;
  });
  body=new LinearLayout(this);body.setOrientation(1);int p=dp(20);body.setPadding(p,p,p,p);
  scroll.addView(body);setContentView(scroll);
  label("RX CONTROL    /    0.7.1",15,CYAN);
  label("Проверка адаптера",26,WHITE);
  label("RX 300  ·  1999  ·  Канада\nПрофиль со слов владельца",15,CYAN);
  label("Bluetooth Classic  /  ELM327\nВерсия и три замера. Запросов к ЭБУ нет.\nЛимиты теста при выключенном моторе — 12,0–13,5 В, разброс менее 0,30 В.",16,WHITE);
  choose=button("Выбрать сопряжённый адаптер",this::devices);
  stop=button("СТОП",()->finishTest(active,"Остановлено вручную"));stop.setEnabled(false);
  status=label("Ожидание выбора",16,CYAN);
  status.setBackgroundColor(0xff152535);status.setPadding(p,p,p,p);
  save=button("Сохранить отчёт TXT",this::export);
  label("Закройте другие OBD-приложения. Выберите только свой адаптер. При уходе с экрана тест прекращается. Повторного подключения нет.",14,WHITE);
  label("Версия со слов адаптера не подтверждает подлинность. Остановка Bluetooth не отключает питание адаптера и не защищает от перенапряжения.",14,WHITE);
  if(state!=null){pending=state.getString("pending");status.setText(state.getString("status","Тест прерван"));}
 }
 void devices(){
  if(active!=null)return;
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
    .setItems(names.toArray(new String[0]),(dialog,i)->new AlertDialog.Builder(this)
     .setTitle(names.get(i)).setMessage("Машина стоит, двигатель и зарядное устройство выключены, выбран именно ELM327? Не запускайте мотор во время теста. Один тест до 12 секунд.")
     .setNegativeButton("Отмена",null).setPositiveButton("Начать тест",(d,w)->start(list.get(i))).show())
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
  final Probe.Guard guard=new Probe.Guard(this::close);
  final Runnable timeout=()->finishTest(this,"Время вышло. Тест остановлен.");
  Attempt(BluetoothDevice d){device=d;}
  void close(){BluetoothSocket s=socket;if(s!=null)try{s.close();}catch(Exception ignored){}}
  void note(String msg){ui.post(()->{if(active==this)status.append("\n"+msg);});}
  public void run(){
   String result="Не удалось подключиться по Bluetooth Classic (SPP).";
   try{
    socket=device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
    guard.arm(5000);
    socket.connect();
    guard.done();
    note("Bluetooth подключён");
    result="Ответ отсутствует или не распознан. Проверка прервана.";
    Probe.run(socket.getInputStream(),socket.getOutputStream(),guard,this::note,()->Thread.sleep(750));
    result="Три показания в пределах теста. Проверка окончена. Исправность адаптера не подтверждена.";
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
  status.setText(java.time.Instant.now()+"\nПодключение по SPP…");
  ui.postDelayed(active.timeout,12000);new Thread(active).start();
 }
 void finishTest(Attempt a,String msg){
  if(a==null||active!=a)return;
  a.guard.abort(msg);active=null;ui.removeCallbacks(a.timeout);a.close();
  status.append("\n"+msg);stop.setEnabled(false);save.setEnabled(true);choose.setEnabled(true);
 }
 @Override protected void onPause(){finishTest(active,"Экран закрыт. Тест прерван.");super.onPause();}
 @Override protected void onSaveInstanceState(Bundle b){
  b.putString("pending",pending);b.putString("status",status.getText().toString());super.onSaveInstanceState(b);
 }
 void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
 void export(){
  pending="RX Adapter Test 0.7.1 • Android API "+Build.VERSION.SDK_INT+"\nRX 300 / 1999 / Канада (со слов владельца)\nТолько адаптер • ЭБУ не опрашивался\n"+status.getText()+"\n";
  try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"RX-Adapter-"+System.currentTimeMillis()+".txt"),2);}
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
   }catch(Exception e){ui.post(()->toast("Ошибка записи TXT"));return;}
   ui.post(()->toast("Отчёт сохранён"));
  }).start();
 }
}
