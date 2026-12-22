package garage.lexcontrol.probe;
import android.app.*;
import android.bluetooth.BluetoothDevice;
import android.os.Build;
import android.widget.*;
import java.io.*;
import java.util.function.Consumer;

public final class Pilot extends Main {
 @Override int limit(){return Stationary.LIMIT;}
 @Override void header(){
  label("RX CONTROL   /   0.8.0   •   ТЕСТ",15,CYAN);
  label("Снимок двигателя",25,WHITE);
  label("RX 300 AWD  ·  1999  ·  Канада\n1MZ-FE   /   ISO 9141-2",16,CYAN);
  label("Однократное чтение • до 2 минут. Зажигание ON, двигатель заглушён. Доступны только заявленные PID 01–5F. Значения при заглушённом моторе не характеризуют его работу под нагрузкой.",15,WHITE);
 }
 @Override void confirm(BluetoothDevice device,String name){
  CheckBox consent=new CheckBox(this);
  consent.setText("Подтверждаю автомобиль, адаптер и условия проверки");
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Опрос ЭБУ • "+name)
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
  StringBuilder values=new StringBuilder();
  String last="",sent="";int n=0;
  for(String row:report.split("\n")){
   last=row;
   int i=row.indexOf(" • PID ");
   if(i>=0){values.append("\n").append(row.substring(i+3));n++;}
   if(row.contains(" • TX • "))sent=row.substring(row.lastIndexOf(" • ")+3);
  }
  return report.substring(0,report.indexOf('\n'))+"\n"+last+
   (sent.isEmpty()?"":"\nПоследний запрос • "+sent)+"\n\nПоказания • "+n+values+
   "\n\nПодробности и исходные ответы в TXT.";
 }
 @Override void beginRun(){
  history.beginReport("ЭБУ • тест на стоянке",Build.VERSION.SDK_INT,"RX Control 0.8.0",
    "1MZ-FE AWD • со слов владельца. ISO 9141-2 • Mode 01. Данные без нагрузки.");
 }
 @Override String runTest(InputStream in,OutputStream out,Probe.Guard guard,Consumer<String> log)throws IOException,InterruptedException{
  return Stationary.run(in,out,guard,log,()->Thread.sleep(1000));
 }
}
