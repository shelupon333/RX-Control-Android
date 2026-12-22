package garage.lexcontrol.probe;
import android.app.*;
import android.bluetooth.BluetoothDevice;
import android.os.Build;
import android.widget.*;
import java.io.*;
import java.util.function.Consumer;

public final class Pilot extends Main {
 @Override int limit(){return Stationary.LIMIT;}
 private RadioButton engine,box;
 private boolean transmission;
 @Override void header(){
  label("RX CONTROL   /   0.8.1   •   ТЕСТ",15,CYAN);
  label("RX 300 AWD  ·  1999  ·  Канада",19,WHITE);
  RadioGroup modes=new RadioGroup(this);
  modes.setOrientation(RadioGroup.HORIZONTAL);
  engine=new RadioButton(this);engine.setId(android.view.View.generateViewId());engine.setText("Двигатель");
  box=new RadioButton(this);box.setId(android.view.View.generateViewId());box.setText("Ошибки АКПП");
  modes.addView(engine);modes.addView(box);body.addView(modes);
  engine.setChecked(true);
  TextView info=label("Снимок двигателя • заявленные PID 01–5F.",15,CYAN);
  Button guide=button("Справочник АКПП • 16 кодов",this::showCodes);
  guide.setVisibility(android.view.View.GONE);
  modes.setOnCheckedChangeListener((group,id)->{
   boolean gearbox=id==box.getId();
   guide.setVisibility(gearbox?android.view.View.VISIBLE:android.view.View.GONE);
   info.setText(gearbox?"U140F • сохранённые коды через общий блок двигателя и АКПП. Доступны только ответы стандартного OBD-II. Сброс отключён.":"Снимок двигателя • заявленные PID 01–5F.");
   if(active==null&&status!=null){
    status.setText("Выберите адаптер для нового теста. Предыдущий отчёт доступен в истории.");
    save.setEnabled(false);
   }
  });
  label("Зажигание ON, двигатель заглушён. Один опрос до 2 минут.",15,WHITE);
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
  engine.setEnabled(false);box.setEnabled(false);
  super.start(d);
 }
 @Override void finishTest(Attempt a,String msg){
  super.finishTest(a,msg);
  if(active==null&&box!=null){box.setEnabled(true);engine.setEnabled(true);}
 }
 @Override void confirm(BluetoothDevice device,String name){
  CheckBox consent=new CheckBox(this);
  consent.setText("Подтверждаю автомобиль, адаптер и условия проверки");
  AlertDialog d=new AlertDialog.Builder(this).setTitle((box.isChecked()?"Коды АКПП • ":"Двигатель • ")+name)
    .setMessage("Только RX 300 AWD 1999, Канада, 1MZ-FE. Машина стоит, селектор P, стояночный тормоз включён. Зажигание ON, мотор выключен, зарядка отключена. Закройте ScanMaster. Не запускайте мотор во время опроса.\n\nПриложение не отключает питание адаптера. При сомнениях в его исправности отмените проверку.")
    .setView(consent).setNegativeButton("Отмена",null)
    .setPositiveButton("Читать ЭБУ",(dialog,w)->{if(consent.isChecked())start(device);}).create();
  d.show();
  Button launch=d.getButton(AlertDialog.BUTTON_POSITIVE);
  launch.setEnabled(false);
  consent.setOnCheckedChangeListener((v,checked)->launch.setEnabled(checked));
 }
 @Override String progress(String report){
  int i=report.length();
  for(int n=0;n<4&&i>0;n++)i=report.lastIndexOf('\n',i-1);
  return "Идёт проверка • не запускайте мотор\n"+report.substring(i+1);
 }
 @Override String summary(String report){
  if(!report.startsWith("ЭБУ"))return report;
  StringBuilder values=new StringBuilder(),codes=new StringBuilder();
  String last="",sent="";int n=0;
  for(String row:report.split("\n")){
   last=row;
   int mark=row.indexOf(" • Сводка • ");
   if(mark>=0)codes.append("\n\n").append(row.substring(mark+" • Сводка • ".length()));
   int i=row.indexOf(" • PID ");
   if(i>=0){values.append("\n").append(row.substring(i+3));n++;}
   if(row.contains(" • TX • "))sent=row.substring(row.lastIndexOf(" • ")+3);
  }
  return report.substring(0,report.indexOf('\n'))+"\n"+last+
   (sent.isEmpty()?"":"\nПоследний запрос • "+sent)+codes+"\n\nПоказания • "+n+values+
   "\n\nПодробности и исходные ответы в TXT.";
 }
 @Override void beginRun(){
  history.beginReport(transmission?"ЭБУ • АКПП • OBD-II":"ЭБУ • двигатель",Build.VERSION.SDK_INT,"RX Control 0.8.1",
    "1MZ-FE AWD • со слов владельца. ISO 9141-2 • "+(transmission?"Mode 01 и 03. Только сохранённые коды.":"Mode 01. Данные без нагрузки."));
 }
 @Override String runTest(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log)throws IOException,InterruptedException{
  return Stationary.run(in,out,guard,log,()->Thread.sleep(1000),transmission);
 }
}
