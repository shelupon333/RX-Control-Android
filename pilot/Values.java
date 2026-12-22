package garage.lexcontrol.probe;
import java.util.Locale;

final class Values {
 static int width(int p){
  if(p<0||p>=96)throw new IllegalArgumentException();
  if(p%32==0||p==1||p==65||p==79||p==80||(p>=36&&p<=43)||(p>=52&&p<=59))return 4;
  if(p==2||p==3||p==12||p==16||(p>=20&&p<=27)||p==31||(p>=33&&p<=35)
      ||p==49||p==50||(p>=60&&p<=63)||(p>=66&&p<=68)||p==77||p==78
      ||(p>=83&&p<=89)||p==93||p==94)return 2;
  return 1;
 }
 static String fmt(String f,Object... args){return String.format(Locale.ROOT,f,args);}
 static String pct(String name,int a){return name+fmt(" • %.1f %%",100.0*a/255);}
 static String trim(int a){return fmt("%+.1f %%",(a-128)*100.0/128);}
 static String describe(int p,long v){
  int a=(int)(v>>>(8*(width(p)-1))),b=(int)v&255;
  if(p>=6&&p<=9)return (p%2==0?"STFT":"LTFT")+" • ряд "+(p<8?1:2)+" • "+trim(a);
  if(p>=20&&p<=27)return fmt("O₂ №%d • %.3f В",p-19,a/200.0)+(b==255?"":" • STFT "+trim(b));
  if((p>=36&&p<=43)||(p>=52&&p<=59)){
   int cd=(int)v&65535;
   return fmt("O₂ №%d • λ %.4f • ",p-(p<52?35:51),(v>>>16)/32768.0)
     +(p<52?fmt("%.3f В",cd/8192.0):fmt("%.3f мА",cd/256.0-128));
  }
  if(p>=60&&p<=63)return fmt("Катализатор • ряд %d датчик %d • %.1f °C",1+p%2,1+(p-60)/2,v/10.0-40);
  if(p>=71&&p<=75)return pct(new String[]{"Дроссель B","Дроссель C","Педаль D","Педаль E","Педаль F"}[p-71],a);
  if(p>=85&&p<=88)return (p%2==1?"STFT":"LTFT")+" вторичная • ряды "+(p<=86?"1 / 3":"2 / 4")+" • "+trim(a)+" / "+trim(b);
  switch(p){
   case 1:return "Check Engine • "+((a&128)==0?"выкл":"вкл")+" • кодов "+(a&127);
   case 2:return v==0?"Стоп-кадр • код не указан":fmt("Код стоп-кадра • %c%04X","PCBU".charAt(a>>>6),v&16383);
   case 3:return "Топливные системы • "+fuel(a)+" / "+fuel(b);
   case 4:return pct("Расчётная нагрузка",a);
   case 5:return "ОЖ • "+(a-40)+" °C";
   case 10:return "Давление топлива • "+a*3+" кПа";
   case 11:return "Впуск, абсолютное давление • "+a+" кПа";
   case 12:return fmt("Обороты • %.2f об/мин",v/4.0);
   case 13:return "Скорость • "+a+" км/ч";
   case 14:return "Угол зажигания • "+(a/2.0-64)+"°";
   case 15:return "Воздух на впуске • "+(a-40)+" °C";
   case 16:return fmt("MAF • %.2f г/с",v/100.0);
   case 17:return pct("Дроссель",a);
   case 18:return fmt("Вторичный воздух • статус %02X",a);
   case 19:case 29:return fmt("Расположение O₂ • маска %02X",a);
   case 28:return fmt("Стандарт OBD • код %02X",a);
   case 30:return "Запрос мощности PTO • "+((a&1)==0?"выкл":"вкл");
   case 31:return "После запуска • "+v+" с";
   case 33:return "Пробег с Check Engine • "+v+" км";
   case 34:return fmt("Давление рампы относительно впуска • %.2f кПа",v*0.079);
   case 35:return "Давление рампы • "+v*10+" кПа";
   case 44:return pct("Запрос EGR",a);
   case 45:return "Отклонение EGR • "+trim(a);
   case 46:return pct("Запрос продувки EVAP",a);
   case 47:return pct("Уровень топлива",a);
   case 48:return "Прогревов после сброса • "+a;
   case 49:return "После сброса • "+v+" км";
   case 50:return "Давление паров EVAP • "+((short)v/4.0)+" Па";
   case 51:return "Атмосферное давление • "+a+" кПа";
   case 65:return fmt("Мониторы текущего цикла • %08X",v);
   case 66:return fmt("Напряжение ЭБУ • %.3f В",v/1000.0);
   case 67:return pct("Абсолютная нагрузка",(int)v);
   case 68:return fmt("Заданная λ • %.4f",v/32768.0);
   case 69:return pct("Относительное положение дросселя",a);
   case 70:return "Наружный воздух • "+(a-40)+" °C";
   case 76:return pct("Задание дросселя",a);
   case 77:return "Время с Check Engine • "+v+" мин";
   case 78:return "Время после сброса • "+v+" мин";
   case 79:return fmt("Пределы измерений • %08X",v);
   case 80:return "Предел MAF • "+a*10+" г/с";
   case 81:return fmt("Тип топлива • код %02X",a);
   case 82:return pct("Этанол",a);
   case 83:return "Абсолютное давление EVAP • "+v/200.0+" кПа";
   case 84:return "Давление EVAP • "+(v-32767)+" Па";
   case 89:return "Давление рампы абсолютное • "+v*10+" кПа";
   case 90:return pct("Относительное положение педали",a);
   case 91:return pct("Остаточный ресурс гибридной батареи",a);
   case 92:return "Масло двигателя • "+(a-40)+" °C";
   case 93:return fmt("Угол впрыска • %.2f°",v/128.0-210);
   case 94:return fmt("Расход • %.2f л/ч",v/20.0);
   case 95:return fmt("Экологический стандарт • %02X",a);
   default:throw new IllegalArgumentException();
  }
 }
 static String fuel(int x){
  switch(x){
   case 0:return "нет данных";
   case 1:return "открытый контур, прогрев";
   case 2:return "замкнутый контур";
   case 4:return "открытый контур, нагрузка или отсечка";
   case 8:return "открытый контур, сбой";
   case 16:return "замкнутый контур, сбой датчика";
   default:return fmt("код %02X",x);
  }
 }
}
