package garage.lexcontrol.reader;
import android.app.*;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;
public class Main extends Activity {
 final int BG=0xff0b1017, CARD=0xff17212d, FG=0xffe6f1fa, MUTED=0xffa4b7c8, ACCENT=0xff80dce9;
 LinearLayout root;
 Spinner year,market,chassis;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 void panel(View v,int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));v.setBackground(d);}
 void add(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);root.addView(v,p);}
 Spinner select(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setMinimumHeight(dp(48));return s;}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);show();}
 void show(){
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
  if(android.os.Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets edges=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
   v.setPadding(edges.left,edges.top,edges.right,edges.bottom);
   return insets;
  });scroll.setBackgroundColor(BG);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(20),dp(20),dp(20));scroll.addView(root);setContentView(scroll);
  TextView title=label("RX CONTROL",30,ACCENT);title.setTypeface(null,Typeface.BOLD);add(title);
  add(label("LEXUS RX 300   /   XU10     •     0.4.0",14,MUTED));
  add(label("ДЕМО • Автомобиль не подключён",16,ACCENT));
  add(label("Профиль автомобиля (со слов владельца)",18,FG));
  year=select(new String[]{"Год не выбран","1998","1999","2000","2001","2002","2003"});add(year);
  market=select(new String[]{"Рынок не выбран","США","Канада","Европа","Другой"});add(market);
  chassis=select(new String[]{"Кузов не выбран","MCU10","MCU15"});add(chassis);
  Button check=new Button(this);check.setText("Проверить профиль");add(check);
  check.setOnClickListener(v->{
   int y=year.getSelectedItemPosition(),m=market.getSelectedItemPosition(),c=chassis.getSelectedItemPosition();
   VehicleProfile p=new VehicleProfile(y==0?0:1997+y,VehicleProfile.Market.values()[m==0?4:m-1],VehicleProfile.Chassis.values()[c==0?2:c-1]);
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
  boolean lost=scene==Demo.Scene.LOST;
  summary.setTextColor(lost?0xffffc477:ACCENT);
  summary.setText(lost?"ДЕМО  •  Связь потеряна. Прошлые значения скрыты.":"ДЕМО  •  Нажмите на параметр для пояснения");
  for(Demo.Gauge gauge:Demo.Gauge.values()){
   if(gauge==Demo.Gauge.SHORT1)list.addView(label("Коррекции смеси",18,FG));
   LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(16),dp(12),dp(16),dp(12));panel(box,CARD);
   box.addView(label(gauge.title,15,MUTED));
   box.addView(label(gauge.reading(scene),lost?20:28,lost?MUTED:FG));
   box.addView(label("ДЕМО  •  "+scene.title,12,ACCENT));
   box.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(gauge.title)
    .setMessage("ДЕМО  /  "+scene.title+"\n"+gauge.reading(scene)+"\n\n"+gauge.info)
    .setPositiveButton("Закрыть",null).show());
   LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(12);list.addView(box,params);
  }
 }
}
