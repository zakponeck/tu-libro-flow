package com.zakponeck.tulibroflow;
import java.util.HashMap; import java.util.Map;
/** Decodificador HTML de una pasada: &amp;lt; queda &lt; (no <) y los
 *  code points >0xFFFF (emojis) salen como par sustituto, no truncados. */
final class HtmlEntities {
    private static final Map<String,String> NAMED=new HashMap<>();
    static { String[][] e={{"nbsp"," "},{"amp","&"},{"lt","<"},{"gt",">"},{"quot","\""},{"apos","'"},
      {"mdash","—"},{"ndash","–"},{"hellip","…"},{"laquo","«"},{"raquo","»"},
      {"copy","©"},{"reg","®"},{"trade","™"},{"deg","°"},{"middot","·"},{"bull","•"},
      {"lsquo","‘"},{"rsquo","’"},{"ldquo","“"},{"rdquo","”"},{"iexcl","¡"},{"iquest","¿"},
      {"aacute","á"},{"eacute","é"},{"iacute","í"},{"oacute","ó"},{"uacute","ú"},{"ntilde","ñ"},
      {"Aacute","Á"},{"Eacute","É"},{"Iacute","Í"},{"Oacute","Ó"},{"Uacute","Ú"},{"Ntilde","Ñ"},
      {"uuml","ü"},{"Uuml","Ü"},{"ccedil","ç"}};
      for(String[] p:e) NAMED.put(p[0],p[1]); }
    static String decode(String s){
        if(s==null||s.indexOf('&')<0) return s==null?"":s;
        StringBuilder out=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c!='&'){out.append(c);continue;}
            int semi=s.indexOf(';',i+1);
            if(semi<0||semi-i>12){out.append(c);continue;}
            String body=s.substring(i+1,semi); String rep=null;
            if(body.startsWith("#x")||body.startsWith("#X")){
                try{int cp=Integer.parseInt(body.substring(2),16);
                    if(cp>0&&cp<=0x10FFFF&&!(cp>=0xD800&&cp<=0xDFFF)) rep=new String(Character.toChars(cp));
                }catch(Exception ignored){}
            } else if(body.startsWith("#")){
                try{int cp=Integer.parseInt(body.substring(1));
                    if(cp>0&&cp<=0x10FFFF&&!(cp>=0xD800&&cp<=0xDFFF)) rep=new String(Character.toChars(cp));
                }catch(Exception ignored){}
            } else rep=NAMED.get(body);
            if(rep==null){out.append(c);} else {out.append(rep); i=semi;}
        }
        return out.toString();
    }
}
