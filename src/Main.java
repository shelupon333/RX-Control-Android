package garage.lexcontrol.reader;
import android.app.*;
import android.content.Intent;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;
public class Main extends Activity {
 final int BG=0xff0b1017, CARD=0xff17212d, FG=0xffe6f1fa, MUTED=0xffa4b7c8, ACCENT=0xff80dce9;
 static Journal journal;
 private static synchronized void setup(java.io.File dir){
  if(journal!=null)return;
  Journal log=new Journal(dir);
  journal=log;
  Thread.UncaughtExceptionHandler original=Thread.getDefaultUncaughtExceptionHandler();
  if(original!=null)Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
   try{log.crash(error);}finally{original.uncaughtException(thread,error);}
  });
 }
 void action(String name,Runnable task){
  Button button=new Button(this);button.setAllCaps(false);button.setText(name);
  button.setOnClickListener(v->task.run());add(button);
 }
 void message(String title,String body){
  new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("Закрыть",null).show();
 }
 void lookup(String raw){
  String code=Guide.normalize(raw);
  journal.record("ВВОД • поиск DTC "+(code.isEmpty()?"неверный формат":code+(Guide.codes.containsKey(code)?" найден":" нет в базе")));
  message("Справочник ошибок",Guide.explain(code));
 }
 void input(boolean dtc){
  EditText field=new EditText(this);
  field.setHint(dtc?"P0171":"41 0C 0B 98");
  field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
  AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(dtc?"Код ошибки":"Ответ сканера")
    .setMessage(dtc?"Введите один код. Приложение не опрашивает автомобиль.":"Вставьте одну строку без заголовка. Поддерживаются десять параметров панели. Пример 41 0C 0B 98.")
    .setView(field).setNegativeButton("Отмена",null).setPositiveButton("Разобрать",(d,w)->{
     String text=field.getText().toString();
     if(dtc){lookup(text);return;}
     try{
      String result=Guide.frame(text);
      journal.record("ВВОД • "+text.trim()+" → "+result);
      message("Введено вручную",result);
     }catch(IllegalArgumentException ex){
      journal.record("ВВОД • ответ отклонён, длина "+text.length());
      message("Ответ не распознан","Проверьте PID и количество байтов. Нужна одна строка, например 41 05 80.");
     }
    });
  if(dtc)dialog.setNeutralButton("Все коды",(d,w)->{
   String[] codes=Guide.codes.keySet().toArray(new String[0]);
   String[] titles=new String[codes.length];
   for(int i=0;i<codes.length;i++)titles[i]=codes[i]+" · "+Guide.codes.get(codes[i]).split("\n")[0];
   new AlertDialog.Builder(this).setTitle("RX 300  /  1MZ-FE").setItems(titles,(a,i)->lookup(codes[i])).show();
  });
  dialog.show();
 }
 void logs(){
  new AlertDialog.Builder(this).setTitle("Журнал приложения")
   .setMessage("Последние 100 событий хранятся на телефоне. В отчёт входят версия Android, выбранный профиль, действия, разобранные данные и сведения о сбоях. Перед отправкой просмотрите текст.")
   .setPositiveButton("Просмотр",(d,w)->new AlertDialog.Builder(this).setTitle("Отчёт")
     .setMessage(journal.report()).setPositiveButton("Сохранить TXT",(a,b)->export(false))
     .setNeutralButton("Поделиться",(a,b)->export(true)).setNegativeButton("Назад",null).show())
   .setNeutralButton("Очистить",(d,w)->new AlertDialog.Builder(this).setTitle("Очистить историю на телефоне?")
    .setMessage("Сохранённые отдельно файлы останутся.").setNegativeButton("Отмена",null)
    .setPositiveButton("Очистить",(a,b)->message("Журнал",journal.clear()?"История очищена":"Ошибка записи")).show())
   .setNegativeButton("Закрыть",null).show();
 }
 void export(boolean share){
  try{
   if(share){
    Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,journal.report());
    startActivity(Intent.createChooser(send,"Поделиться журналом"));
   }else{
    Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
     .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"RX-Control-"+System.currentTimeMillis()+".txt");
    startActivityForResult(create,51);
   }
  }catch(RuntimeException e){journal.record("Ошибка выбора приложения "+e.getClass().getSimpleName());message("Не удалось открыть меню","Попробуйте другой способ экспорта.");}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=51||result!=RESULT_OK)return;
  if(data==null||data.getData()==null){message("Файл не выбран","Повторите сохранение.");return;}
  final String report=journal.report();
  new Thread(()->{
   try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
    if(out==null)throw new java.io.IOException();
    out.write(report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   }catch(Exception e){
    journal.record("Ошибка экспорта "+e.getClass().getSimpleName());
    runOnUiThread(()->Toast.makeText(this,"Ошибка записи. Выберите другую папку.",Toast.LENGTH_LONG).show());return;
   }
   journal.record("TXT сохранён");
   runOnUiThread(()->Toast.makeText(this,"Журнал сохранён",Toast.LENGTH_SHORT).show());
  }).start();
 }
 LinearLayout root;
 Spinner year,market,chassis;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 void panel(View v,int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));v.setBackground(d);}
 void add(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);root.addView(v,p);}
 Spinner select(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setMinimumHeight(dp(48));return s;}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  setup(getFilesDir());
  journal.record("Запуск 0.5.0 • Android API "+android.os.Build.VERSION.SDK_INT+" • "+getResources().getDisplayMetrics().widthPixels+"×"+getResources().getDisplayMetrics().heightPixels);
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);show();}
 void show(){
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
  if(android.os.Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets edges=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
   v.setPadding(edges.left,edges.top,edges.right,edges.bottom);
   return insets;
  });scroll.setBackgroundColor(BG);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(20),dp(20),dp(20));scroll.addView(root);setContentView(scroll);
  TextView title=label("RX CONTROL",30,ACCENT);title.setTypeface(null,Typeface.BOLD);add(title);
  add(label("LEXUS RX 300   /   XU10     •     0.5.0",14,MUTED));
  add(label("ДЕМО • Автомобиль не подключён",16,ACCENT));
  add(label("Инструменты без подключения",18,FG));
  action("Расшифровать код  ·  "+Guide.codes.size()+" в базе",()->input(true));
  action("Разобрать ответ сканера",()->input(false));
  action("Журнал  ·  сохранить или отправить",this::logs);
  add(label("Профиль автомобиля (со слов владельца)",18,FG));
  year=select(new String[]{"Год не выбран","1998","1999","2000","2001","2002","2003"});add(year);
  market=select(new String[]{"Рынок не выбран","США","Канада","Европа","Другой"});add(market);
  chassis=select(new String[]{"Кузов не выбран","MCU10","MCU15"});add(chassis);
  Button check=new Button(this);check.setText("Проверить профиль");add(check);
  check.setOnClickListener(v->{
   int y=year.getSelectedItemPosition(),m=market.getSelectedItemPosition(),c=chassis.getSelectedItemPosition();
   VehicleProfile p=new VehicleProfile(y==0?0:1997+y,VehicleProfile.Market.values()[m==0?4:m-1],VehicleProfile.Chassis.values()[c==0?2:c-1]);
   journal.record("ВВОД • профиль "+p.label()+" • подключение заблокировано");
   new AlertDialog.Builder(this).setTitle("Совместимость").setMessage(p.candidate()?p.label()+"\nПрофиль не прошёл физические испытания. Реальное подключение заблокировано.":"Укажите год, рынок и кузов.").setPositiveButton("OK",null).show();
  });
  add(label("Сценарий демо",18,FG));
  Spinner scenes=new Spinner(this);
  scenes.setAdapter(new ArrayAdapter<Demo.Scene>(this,android.R.layout.simple_spinner_dropdown_item,Demo.Scene.values()));
  scenes.setMinimumHeight(dp(48));add(scenes);
  TextView summary=label("",15,ACCENT);add(summary);
  LinearLayout list=new LinearLayout(this);list.setOrientation(1);add(list);
  scenes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(AdapterView<?> parent){render(list,summary,Demo.Scene.LOST);}
   public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){
    render(list,summary,(Demo.Scene)parent.getItemAtPosition(pos));
   }
  });
  add(label("Данные смоделированы. Связь с автомобилем отключена.",14,MUTED));
  Button stop=new Button(this);stop.setText("Закрыть демо");stop.setOnClickListener(v->finish());add(stop);
 }
 void render(LinearLayout list,TextView summary,Demo.Scene scene){
  list.removeAllViews();
  StringBuilder snapshot=new StringBuilder("ДЕМО • "+scene.title);
  if(scene!=Demo.Scene.LOST)for(Demo.Gauge g:Demo.Gauge.values())snapshot.append(" | ").append(g.title).append(" ").append(g.reading(scene));
  journal.record(snapshot.toString());
  boolean lost=scene==Demo.Scene.LOST;
  summary.setTextColor(lost?0xffffc477:ACCENT);
  summary.setText(lost?"ДЕМО  •  Связь потеряна. Прошлые значения скрыты.":"ДЕМО  •  Нажмите на параметр для пояснения");
  for(Demo.Gauge gauge:Demo.Gauge.values()){
   if(gauge==Demo.Gauge.SHORT1)list.addView(label("Коррекции смеси",18,FG));
   LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(16),dp(12),dp(16),dp(12));panel(box,CARD);
   box.addView(label(gauge.title,15,MUTED));
   box.addView(label(gauge.reading(scene),lost?20:28,lost?MUTED:FG));
   box.addView(label("ДЕМО  •  "+scene.title,12,ACCENT));
   box.setOnClickListener(v->{journal.record("ДЕМО • открыто "+gauge.title+" / "+scene.title);new AlertDialog.Builder(this).setTitle(gauge.title)
    .setMessage("ДЕМО  /  "+scene.title+"\n"+gauge.reading(scene)+"\n\n"+gauge.info+(gauge.pid>=6&&gauge.pid<=9?"\n\nРяд 1 включает цилиндр №1. Ряд 2 — противоположная группа цилиндров.":""))
    .setPositiveButton("Закрыть",null).show();});
   LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(12);list.addView(box,params);
  }
 }
}
