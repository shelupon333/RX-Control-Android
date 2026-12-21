package garage.lexcontrol.reader;

import java.util.Locale;

final class Demo {
 enum Scene {
  IDLE("Холостой ход"), LOAD("Под нагрузкой"), LOST("Нет связи");
  final String title;
  Scene(String title) { this.title = title; }
  public String toString() { return title; }
 }

 enum Gauge {
  RPM(12,"Обороты двигателя","об/мин","0B 98","27 10",
      "Частота вращения коленвала. Сравните два режима работы двигателя."),
  TEMP(5,"Температура ОЖ","°C","80","82",
      "Температура охлаждающей жидкости. Для сравнения важна стадия прогрева."),
  POWER(66,"Напряжение ЭБУ","В","37 14","35 E8",
      "Питание по данным блока управления. Значение на клеммах аккумулятора может отличаться."),
  SHORT1(6,"STFT · ряд 1","%","7E","84",SHORT),
  LONG1(7,"LTFT · ряд 1","%","86","86",LONG),
  SHORT2(8,"STFT · ряд 2","%","81","7D",SHORT),
  LONG2(9,"LTFT · ряд 2","%","7C","7C",LONG);

  final int pid;
  final String title, unit, idle, load, info;
  Gauge(int pid,String title,String unit,String idle,String load,String info) {
   this.pid=pid; this.title=title; this.unit=unit;
   this.idle=idle; this.load=load; this.info=info;
  }
  String reading(Scene scene) {
   if(scene==Scene.LOST) return "Нет данных";
   String raw=String.format(Locale.ROOT,"41 %02X %s",pid,scene==Scene.IDLE?idle:load);
   double value=PidDecoder.value(raw,pid);
   String format=unit.equals("%")?"%+.1f":this==POWER?"%.1f":"%.0f";
   return String.format(Locale.forLanguageTag("ru"),format,value)+" "+unit;
  }
 }
 static final String SHORT="Краткосрочная коррекция смеси. Блок меняет подачу топлива прямо сейчас. Плюс означает добавление, минус — уменьшение. Сравнивайте оба ряда при одинаковой нагрузке.";
 static final String LONG="Долгосрочная коррекция смеси. Показывает накопленную поправку подачи топлива для этого режима. Смотрите вместе с STFT того же ряда. Одного значения для вывода о неисправности мало.";
}
