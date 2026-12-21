package garage.lexcontrol.probe;
public class HistoryTest {
 static void require(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  History h=new History("");
  require(h.count()==0);
  String[] outcomes={"три замера","ниже","выше","0,30","Канал закрыт","Неоднозначный"};
  int[] samples={3,1,2,2,1,0};
  for(Simulation s:Simulation.values()){
   h.begin("ДЕМО • "+s.title,35);
   String result=s.simulate(h::add);
   require(result.startsWith("ДЕМО")&&result.contains(outcomes[s.ordinal()]));
   h.finish(result);
   String report=h.get(0);
   require(report.split("Замер ",-1).length-1==samples[s.ordinal()]);
   require(h.titles()[0].startsWith("ДЕМО"));
   System.out.println(s.title+" -> "+result);
  }
  h.begin("АДАПТЕР",31);
  h.add("+202 мс • Замер 1 / 3  •  12.6V");
  History restored=new History(h.encode());
  require(restored.count()==7&&restored.get(0).contains("ПРЕРВАНО")&&restored.get(0).contains("12.6V"));
  require(new History(restored.encode()).count()==7);
  for(int i=0;i<15;i++){
   restored.begin("Тест "+i,31);
   restored.finish("Завершён");
  }
  History limited=new History(restored.encode());
  require(limited.count()==10&&limited.get(9).startsWith("Тест 5 ")&&limited.get(0).startsWith("Тест 14 "));
  limited.clear();
  require(new History(limited.encode()).count()==0);
  System.out.println("History and simulator checks passed");
 }
}
