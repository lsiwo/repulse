package io.reborn.repulse;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class Library {
    static final class Track {
        final String uri, title, artist; boolean favorite;
        Track(String u,String t,String a,boolean f){uri=u;title=t;artist=a;favorite=f;}
        JSONObject json() throws JSONException {return new JSONObject().put("uri",uri).put("title",title).put("artist",artist).put("favorite",favorite);}
    }
    final SharedPreferences prefs;
    final ArrayList<Track> tracks=new ArrayList<>();
    final ArrayList<String> links=new ArrayList<>();
    Library(Context c){prefs=c.getSharedPreferences("repulse",Context.MODE_PRIVATE);load();}
    void load(){tracks.clear();links.clear();try{JSONArray a=new JSONArray(prefs.getString("tracks","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);tracks.add(new Track(o.getString("uri"),o.getString("title"),o.optString("artist",""),o.optBoolean("favorite")));}}catch(JSONException ignored){}try{JSONArray a=new JSONArray(prefs.getString("links","[]"));for(int i=0;i<a.length();i++)links.add(a.getString(i));}catch(JSONException ignored){}}
    void save(){JSONArray a=new JSONArray();for(Track t:tracks)try{a.put(t.json());}catch(JSONException ignored){}prefs.edit().putString("tracks",a.toString()).putString("links",new JSONArray(links).toString()).apply();}
    int find(String uri){for(int i=0;i<tracks.size();i++)if(tracks.get(i).uri.equals(uri))return i;return -1;}
    void add(Track t){if(find(t.uri)<0){tracks.add(t);save();}}
    void link(String url){if(!links.contains(url)){links.add(0,url);save();}}
}
