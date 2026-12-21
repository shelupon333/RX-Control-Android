package garage.lexcontrol.reader;
import android.app.*;
import android.os.Bundle;
import android.graphics.Color;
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
 Spinner select(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);return s;}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);show();}
 void show(){
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(20),dp(20),dp(20));scroll.addView(root);setContentView(scroll);
  TextView title=label("RX CONTROL",30,ACCENT);title.setTypeface(null,Typeface.BOLD);add(title);
  add(label("XU10  /  CLUB BETA",14,MUTED));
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
  card("Обороты двигателя","742 об/мин","Частота вращения коленвала. Оценивать на прогретом двигателе с учётом нагрузки.");
  card("Температура ОЖ","88 °C","Температура охлаждающей жидкости. Оценка зависит от прогрева и условий работы.");
  card("Напряжение ЭБУ","14,1 В","Напряжение питания по данным ЭБУ, не обязательно равно измерению на клеммах АКБ.");
  card("LTFT Bank 1","+4,7 %","Долговременная коррекция смеси. Положительное значение означает добавление топлива. Проверять совместно с STFT и режимом работы.");
  add(label("Все показания выше синтетические. Диагностические команды не отправляются.",14,MUTED));
  Button stop=new Button(this);stop.setText("Закрыть демо");stop.setOnClickListener(v->finish());add(stop);
 }
 void card(String name,String value,String explanation){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(16),dp(12),dp(16),dp(12));panel(box,CARD);
  box.addView(label(name,15,MUTED));box.addView(label(value,28,FG));box.addView(label("ДЕМО • Подробнее",12,ACCENT));
  box.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(name).setMessage(explanation+"\n\nДемонстрационное значение.").setPositiveButton("Закрыть",null).show());add(box);
 }
}
