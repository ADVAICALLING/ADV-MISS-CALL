
package com.adv.misscall;
import android.app.*; import android.content.*; import android.database.Cursor; import android.net.Uri; import android.os.*;
import android.provider.ContactsContract; import android.telecom.PhoneAccountHandle; import android.telecom.TelecomManager; import android.webkit.*; import android.widget.Toast;
import org.json.*; import java.io.*; import java.net.*; import java.util.*;
public class MainActivity extends Activity{
 WebView web; volatile boolean running=false,paused=false; ValueCallback<Uri[]> fileCb;
 protected void onCreate(Bundle b){super.onCreate(b);
  String[] perms={"android.permission.CALL_PHONE","android.permission.READ_CONTACTS","android.permission.ANSWER_PHONE_CALLS","android.permission.READ_PHONE_STATE","android.permission.POST_NOTIFICATIONS"};
  requestPermissions(perms,1);
  web=new WebView(this);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
  web.addJavascriptInterface(new Bridge(),"Android");
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){fileCb=cb;
    Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("*/*");startActivityForResult(i,7);return true;}});
  setContentView(web);web.loadUrl("file:///android_asset/index.html");}
 protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);
  if(req==7&&fileCb!=null){fileCb.onReceiveValue(res==RESULT_OK&&data!=null?new Uri[]{data.getData()}:null);fileCb=null;}}
 void js(String s){runOnUiThread(()->web.evaluateJavascript(s,null));}
 void toast(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_LONG).show());}
 public class Bridge{
  @JavascriptInterface public void pickContacts(){runOnUiThread(()->{
   if(checkSelfPermission("android.permission.READ_CONTACTS")!=0){requestPermissions(new String[]{"android.permission.READ_CONTACTS"},2);toast("Contacts permission Allow karo, phir dobara dabao");return;}
   new Thread(()->{LinkedHashSet<String> set=new LinkedHashSet<>();
    Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
     new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null);
    if(c!=null){while(c.moveToNext()){String n=c.getString(0).replaceAll("[^0-9]","");if(n.length()>10)n=n.substring(n.length()-10);if(n.length()==10)set.add(n);}c.close();}
    String joined=String.join("\\n",set);js("addNumbers('"+joined+"')");}).start();});}
  @JavascriptInterface public void openUrl(String u){runOnUiThread(()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}catch(Exception e){toast("Khul nahi paya");}});}
  @JavascriptInterface public void getSims(){try{android.telephony.SubscriptionManager sm=(android.telephony.SubscriptionManager)getSystemService(TELEPHONY_SUBSCRIPTION_SERVICE);
   java.util.List<android.telephony.SubscriptionInfo> l=sm.getActiveSubscriptionInfoList();
   String a=l.size()>0?String.valueOf(l.get(0).getCarrierName()):"",b=l.size()>1?String.valueOf(l.get(1).getCarrierName()):"";
   js("onSims('"+a.replace("'","")+"','"+b.replace("'","")+"')");}catch(Exception e){}}
  @JavascriptInterface public void shareText(String t){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
   i.putExtra(Intent.EXTRA_TEXT,t);startActivity(Intent.createChooser(i,"Report bhejo"));});}
  @JavascriptInterface public void pauseCalls(){paused=!paused;toast(paused?"Pause ho gaya":"Phir chalu ho gaya");}
  @JavascriptInterface public void stopCalls(){running=false;paused=false;endCall();toast("Band ho gaya");}
  @JavascriptInterface public void startCalls(String csv,int ring,int gap,int simMode){
   if(checkSelfPermission("android.permission.CALL_PHONE")!=0){runOnUiThread(()->requestPermissions(new String[]{"android.permission.CALL_PHONE"},3));toast("Call permission Allow karo");return;}
   if(running){toast("Pehle se chal raha hai");return;}running=true;paused=false;
   new Thread(()->{String[] arr=csv.split(",");int done=0;
    int idx=0;for(String n:arr){idx++;if(!running)break;while(paused&&running){try{Thread.sleep(500);}catch(Exception e){}}
     if(!running)break;
     try{Intent i=new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+n));i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      try{TelecomManager tm=(TelecomManager)getSystemService(TELECOM_SERVICE);java.util.List<PhoneAccountHandle> acc=tm.getCallCapablePhoneAccounts();
       int want=simMode==3?(idx%2==1?0:1):simMode-1;if(want<acc.size())i.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE,acc.get(want));}catch(Exception e){}
      startActivity(i);
      Thread.sleep(Math.max(2,ring)*1000L);endCall();done++;
      js("onProgress('"+n+"','Miss call done SIM "+(simMode==3?(idx%2==1?1:2):simMode)+"',"+done+")");
      Thread.sleep(Math.max(1,gap)*1000L);
     }catch(Exception e){done++;js("onProgress('"+n+"','Fail: "+e.getMessage()+"',"+done+")");}}
    running=false;toast("Ho gaya, total "+done+" miss call");}).start();}
  String deviceCode(){try{String id=android.provider.Settings.Secure.getString(getContentResolver(),android.provider.Settings.Secure.ANDROID_ID);
 java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");byte[] x=md.digest(("ADV"+id).getBytes("UTF-8"));
 StringBuilder s=new StringBuilder();for(int i=0;i<6;i++)s.append(String.format("%02X",x[i]));return s.toString();}catch(Exception e){return "UNKNOWN";}}
  @JavascriptInterface public void getDeviceCode(){js("onDevice('"+deviceCode()+"')");}
  @JavascriptInterface public void showNotification(String text){runOnUiThread(()->{try{
   android.app.NotificationManager nm=(android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new android.app.NotificationChannel("adv","ADV Miss Call",android.app.NotificationManager.IMPORTANCE_HIGH));
   android.app.Notification.Builder b=Build.VERSION.SDK_INT>=26?new android.app.Notification.Builder(MainActivity.this,"adv"):new android.app.Notification.Builder(MainActivity.this);
   b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("ADV MISS CALL").setContentText(text)
    .setStyle(new android.app.Notification.BigTextStyle().bigText(text)).setAutoCancel(true);
   nm.notify((int)(System.currentTimeMillis()%100000),b.build());}catch(Exception e){}});}
  @JavascriptInterface public void checkLicence(String key,String mobile){
   new Thread(()->{try{
    String content=null;
    try{HttpURLConnection c=(HttpURLConnection)new URL("https://gist.githubusercontent.com/raw/"+Config.GIST_ID+"/licence.json?t="+System.currentTimeMillis()).openConnection();
     c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","ADV-App");c.setUseCaches(false);
     BufferedReader br=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder sb=new StringBuilder();String l;
     while((l=br.readLine())!=null)sb.append(l);content=sb.toString();
     if(!content.contains("customers"))content=null;}catch(Exception e2){}
    if(content==null){HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/gists/"+Config.GIST_ID).openConnection();
     c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","ADV-App");
     BufferedReader br=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder sb=new StringBuilder();String l;
     while((l=br.readLine())!=null)sb.append(l);
     content=new JSONObject(sb.toString()).getJSONObject("files").getJSONObject("licence.json").getString("content");}
    JSONObject root=new JSONObject(content);JSONArray arr=root.optJSONArray("customers");
    JSONObject nt=root.optJSONObject("notice");if(nt!=null&&nt.optLong("id")>0)js("onNotice("+nt.optLong("id")+",'"+nt.optString("text").replace("\\","\\\\").replace("'","\\'")+"')");boolean found=false;
    String m=mobile.replaceAll("[^0-9]","");if(m.length()>10)m=m.substring(m.length()-10);
    if(arr!=null)for(int i=0;i<arr.length();i++){JSONObject o=arr.getJSONObject(i);
     String om=new String(android.util.Base64.decode(o.optString("mobile"),0));
     if(o.optString("key").equalsIgnoreCase(key)&&om.equals(m)){found=true;
      long din=(o.optLong("expiry")-System.currentTimeMillis())/86400000L;
      String dev=o.optString("device");
      if(dev.isEmpty())js("onLicence(false,'Device Lock baki hai. Neeche wala Device Code WhatsApp par company ko bhejo, phir dobara check karo')");
      else if(!dev.equalsIgnoreCase(deviceCode()))js("onLicence(false,'Ye licence dusre mobile me chalu hai. Is mobile me nahi chalegi. Company ko call karo 9131743901')");
      else if(!o.optString("status").equals("ACTIVE"))js("onLicence(false,'Licence band hai. Company ko call karo 9131743901')");
      else if(din<0)js("onLicence(false,'Licence expire ho gaya. Renew ke liye call karo 9131743901')");
      else js("onLicence(true,'Licence active hai, "+din+" din bache, roz limit "+o.optInt("limit")+"')");
      break;}}
    if(!found)js("onLicence(false,'Licence key ya mobile galat hai')");
   }catch(Exception e){js("onLicence(false,'Internet check karo, phir dobara try karo')");}}).start();}
 }
 void endCall(){try{TelecomManager tm=(TelecomManager)getSystemService(TELECOM_SERVICE);if(tm!=null)tm.endCall();}catch(Exception e){}}
 public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
}
