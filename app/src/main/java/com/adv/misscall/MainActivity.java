package com.adv.misscall;
import android.Manifest; import android.app.*; import android.content.*; import android.net.Uri; import android.os.*; import android.telecom.TelecomManager; import android.widget.*;
import android.provider.ContactsContract; import android.database.Cursor; import org.json.*; import java.net.*; import java.io.*; import java.util.*;
public class MainActivity extends Activity {
 EditText numbers,ringSec,gapSec,dailyLimit,campaign; TextView status,log,statTotal,statDone,statLeft;
 CheckBox safety,timeLock; boolean running=false,paused=false; int index=0,doneToday=0;
 List<String> list=new ArrayList<>(), report=new ArrayList<>(); Handler h=new Handler(Looper.getMainLooper()); Random rnd=new Random();
 SharedPreferences sp;
 protected void onCreate(Bundle b){super.onCreate(b);setContentView(R.layout.activity_main); sp=getSharedPreferences("adv",MODE_PRIVATE);
  numbers=findViewById(R.id.numbers);ringSec=findViewById(R.id.ringSec);gapSec=findViewById(R.id.gapSec);dailyLimit=findViewById(R.id.dailyLimit);campaign=findViewById(R.id.campaign);
  status=findViewById(R.id.status);log=findViewById(R.id.log);statTotal=findViewById(R.id.statTotal);statDone=findViewById(R.id.statDone);statLeft=findViewById(R.id.statLeft);
  safety=findViewById(R.id.safety);timeLock=findViewById(R.id.timeLock);
  requestPermissions(new String[]{Manifest.permission.CALL_PHONE,Manifest.permission.ANSWER_PHONE_CALLS,Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CONTACTS},1);
  findViewById(R.id.startBtn).setOnClickListener(v->start());
  findViewById(R.id.stopBtn).setOnClickListener(v->{running=false;paused=false;status.setText("Band kar diya");endCall();});
  findViewById(R.id.pauseBtn).setOnClickListener(v->{if(running){paused=!paused;status.setText(paused?"Pause hai - Resume dabao":"Chalu ho gaya");if(!paused)next();}});
  findViewById(R.id.cleanBtn).setOnClickListener(v->clean());
  findViewById(R.id.saveBtn).setOnClickListener(v->{sp.edit().putString("saved",numbers.getText().toString()).putString("camp",campaign.getText().toString()).apply();toast("List save ho gayi");});
  findViewById(R.id.loadBtn).setOnClickListener(v->{numbers.setText(sp.getString("saved",""));campaign.setText(sp.getString("camp",""));clean();});
  findViewById(R.id.blackBtn).setOnClickListener(v->blacklistDialog());
  findViewById(R.id.reportBtn).setOnClickListener(v->shareReport());
  findViewById(R.id.contactsBtn).setOnClickListener(v->loadContacts());
  findViewById(R.id.licenceBtn).setOnClickListener(v->licenceDialog());
  findViewById(R.id.importBtn).setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,10);});
 }
 protected void onActivityResult(int r,int res,Intent d){super.onActivityResult(r,res,d);if(r==10&&res==RESULT_OK&&d!=null){try{BufferedReader br=new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(d.getData())));StringBuilder sb=new StringBuilder();String line;while((line=br.readLine())!=null)sb.append(line).append("\n");numbers.setText(sb.toString());clean();}catch(Exception e){toast("File nahi khuli: "+e.getMessage());}}}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 List<String> parse(){LinkedHashSet<String> set=new LinkedHashSet<>();Set<String> black=new HashSet<>(Arrays.asList(sp.getString("black","").split("\n")));for(String s:numbers.getText().toString().split("[^0-9+]+")){s=s.replaceAll("[^0-9]","");if(s.length()>10)s=s.substring(s.length()-10);if(s.length()==10&&!black.contains(s))set.add(s);}return new ArrayList<>(set);}
 void clean(){list=parse();numbers.setText(String.join("\n",list));updateStats();toast(list.size()+" sahi number mile, duplicate/galat hat gaye");}
 void updateStats(){statTotal.setText("Total\n"+list.size());statDone.setText("Done\n"+index);statLeft.setText("Bache\n"+Math.max(0,list.size()-index));}
 void blacklistDialog(){EditText e=new EditText(this);e.setHint("Jo number par call NAHI karni, yaha dalo");e.setText(sp.getString("black",""));new AlertDialog.Builder(this).setTitle("Blacklist").setView(e).setPositiveButton("Save",(d,w)->{sp.edit().putString("black",e.getText().toString()).apply();clean();}).setNegativeButton("Cancel",null).show();}
 void start(){if(!Config.GIST_ID.contains("YAHAN")&&!sp.getBoolean("licenceOk",false)){toast("Pehle Licence Check karo");licenceDialog();return;}list=parse();if(list.isEmpty()){toast("Pehle number dalo");return;}index=0;doneToday=0;report.clear();log.setText("");running=true;paused=false;next();}
 void next(){if(!running||paused)return;
  if(timeLock.isChecked()&&Calendar.getInstance().get(Calendar.HOUR_OF_DAY)>=21){running=false;status.setText("Raat 9 baj gaye, call band. Kal subah chalao.");return;}
  if(index>=list.size()){running=false;status.setText("✅ Complete! "+list.size()+" miss call ho gaye");updateStats();return;}
  if(doneToday>=parseInt(dailyLimit,500)){running=false;status.setText("Aaj ki limit puri ho gayi");return;}
  if(safety.isChecked()&&doneToday>0&&doneToday%100==0){status.setText("🛡 Safety rest 5 minute... SIM bachane ke liye");doneToday++;h.postDelayed(this::next,5*60*1000L);return;}
  String num=list.get(index);status.setText("📞 "+(index+1)+"/"+list.size()+" : "+num);log.append((index+1)+". "+num+" - miss call\n");report.add(num+",Miss Call Done,"+campaign.getText().toString());
  try{startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+num)));}catch(Exception e){log.append("Error "+e.getMessage()+"\n");}
  int ring=parseInt(ringSec,5);int gap=parseInt(gapSec,8);if(safety.isChecked())gap=gap+rnd.nextInt(5);
  final int gapFinal=gap;h.postDelayed(()->{endCall();index++;doneToday++;updateStats();h.postDelayed(this::next,gapFinal*1000L);},ring*1000L);
 }
 int parseInt(EditText e,int d){try{return Math.max(2,Integer.parseInt(e.getText().toString()));}catch(Exception ex){return d;}}
 void endCall(){try{TelecomManager tm=(TelecomManager)getSystemService(TELECOM_SERVICE);if(tm!=null)tm.endCall();}catch(Exception ignored){}}
 void shareReport(){StringBuilder sb=new StringBuilder("Number,Status,Campaign\n");for(String r:report)sb.append(r).append("\n");Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_SUBJECT,"ADV Miss Call Report");i.putExtra(Intent.EXTRA_TEXT,sb.toString());startActivity(Intent.createChooser(i,"Report bhejo"));}

 void loadContacts(){try{Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null);
  LinkedHashSet<String> set=new LinkedHashSet<>();while(c!=null&&c.moveToNext()){String n=c.getString(0).replaceAll("[^0-9]","");if(n.length()>10)n=n.substring(n.length()-10);if(n.length()==10)set.add(n);}if(c!=null)c.close();
  numbers.setText(String.join("\n",set));clean();toast(set.size()+" contact number aa gaye");}catch(Exception e){toast("Contacts permission Allow karo");}}
 void licenceDialog(){EditText e=new EditText(this);e.setHint("Licence Key dalo ADV-XXXX-XXXX-XXXX");e.setText(sp.getString("key",""));
  new AlertDialog.Builder(this).setTitle("Licence Check").setView(e).setPositiveButton("Check Karo",(d,w)->checkLicence(e.getText().toString().trim())).setNegativeButton("Cancel",null).show();}
 void checkLicence(String key){sp.edit().putString("key",key).apply();if(Config.GIST_ID.contains("YAHAN")){toast("Demo mode: Gist ID nahi dali hai");sp.edit().putBoolean("licenceOk",true).apply();return;}
  status.setText("Licence check ho raha hai...");
  new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/gists/"+Config.GIST_ID).openConnection();
   BufferedReader br=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder sb=new StringBuilder();String line;while((line=br.readLine())!=null)sb.append(line);
   String content=new JSONObject(sb.toString()).getJSONObject("files").getJSONObject("licence.json").getString("content");
   JSONArray arr=new JSONObject(content).optJSONArray("customers");boolean ok=false;String msg="Licence nahi mila. Call karo "+Config.COMPANY_NUMBER;
   if(arr!=null)for(int i=0;i<arr.length();i++){JSONObject o=arr.getJSONObject(i);if(o.optString("key").equalsIgnoreCase(key)){
     if(!o.optString("status").equals("ACTIVE"))msg="LICENCE BAND HAI. Renew ke liye call karo "+Config.COMPANY_NUMBER;
     else if(System.currentTimeMillis()>o.optLong("expiry"))msg="LICENCE KHATM HO GAYA. Renew ke liye call karo "+Config.COMPANY_NUMBER;
     else{ok=true;long din=(o.optLong("expiry")-System.currentTimeMillis())/86400000L;msg="Licence ACTIVE hai, "+din+" din bache hain";dailyLimit.setText(""+o.optInt("limit",500));}}}
   boolean fok=ok;String fmsg=msg;sp.edit().putBoolean("licenceOk",fok).apply();
   runOnUiThread(()->{status.setText(fmsg);toast(fmsg);});}catch(Exception ex){runOnUiThread(()->toast("Internet check karo: "+ex.getMessage()));}}).start();}
}
