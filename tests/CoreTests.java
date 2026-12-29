import com.zakponeck.tulibroflow.*;
import java.lang.reflect.*; import java.nio.charset.StandardCharsets; import java.io.*; import java.util.zip.*;
public class CoreTests{
 static int n=0;
 static void eq(Object a,Object b,String m){n++; if(!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(m+": <"+a+"> != <"+b+">");}
 static Object call(String cls,String meth,Class<?>[] sig,Object...args)throws Exception{
   Class<?> c=Class.forName("com.zakponeck.tulibroflow."+cls); Method m=c.getDeclaredMethod(meth,sig); m.setAccessible(true); return m.invoke(null,args);}
 public static void main(String[] a)throws Exception{
  eq(call("HtmlEntities","decode",new Class[]{String.class},"&amp;lt;"),"&lt;","amp-lt no se doble-decodifica");
  eq(call("HtmlEntities","decode",new Class[]{String.class},"&#128512;"),"\uD83D\uDE00","emoji decimal");
  eq(call("HtmlEntities","decode",new Class[]{String.class},"&#x1F600;"),"\uD83D\uDE00","emoji hex");
  eq(call("HtmlEntities","decode",new Class[]{String.class},"caf&eacute; &amp; t&eacute;"),"café & té","nombradas");
  eq(call("HtmlEntities","decode",new Class[]{String.class},"&inventada;"),"&inventada;","desconocida intacta");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"https://ejemplo.com/dav"),true,"https ok");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://ejemplo.com/dav"),false,"http público bloqueado");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://192.168.1.5/dav"),true,"http local ok");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://172.20.0.2/dav"),true,"172 privado");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://172.32.0.2/dav"),false,"172 público");
  String content="BT (Hola mundo) Tj T* (Segunda linea) Tj ET";
  ByteArrayOutputStream bos=new ByteArrayOutputStream(); DeflaterOutputStream dz=new DeflaterOutputStream(bos);
  dz.write(content.getBytes(StandardCharsets.US_ASCII)); dz.close();
  ByteArrayOutputStream pdf=new ByteArrayOutputStream();
  pdf.write("%PDF-1.4\n1 0 obj<</Length 99/Filter/FlateDecode>>stream\n".getBytes(StandardCharsets.US_ASCII));
  pdf.write(bos.toByteArray()); pdf.write("\nendstream endobj".getBytes(StandardCharsets.US_ASCII));
  String txt=(String)call("PdfText","extract",new Class[]{byte[].class,int.class},pdf.toByteArray(),100000);
  n++; if(!txt.contains("Hola mundo")||!txt.contains("Segunda linea")) throw new AssertionError("pdf text: "+txt);
  String chapter="La lectura diaria fortalece la memoria y la memoria ayuda a estudiar mejor cada dia. "+
   "El estudio constante convierte la lectura en habito y el habito mejora la memoria. "+
   "Una frase sin relacion habla del clima y de las nubes del cielo azul. "+
   "Por eso la lectura y el estudio diario son la base para aprender derecho y memoria.";
  String summary=(String)call("ReadingTools","extractiveSummary",new Class[]{String.class,int.class},chapter,2);
  n++; if(!summary.contains("lectura")||summary.length()>=chapter.length()) throw new AssertionError("resumen: "+summary);
  eq(call("ReadingTools","readingMinutes",new Class[]{String.class,int.class},"uno dos tres cuatro cinco",60),1,"minutos lectura");
  String plan=(String)call("ReadingTools","finishPlan",new Class[]{int.class,int.class,int.class,int.class,String.class},1400,14,7,200,"capítulos");
  n++; if(!plan.contains("Tiempo estimado: 7 min")||!plan.contains("2.0")) throw new AssertionError("plan: "+plan);
  java.util.Map dict=(java.util.Map)call("ReadingTools","parseDictionary",new Class[]{String.class,int.class},"amparo: proteccion constitucional\nhabeas corpus\trecurso de libertad",100);
  eq(dict.size(),2,"diccionario entradas");
  java.util.List hits=(java.util.List)call("ReadingTools","searchDictionary",new Class[]{java.util.Map.class,String.class,int.class},dict,"amp",5);
  n++; if(hits.isEmpty()||!String.valueOf(hits.get(0)).contains("amparo")) throw new AssertionError("diccionario busqueda");
  eq(call("ReadingTools","nextFlashcard",new Class[]{int.class,int[].class,int[].class,int.class},3,new int[]{5,0,5},new int[]{0,0,4},-1),1,"tarjeta no vista primero");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://127.evil.com/dav"),false,"127 disfrazado bloqueado");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://192.168.evil.com/dav"),false,"192.168 disfrazado bloqueado");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://10.0.0.5/dav"),true,"10 real ok");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"https:///dav"),false,"https sin host no");
  eq(call("UrlSafety","credentialsAllowed",new Class[]{String.class},"http://169.254.1.2/dav"),true,"enlace local ok");
  String plan2=(String)call("ReadingTools","finishPlan",new Class[]{int.class,int.class,int.class,int.class,String.class},6000,10,5,5000,"capítulos");
  n++; if(!plan2.contains("600 palabras/min")||!plan2.contains("Tiempo estimado: 10 min")) throw new AssertionError("plan wpm acotado: "+plan2);
  java.util.List frases=(java.util.List)call("ReadingTools","sentences",new Class[]{String.class},
   "El Lic. Brandon citó el Art. 14 constitucional en su escrito de demanda inicial. Después el Dr. Pérez respondió con un argumento distinto y más largo.");
  eq(frases.size(),2,"abreviaturas no cortan frase");
  System.out.println("CoreTests OK ("+n+" pruebas)");
 }
}
