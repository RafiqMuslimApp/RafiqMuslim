package app.rafiq.muslim;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebView;
import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;

/** Feature-specific origin-bound channel. The Supabase bearer never enters the WebView. */
final class CommunityChannel {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final Set<String> OPS = new HashSet<>(Arrays.asList("channel", "chPost", "chDel", "chEdit", "chPin", "chStoryPost", "chStoryDel", "chStoryView", "chSub", "chView", "chViews", "me", "home", "dm", "wird", "wirdSet", "wirdLog", "tasbih", "tasbihAdd", "profile", "saveProfile", "refreshLevel", "search", "suggest", "create", "link", "achievements", "tadabbur", "tPost", "registerDevice", "revokeLink", "joinLink", "group", "invite", "join", "leave", "decline", "role", "mute", "saveSettings", "notifyGroup", "unmute", "modLog", "settings", "nameCheck", "photos", "saveBanner", "addPhoto", "delPhoto", "movePhoto", "ban", "editGroup", "progress", "part", "history", "ticket", "send", "edit", "read", "readers", "deliver", "verify", "pollVote", "mediaUp", "searchMsg", "pin", "typing", "hidePhoto", "unhidePhoto", "hideList", "blockList", "react", "report", "delete", "block", "moderation", "word", "resolve", "eraseProfile", "stories", "story", "storyLike", "storyPost", "storyDelete", "storyRemove", "storyPin", "storyArchive", "profileStories", "adminBans", "adminBan", "stickerBook", "stickerSave", "stickerAdd", "stickerDel", "stickerPack", "stickerPackDel", "stickerMove", "stickerShare", "stickerImport", "setProfileColor", "call", "callInbox", "lbState", "lbStart", "lbInc", "lbDone", "lbUser", "lbAct", "lbTick", "kanzBal", "audioSearch"));
    private final Context context;
    private final SupabaseAuth auth;
    private final String endpoint;
    private final ThreadPoolExecutor queue = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), task -> { Thread t = new Thread(task,"RafiqCommunity"); t.setDaemon(true); return t; }, new ThreadPoolExecutor.AbortPolicy());

    CommunityChannel(Context context, SupabaseAuth auth) {
        this.context = context.getApplicationContext();
        this.auth = auth;
        String configured = BuildConfig.COMMUNITY_ORIGIN;
        endpoint = configured.matches("https://[a-z0-9.-]+\\.workers\\.dev") ? configured + "/v1/bridge" : "";
    }
    /** App version name, so the admin page can tell which build a device runs. */
    private String appVersion() {
        try {
            android.content.pm.PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName == null ? "" : pi.versionName;
        } catch (Throwable t) { return ""; }
    }
    /** Registers this device's push token so group messages can notify its member. Never prints the token. */
    void registerDeviceToken() {
        if (endpoint.isEmpty() || !RafiqFcm.firebaseReady(context) || auth.accessTokenForNative() == null) return;
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) return;
                    String token = task.getResult();
                    if (token == null || token.length() < 60 || token.length() > 4096) return;
                    try {
                        org.json.JSONObject args = new org.json.JSONObject().put("token", token).put("platform", "android");
                        queue.execute(() -> execute("registerDevice", args));
                    } catch (Exception ignored) { }
                });
        } catch (Throwable ignored) { }
    }

    void install(WebView view) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return;
        try {
            WebViewCompat.addWebMessageListener(view,"RafiqCommunity", Collections.singleton(ORIGIN),
                (w,m,source,main,reply) -> {
                    if (!main || !trusted(source)) return;
                    String raw;
                    try { raw=m.getData(); } catch (Exception invalid) { return; }
                    if (raw==null || raw.length()>17000000) return;
                    try {
                        JSONObject req = new JSONObject(raw);
                        String id = req.getString("id"), op = req.getString("op");
                        JSONObject args = req.getJSONObject("args");
                        if (req.length()!=3 || !id.matches("(co|lb)_[0-9]{1,12}") || !OPS.contains(op) || args.length()>10) return;
                        if (!"mediaUp".equals(op) && raw.length()>170000) return;
                        try { queue.execute(() -> reply(reply,id,execute(op,args))); }
                        catch (RejectedExecutionException full) { reply(reply,id,error("rate_limited")); }
                    } catch (Exception invalid) { /* Reject malformed input without crossing the network. */ }
                });
        } catch (RuntimeException unsupported) { /* Existing app remains usable. */ }
    }
    private boolean trusted(Uri uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme()) && MainActivity.HOST.equalsIgnoreCase(uri.getHost())
                && (uri.getPort()==-1 || uri.getPort()==443) && uri.getUserInfo()==null;
    }
    private JSONObject execute(String op,JSONObject args) {
        if (endpoint.isEmpty()) return error("unavailable");
        HttpsURLConnection conn=null;
        try {
            String token=auth.accessTokenForNative();
            if(token==null && !"channel".equals(op)) return error("signed_out");
            byte[] body=new JSONObject().put("op",op).put("args",args).toString().getBytes(StandardCharsets.UTF_8);
            if(body.length>("mediaUp".equals(op)?17000000:170000)) return error("bad_input");
            conn=(HttpsURLConnection)new URL(token==null?endpoint.replace("/v1/bridge","/v1/channel"):endpoint).openConnection();
            conn.setInstanceFollowRedirects(false); conn.setRequestMethod(token==null?"GET":"POST");
            conn.setConnectTimeout(6500);conn.setReadTimeout("mediaUp".equals(op)?60000:10000);conn.setDoOutput(token!=null);
            conn.setRequestProperty("Content-Type","application/json; charset=utf-8");
            conn.setRequestProperty("Accept","application/json");
            if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);
            conn.setRequestProperty("X-Rafiq-Device", deviceId());
            conn.setRequestProperty("X-Rafiq-Model", android.net.Uri.encode(android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+" · Android "+android.os.Build.VERSION.RELEASE+" · Rafiq "+appVersion()));
            if(token!=null){conn.setFixedLengthStreamingMode(body.length);
            try(java.io.OutputStream out=conn.getOutputStream()){out.write(body);}}
            int status=conn.getResponseCode();
            if(status>=300&&status<400) return error("unavailable");
            InputStream stream=status>=400?conn.getErrorStream():conn.getInputStream();
            if(stream==null)return error("offline");
            try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int len;
                while((len=in.read(buf))!=-1){if(out.size()+len>1150000)return error("offline");out.write(buf,0,len);}
                JSONObject r=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
                if(status>=200&&status<300&&r.optBoolean("ok",false)&&r.optJSONObject("data")!=null)return new JSONObject().put("ok",true).put("data",r.getJSONObject("data"));
                return error(r.optString("error","offline"));
            }
        } catch(Exception io) {return error("offline");} finally {if(conn!=null)conn.disconnect();}
    }
    private static JSONObject error(String code){JSONObject o=new JSONObject();try{o.put("ok",false).put("error",code.matches("[a-z_]{1,30}")?code:"offline");}catch(Exception ignored){}return o;}
    private static void reply(JavaScriptReplyProxy target,String id,JSONObject payload){try{target.postMessage(payload.put("id",id).toString());}catch(Exception unavailable){}}
    void close(){queue.shutdownNow();}

    /** Stable per-install identifier, used only for the moderator's device ban. */
    private String deviceId(){
        try{
            String id=context.getSharedPreferences("rafiq_co",Context.MODE_PRIVATE).getString("co_device_id", null);
            if(id!=null && id.length()>=8) return id;
            String seed=android.provider.Settings.Secure.getString(context.getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
            if(seed==null||seed.length()<8) seed=java.util.UUID.randomUUID().toString();
            id=java.util.UUID.nameUUIDFromBytes(("rafiq:"+seed).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
            context.getSharedPreferences("rafiq_co",Context.MODE_PRIVATE).edit().putString("co_device_id", id).apply();
            return id;
        }catch(Throwable t){ return ""; }
    }
}
