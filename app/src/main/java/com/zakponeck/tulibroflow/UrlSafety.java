package com.zakponeck.tulibroflow;
import java.net.URI;
/** No mandar usuario/contraseña por http:// fuera de la red local. */
final class UrlSafety {
    static boolean isLocalHost(String host){
        if(host==null) return false; host=host.toLowerCase(java.util.Locale.ROOT);
        if(host.equals("localhost")||host.endsWith(".local")||host.equals("::1")) return true;
        if(host.startsWith("127.")||host.startsWith("10.")||host.startsWith("192.168.")) return true;
        if(host.startsWith("172.")){ try{int o=Integer.parseInt(host.split("\\.")[1]); return o>=16&&o<=31;}catch(Exception e){return false;} }
        return false;
    }
    /** true si es seguro mandar credenciales a esta URL. */
    static boolean credentialsAllowed(String url){
        try{ URI u=new URI(url.trim()); String sch=u.getScheme();
            if("https".equalsIgnoreCase(sch)) return true;
            if("http".equalsIgnoreCase(sch)) return isLocalHost(u.getHost());
            return false;
        }catch(Exception e){ return false; }
    }
}
