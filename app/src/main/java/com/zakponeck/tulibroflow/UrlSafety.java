package com.zakponeck.tulibroflow;
import java.net.URI; import java.util.Locale;
/** No mandar usuario/contraseña por http:// fuera de la red local. */
final class UrlSafety {
    static boolean isLocalHost(String host){
        if(host==null) return false; host=host.trim().toLowerCase(Locale.ROOT);
        if(host.equals("localhost")||host.endsWith(".local")||host.equals("::1")||host.equals("[::1]")) return true;
        // IPv4 estricta: "127.evil.com" o "192.168.evil.com" NO son red local
        // (antes el prefijo los dejaba pasar y la clave WebDAV viajaba por http).
        String[] p=host.split("\\.",-1); if(p.length!=4) return false;
        int[] n=new int[4];
        for(int i=0;i<4;i++){
            if(p[i].isEmpty()||p[i].length()>3) return false;
            for(int j=0;j<p[i].length();j++) if(!Character.isDigit(p[i].charAt(j))) return false;
            n[i]=Integer.parseInt(p[i]); if(n[i]>255) return false;
        }
        return n[0]==10||n[0]==127||(n[0]==192&&n[1]==168)
            ||(n[0]==172&&n[1]>=16&&n[1]<=31)
            ||(n[0]==169&&n[1]==254)||(n[0]==100&&n[1]>=64&&n[1]<=127);
    }
    /** true si es seguro mandar credenciales a esta URL. */
    static boolean credentialsAllowed(String url){
        try{ if(url==null) return false;
            URI u=new URI(url.trim()); String sch=u.getScheme(); String host=u.getHost();
            if(host==null||host.isEmpty()) return false;
            if("https".equalsIgnoreCase(sch)) return true;
            if("http".equalsIgnoreCase(sch)) return isLocalHost(host);
            return false;
        }catch(Exception e){ return false; }
    }
}
