package com.zakponeck.tulibroflow;
import java.io.*; import java.nio.charset.StandardCharsets; import java.util.zip.InflaterInputStream;
/** Extracción básica de texto PDF: cadenas Tj/TJ en streams sin comprimir
 *  o FlateDecode. No es OCR ni entiende fuentes con codificación propia:
 *  si no sale texto útil, devuelve "" y la app lo dice honesto. */
final class PdfText {
    static String extract(byte[] pdf,int maxChars){
        StringBuilder out=new StringBuilder();
        int i=0;
        while(i<pdf.length && out.length()<maxChars){
            int s=indexOf(pdf,"stream".getBytes(StandardCharsets.US_ASCII),i);
            if(s<0) break;
            int start=s+6; if(start<pdf.length&&pdf[start]=='\r')start++;
            if(start<pdf.length&&pdf[start]=='\n')start++;
            int e=indexOf(pdf,"endstream".getBytes(StandardCharsets.US_ASCII),start);
            if(e<0) break;
            byte[] raw=new byte[e-start]; System.arraycopy(pdf,start,raw,0,raw.length);
            String dict=new String(pdf,Math.max(0,s-512),Math.min(512,s),StandardCharsets.ISO_8859_1);
            byte[] data=raw;
            if(dict.contains("FlateDecode")){
                try{ ByteArrayOutputStream bos=new ByteArrayOutputStream();
                    InflaterInputStream inf=new InflaterInputStream(new ByteArrayInputStream(raw));
                    byte[] buf=new byte[8192]; int n;
                    while((n=inf.read(buf))>0){bos.write(buf,0,n); if(bos.size()>8*1024*1024)break;}
                    data=bos.toByteArray();
                }catch(Exception ex){ data=new byte[0]; }
            }
            if(data.length>0) parseContent(data,out,maxChars);
            i=e+9;
        }
        return out.toString().replaceAll("[ \\t]+"," ").replaceAll("\\n{3,}","\\n\\n").trim();
    }
    private static int indexOf(byte[] h,byte[] n,int from){
        outer: for(int i=from;i<=h.length-n.length;i++){
            for(int j=0;j<n.length;j++) if(h[i+j]!=n[j]) continue outer;
            return i; } return -1;
    }
    private static void parseContent(byte[] d,StringBuilder out,int max){
        String s=new String(d,StandardCharsets.ISO_8859_1);
        if(!s.contains("Tj")&&!s.contains("TJ")&&!s.contains("BT")) return;
        int i=0;
        while(i<s.length()&&out.length()<max){
            char c=s.charAt(i);
            if(c=='('){ StringBuilder str=new StringBuilder(); i++;
                int depth=1;
                while(i<s.length()&&depth>0){ char ch=s.charAt(i++);
                    if(ch=='\\'&&i<s.length()){ char n=s.charAt(i++);
                        if(n=='n')str.append('\n'); else if(n=='r')str.append('\r');
                        else if(n=='t')str.append('\t'); else str.append(n); }
                    else if(ch=='('){depth++;str.append(ch);}
                    else if(ch==')'){depth--; if(depth>0)str.append(ch);}
                    else str.append(ch);
                }
                // Solo cuenta si lo sigue un operador de texto cercano.
                String tail=s.substring(i,Math.min(s.length(),i+24));
                if(tail.contains("Tj")||tail.contains("TJ")||tail.contains("'")||tail.contains("\"")
                        ||tail.trim().startsWith("]")||tail.contains("-"))
                    out.append(str);
            } else if(c=='T'&&i+1<s.length()&&(s.charAt(i+1)=='d'||s.charAt(i+1)=='D'||s.charAt(i+1)=='*')){
                out.append('\n'); i+=2;
            } else i++;
        }
        out.append("\n\n");
    }
}
