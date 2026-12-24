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
  System.out.println("CoreTests OK ("+n+" pruebas)");
 }
}
