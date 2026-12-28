import java.lang.reflect.*;
import java.util.*;
public class Check {
 public int gold=1200, other=1200;
 public int[] bag={1200,12};
 static Object call(Object x,String n,Class<?>[] sig,Object... args)throws Exception{Method m=x.getClass().getDeclaredMethod(n,sig);m.setAccessible(true);return m.invoke(x,args);}
 public static void main(String[] a)throws Exception{
  Check obj=new Check();
  Class<?> s=Class.forName("org.recompile.freej2me.ValueSearch");
  Class<?> slot=Class.forName("org.recompile.freej2me.ValueSearch$Slot");
  Constructor<?> sc=s.getDeclaredConstructor();sc.setAccessible(true);Object scan=sc.newInstance();
  Constructor<?> ct=slot.getDeclaredConstructor(Object.class,Field.class,int.class,Class.class);ct.setAccessible(true);
  Object g=ct.newInstance(obj,Check.class.getField("gold"),-1,int.class);
  Object o=ct.newInstance(obj,Check.class.getField("other"),-1,int.class);
  Object ar=ct.newInstance(obj.bag,null,0,int.class);
  Field f=s.getDeclaredField("matches");f.setAccessible(true);((List)f.get(scan)).addAll(Arrays.asList(g,o,ar));
  Field searched=s.getDeclaredField("searched");searched.setAccessible(true);searched.setBoolean(scan,true);
  obj.gold=1150;
  call(scan,"narrow",new Class[]{int.class},1150);
  int count=(Integer)call(scan,"size",new Class[]{});
  if(count!=1)throw new AssertionError("expected 1 match got "+count);
  Object result=call(scan,"get",new Class[]{int.class},0);
  Object success=call(result,"write",new Class[]{int.class},99999);
  if(!Boolean.TRUE.equals(success)||obj.gold!=99999||obj.other!=1200)throw new AssertionError("write failed");
  Object arOk=call(ar,"write",new Class[]{int.class},888);
  if(!Boolean.TRUE.equals(arOk)||obj.bag[0]!=888)throw new AssertionError("array write failed");
  System.out.println("PASS: three candidates -> one; gold 1150 -> "+obj.gold+"; other="+obj.other+"; array="+obj.bag[0]);
 }
}
