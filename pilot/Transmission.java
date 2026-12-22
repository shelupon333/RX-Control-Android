package garage.lexcontrol.probe;

import java.util.*;

// Reference: Lexus RM785E, U140F, DI-155/156. Market-specific codes are provisional.
final class Transmission {
 static final Map<String,String> guide=new LinkedHashMap<>();
 static {
  guide.put("P0710","Цепь датчика температуры жидкости ATF. Проверить разъём, жгут и датчик.");
  guide.put("P0711","Нетипичный сигнал температуры ATF. Сверить температуру после стоянки и при прогреве.");
  String[] ids={"P0750","P0755","P0765","P0770"};
  String[] electrical={"P0753","P0758","P0768","P0773"};
  String[] names={"Переключение A (SL1)","Переключение B (SL2)","Переключение D (S4)","Блокировка гидротрансформатора (DSL)"};
  for(int i=0;i<ids.length;i++){
   guide.put(ids[i],names[i]+". Проверить работу клапана и гидроблока. Код не локализует механическую причину.");
   guide.put(electrical[i],names[i]+". Электрическая неисправность. Проверить цепь, разъёмы и обмотку соленоида.");
  }
 }
 static final Map<String,String> related=new LinkedHashMap<>();
 static {
  related.put("P0500","Сигнал скорости автомобиля. Используется несколькими системами.");
  related.put("P1520","Сигнал выключателя стоп-сигналов");
  related.put("P1725","Цепь датчика оборотов входного вала NT");
  related.put("P1730","Цепь датчика скорости промежуточной шестерни NC");
  related.put("P1760","Цепь регулятора давления SLT");
  related.put("P1780","Выключатель положения P/N");
 }
 static String explain(String code){
  if(code.matches("P017[1245]"))return "Двигатель • "+code+" • "+(code.endsWith("1")||code.endsWith("4")?"бедная":"богатая")+" смесь • ряд "+(code.charAt(4)<'4'?1:2)+". Сравнить коррекции обоих рядов и стоп-кадр. Код не указывает конкретную деталь.";
  if(code.matches("P030[0-6]"))return "Двигатель • "+code+" • пропуски воспламенения • "+(code.endsWith("0")?"случайные или в нескольких цилиндрах":"цилиндр "+code.charAt(4));
  if(guide.containsKey(code))return "АКПП • "+code+" • "+guide.get(code);
  if(related.containsKey(code))return "Связанный сигнал • "+code+" • "+related.get(code)+". Сверить с руководством для своего рынка.";
  if(code.startsWith("P07")||code.startsWith("P08")||code.startsWith("P09"))
   return "Трансмиссия • "+code+" • точной расшифровки для этого RX нет.";
  return "Прочий код • "+code+" • связь с АКПП не установлена.";
 }
 static Set<String> parse(String reply,int expected)throws Probe.Stop{
  Set<String> result=new LinkedHashSet<>();
  String[] lines=reply.split("(?:\\r\\n|\\r|\\n)",-1);
  if(lines.length>43)throw new Probe.Stop("Слишком много кадров 43");
  boolean padded=false;
  for(String row:lines){
   if(!row.matches("[0-9A-Fa-f]{2}( +[0-9A-Fa-f]{2}){10}"))throw new Probe.Stop("Неверная длина или формат 43");
   String[] words=row.split(" +");
   int[] b=new int[11];int sum=0;
   for(int i=0;i<11;i++){b[i]=Integer.parseInt(words[i],16);if(i<10)sum+=b[i];}
   if((sum&255)!=b[10])throw new Probe.Stop("Контрольная сумма 43 не совпала");
   if(b[0]!=72||b[1]!=107||b[2]!=16||b[3]!=67)throw new Probe.Stop("Другой источник или тип ответа");
   if(padded)throw new Probe.Stop("Дополнительный кадр после заполнения");
   for(int j=4;j<=8;j+=2){
    int word=b[j]*256+b[j+1];
    if(word==0){padded=true;continue;}
    if(padded)throw new Probe.Stop("Некорректный порядок кодов");
    String code=Values.fmt("%c%04X","PCBU".charAt(word>>>14),word&16383);
    if(!result.add(code))throw new Probe.Stop("Повтор кода • ответ неоднозначен");
   }
  }
  if(result.size()>127||expected>=0&&result.size()!=expected)
   throw new Probe.Stop("Число кодов в 0101 и 03 различается. Результат не подтверждён");
  return result;
 }
}
