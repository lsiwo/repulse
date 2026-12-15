package io.reborn.repulse;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.auth.api.identity.ClearTokenRequest;
import com.google.android.gms.common.api.Scope;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
final class YouTubeAccount {
    static final int REQUEST=804;
    interface Callback {void token(String token);void error(String message);}
    static void authorize(Activity a,Callback cb){
        AuthorizationRequest r=AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(new Scope("https://www.googleapis.com/auth/youtube.readonly"))).build();
        Identity.getAuthorizationClient(a).authorize(r).addOnSuccessListener(a,result->{
            if(result.hasResolution())try{a.startIntentSenderForResult(result.getPendingIntent().getIntentSender(),REQUEST,null,0,0,0);}catch(Exception e){cb.error("Не удалось открыть согласие Google");}
            else deliver(result,cb);
        }).addOnFailureListener(a,e->cb.error("Google OAuth недоступен. Проверь регистрацию пакета, SHA-1, Google Play Services и тестовый аккаунт."));
    }
    static void finish(Activity a,Intent data,Callback cb){try{deliver(Identity.getAuthorizationClient(a).getAuthorizationResultFromIntent(data),cb);}catch(Exception e){cb.error("Вход отменён или разрешение не выдано");}}
    private static void deliver(AuthorizationResult r,Callback cb){String t=r.getAccessToken();if(t==null||t.isEmpty())cb.error("Google не выдал токен");else cb.token(t);}
    static final class Playlist {final String id,title;Playlist(String i,String t){id=i;title=t;}}
    static final class HttpError extends IOException {final int status;HttpError(int n){super("HTTP "+n);status=n;}}
    static ArrayList<Playlist> playlists(String token) throws Exception {
        ArrayList<Playlist> list=new ArrayList<>();String page="";int pages=0;
        do {String endpoint="https://www.googleapis.com/youtube/v3/playlists?part=snippet&mine=true&maxResults=50"+(page.isEmpty()?"":"&pageToken="+Uri.encode(page));
            HttpsURLConnection c=(HttpsURLConnection)new URL(endpoint).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(12000);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/json");
            try{int status=c.getResponseCode();if(status!=200)throw new HttpError(status);ByteArrayOutputStream data=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(data.size()+n>2*1024*1024)throw new IOException("Response too large");data.write(b,0,n);}}
                JSONObject result=new JSONObject(new String(data.toByteArray(),StandardCharsets.UTF_8));JSONArray items=result.optJSONArray("items");if(items!=null)for(int i=0;i<items.length();i++){JSONObject item=items.getJSONObject(i);String id=item.optString("id");if(id.matches("[A-Za-z0-9_-]{1,128}"))list.add(new Playlist(id,item.getJSONObject("snippet").optString("title","Плейлист")));}page=result.optString("nextPageToken","");
            }finally{c.disconnect();}
        }while(!page.isEmpty()&&++pages<10);
        return list;
    }
    static void clearInvalid(Activity a,String token){Identity.getAuthorizationClient(a).clearToken(ClearTokenRequest.builder().setToken(token).build());}
}
