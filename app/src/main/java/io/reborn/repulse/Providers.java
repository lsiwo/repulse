package io.reborn.repulse;
import android.net.Uri;
import java.util.Locale;
import java.util.regex.*;
final class Providers {
    enum Provider {VK,YOUTUBE,YANDEX,OTHER}
    static boolean host(String h,String base){return h.equals(base)||h.endsWith("."+base);}
    static Provider provider(String url){try{Uri u=Uri.parse(url);if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null)return Provider.OTHER;String h=u.getHost().toLowerCase(Locale.ROOT);if(host(h,"vk.com")||host(h,"vk.ru")||host(h,"vk.music"))return Provider.VK;if(host(h,"youtube.com")||host(h,"youtu.be"))return Provider.YOUTUBE;if(h.equals("music.yandex.ru")||h.equals("music.yandex.com"))return Provider.YANDEX;}catch(Exception ignored){}return Provider.OTHER;}
    static String search(Provider p,String q){String s=Uri.encode(q);switch(p){case VK:return q.isEmpty()?"https://vk.com/music":"https://vk.com/audio?q="+s;case YOUTUBE:return q.isEmpty()?"https://music.youtube.com/":"https://www.youtube.com/results?search_query="+s;case YANDEX:return q.isEmpty()?"https://music.yandex.ru/":"https://music.yandex.ru/search?text="+s;default:return "";}}
    static String youtubeId(String url){if(provider(url)!=Provider.YOUTUBE)return null;Uri u=Uri.parse(url);String h=u.getHost().toLowerCase(Locale.ROOT);String id=null;if(host(h,"youtu.be")&&u.getPathSegments().size()>0)id=u.getPathSegments().get(0);else if("/watch".equals(u.getPath()))id=u.getQueryParameter("v");else if(u.getPathSegments().size()==2&&("shorts".equals(u.getPathSegments().get(0))||"embed".equals(u.getPathSegments().get(0))))id=u.getPathSegments().get(1);return id!=null&&id.matches("[A-Za-z0-9_-]{11}")?id:null;}
    static String yandexEmbed(String url){if(provider(url)!=Provider.YANDEX)return null;Matcher m=Pattern.compile("^/album/(\\d+)/track/(\\d+)/?$").matcher(Uri.parse(url).getPath()==null?"":Uri.parse(url).getPath());if(m.matches())return "https://music.yandex.ru/iframe/#track/"+m.group(1)+"/"+m.group(2);return null;}
    static String account(Provider p){switch(p){case VK:return "https://id.vk.com/account/";case YOUTUBE:return "https://myaccount.google.com/";case YANDEX:return "https://id.yandex.ru/";default:throw new IllegalArgumentException("Unknown provider");}}
    static String name(Provider p){switch(p){case VK:return "VK Музыка";case YOUTUBE:return "YouTube";case YANDEX:return "Яндекс Музыка";default:return "Ссылка";}}
}
