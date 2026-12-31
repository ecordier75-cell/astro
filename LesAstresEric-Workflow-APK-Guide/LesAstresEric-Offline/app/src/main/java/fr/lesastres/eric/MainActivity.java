package fr.lesastres.eric;

import android.app.Activity;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.rewarded.*;
import com.google.android.ump.*;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.content.Context;
import android.webkit.JavascriptInterface;

public class MainActivity extends Activity {
 private WebView web;
 // Debug : annonces de test. Release : identifiants de production.
 private static final String BANNER = BuildConfig.DEBUG ? "ca-app-pub-3940256099942544/6300978111" : "ca-app-pub-6133833109928352/6677686343";
 private static final String REWARD = BuildConfig.DEBUG ? "ca-app-pub-3940256099942544/5224354917" : "ca-app-pub-6133833109928352/9571442997";
 private ConsentInformation consent;
 private FrameLayout adSlot;
 private AdView banner;
 private RewardedAd reward;
 private boolean adsStarted, rewardLoading, rewardShowing;
 private boolean liveRewardAllowed=false, rewardPreparing=false, quotaBusy=false;
 // 6D402A — consentement publicitaire et cycle de vie des annonces.
 private boolean adsInitialized, privacyFormOpen, consentReady;
 private int adGeneration;
 private boolean adsPermitted(){
  return consentReady && !privacyFormOpen && consent!=null && consent.canRequestAds() && !isFinishing() && !isDestroyed();
 }
 private void setupAds() {
  consent=UserMessagingPlatform.getConsentInformation(this);
  // Attendre la mise à jour et l’éventuel formulaire à chaque démarrage.
  consent.requestConsentInfoUpdate(this,new ConsentRequestParameters.Builder().build(),
   () -> {if(isFinishing()||isDestroyed())return;UserMessagingPlatform.loadAndShowConsentFormIfRequired(this,error->{
    consentReady=true;startAds();
   });},
   error -> {consentReady=true;startAds();});
 }
 private void stopAdContent(){
  adGeneration++;
  reward=null;rewardLoading=false;
  if(banner!=null){banner.destroy();banner=null;}
  if(adSlot!=null){adSlot.removeAllViews();adSlot.setVisibility(android.view.View.GONE);}
 }
 private void startAds(){
  if(!adsPermitted())return;
  if(!adsStarted){
   adsStarted=true;
   if(BuildConfig.DEBUG) MobileAds.setRequestConfiguration(MobileAds.getRequestConfiguration().toBuilder().setTestDeviceIds(java.util.Collections.singletonList("864DBA79F7AECB0CD0E157CE5974E0D6")).build());
   MobileAds.initialize(this,status->runOnUiThread(()->{
    adsInitialized=true;startAds();
   }));
   return;
  }
  if(!adsInitialized)return;
  if(banner==null){
   final int generation=adGeneration;
   final AdView view=new AdView(this);banner=view;
   view.setAdUnitId(BANNER);view.setAdSize(AdSize.BANNER);
   view.setAdListener(new AdListener(){
    @Override public void onAdLoaded(){if(generation==adGeneration&&banner==view&&adsPermitted())adSlot.setVisibility(android.view.View.VISIBLE);}
    @Override public void onAdFailedToLoad(LoadAdError error){if(generation==adGeneration&&banner==view)adSlot.setVisibility(android.view.View.GONE);}
   });
   adSlot.addView(view,new FrameLayout.LayoutParams(-2,-2,android.view.Gravity.CENTER));
   view.loadAd(new AdRequest.Builder().build());
  }
  loadReward();
 }
 private void loadReward(){
  if(!adsInitialized || !adsPermitted() || rewardLoading || reward!=null || (!BuildConfig.DEBUG && !liveRewardAllowed))return;
  rewardLoading=true;final int generation=adGeneration;
  RewardedAd.load(this,REWARD,new AdRequest.Builder().build(),new RewardedAdLoadCallback(){
   @Override public void onAdLoaded(RewardedAd ad){if(generation!=adGeneration)return;rewardLoading=false;if(adsPermitted())reward=ad;}
   @Override public void onAdFailedToLoad(LoadAdError e){if(generation!=adGeneration)return;rewardLoading=false;reward=null;}
  });
 }
 // Le blocage IA est local et indépendant des choix publicitaires.
 private static final String PRIVACY_PREFS="astres_privacy_6d402a";
 private boolean aiBlocked(){return getSharedPreferences(PRIVACY_PREFS,MODE_PRIVATE).getBoolean("ai_blocked",false);}
 private static final String AI_BLOCKED_MESSAGE="Analyses IA bloquées. Modifiez votre choix dans Confidentialité. Le mode hors connexion reste disponible.";
 private void privacyCenter(){
  if(isFinishing()||isDestroyed())return;
  boolean required=consentReady&&consent!=null&&consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
  String state=aiBlocked()?"Envois IA bloqués":"Envois IA possibles uniquement après votre confirmation";
  String adState=!consentReady?"Vérification publicitaire en cours.":required?"Vous pouvez modifier vos choix publicitaires.":consent==null||consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.UNKNOWN?"Choix publicitaires indisponibles actuellement.":"Aucun formulaire de choix publicitaires requis actuellement.";
  android.app.AlertDialog.Builder d=new android.app.AlertDialog.Builder(this).setTitle("Confidentialité")
   .setMessage("IA : "+state+".\n\nChaque analyse en ligne nécessite une confirmation distincte. Vous pouvez bloquer les futurs envois sans perdre les fonctions hors connexion. Un envoi déjà effectué ne peut pas être annulé par ce réglage.\n\nPublicités : "+adState)
   .setNegativeButton("Fermer",null)
   .setPositiveButton(aiBlocked()?"Permettre les demandes IA":"Bloquer les envois IA",(dialog,w)->{
    boolean next=!aiBlocked();
    boolean saved=getSharedPreferences(PRIVACY_PREFS,MODE_PRIVATE).edit().putBoolean("ai_blocked",next).commit();
    android.widget.Toast.makeText(this,saved?(next?"Futurs envois IA bloqués.":"Demandes IA possibles après confirmation."):"Choix non enregistré. Réessayez.",android.widget.Toast.LENGTH_LONG).show();
   });
  if(required)d.setNeutralButton("Choix publicitaires",(dialog,w)->openAdPrivacyOptions());
  d.show();
 }
 private void openAdPrivacyOptions(){
  if(!consentReady||consent==null||privacyFormOpen||isFinishing()||isDestroyed())return;
  if(consent.getPrivacyOptionsRequirementStatus()!=ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED)return;
  privacyFormOpen=true;stopAdContent();
  UserMessagingPlatform.showPrivacyOptionsForm(this,error->{
   privacyFormOpen=false;
   if(isDestroyed()||isFinishing())return;
   if(error!=null)android.widget.Toast.makeText(this,"Formulaire publicitaire indisponible.",android.widget.Toast.LENGTH_LONG).show();
   startAds();
  });
 }
 private void adMessage(String msg){if(!isDestroyed())web.evaluateJavascript("(function(){var e=document.getElementById('adRewardStatus');if(e)e.textContent="+org.json.JSONObject.quote(msg)+";})()",null);}
 private void showReward(){
  if(!BuildConfig.DEBUG && !liveRewardAllowed){adMessage("Récompenses réelles non activées.");return;}
  if(!adsPermitted()){adMessage("Publicité indisponible : consentement ou connexion.");return;}
  if(rewardShowing || rewardPreparing || simIndividualBusy)return;
  if(reward==null){loadReward();adMessage("Annonce de test en chargement : réessayez.");return;}
  final int generation=adGeneration;rewardPreparing=true;adMessage("Vérification du compte publicitaire individuel…");
  new Thread(()->{try{
   String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException("Activez votre compte individuel.");
   org.json.JSONObject r=individualHttp(t,"","status","",false,"pub-individuelle.php");
   if(r.optInt("http_status")!=200)throw new IllegalArgumentException("Serveur publicitaire : HTTP "+r.optInt("http_status")+" — "+r.optString("error","Erreur serveur"));
   if(!r.optString("compte").matches("b6_[a-f0-9]{32}"))throw new IllegalArgumentException("Compte publicitaire non reconnu.");
   final boolean test=BuildConfig.DEBUG;
   if(!test && !r.optBoolean("credits_depensables_actifs"))throw new IllegalArgumentException("Récompenses réelles non activées.");
   org.json.JSONObject prep=individualHttp(t,"",test?"sim_prepare":"prepare","",false,"pub-individuelle.php");
   final String simNonce=prep.optString(test?"simulation_nonce":"custom_data");
   final String uid=test?null:prep.optString("user_id");
   if(prep.optInt("http_status")!=200||!simNonce.matches("[a-f0-9]{64}")||(!test&&!r.optString("compte").equals(uid)))throw new IllegalArgumentException("Autorisation indisponible : "+prep.optString("error","Erreur serveur"));
   final String state=individualPubLabel(r);
   runOnUiThread(()->{rewardPreparing=false;if(isDestroyed()||isFinishing())return;individualPubMessage(state);
    if(generation!=adGeneration||!adsPermitted())return;
    if(reward==null){loadReward();adMessage("Compte reconnu. Annonce de test en chargement : réessayez.");return;}
    presentReward(uid,simNonce,test);
   });
  }catch(Exception e){final String message=e instanceof IllegalArgumentException?e.getMessage():"Connexion publicitaire individuelle indisponible.";runOnUiThread(()->{rewardPreparing=false;if(!isDestroyed())adMessage(message);});}}).start();
 }
 private boolean individualPubBusy=false;
 private String individualPubLabel(org.json.JSONObject r){
  return "Serveur publicitaire individuel : compte reconnu\nRécompenses vérifiées non consommées : "+r.optInt("credits_verifies_disponibles")+"\nCrédits fictifs : "+r.optInt("credits_fictifs")+"\nRéception AdMob : "+(r.optBoolean("real_rewards_enabled")?"autorisée côté serveur":"désactivée")+"\nCrédits réels utilisables : "+(r.optBoolean("credits_depensables_actifs")?"activés côté serveur":"non activés (bêta)");
 }
 private void individualPubMessage(String msg){if(web!=null&&!isDestroyed())web.evaluateJavascript("(function(){var e=document.getElementById('individualPubStatus');if(e)e.textContent="+org.json.JSONObject.quote(msg)+";})()",null);}
 private void refreshIndividualPub(){
  if(individualPubBusy||isDestroyed())return;individualPubBusy=true;individualPubMessage("Serveur publicitaire : vérification…");
  new Thread(()->{String msg;boolean allowed=false;try{String t=deviceSecret(false);if(!validBetaToken(t))msg="Activez votre compte individuel pour les publicités.";else{
   org.json.JSONObject r=individualHttp(t,"","status","",false,"pub-individuelle.php");
   allowed=r.optInt("http_status")==200 && r.optString("compte").matches("b6_[a-f0-9]{32}") && r.optBoolean("credits_depensables_actifs");
   msg=r.optInt("http_status")==200 && r.optString("compte").matches("b6_[a-f0-9]{32}")?individualPubLabel(r):"Serveur publicitaire : HTTP "+r.optInt("http_status")+" — "+r.optString("error","Compte non reconnu");
  }}catch(Exception e){msg="Serveur publicitaire individuel indisponible.";}final String m=msg;final boolean permit=allowed;runOnUiThread(()->{individualPubBusy=false;if(!isDestroyed()){liveRewardAllowed=permit;individualPubMessage(m);if(!BuildConfig.DEBUG){web.evaluateJavascript("document.getElementById('rewardButton').hidden="+(!permit),null);if(permit)loadReward();}}});}).start();
 }
 private void checkRewardPreparation(){
   if(!BuildConfig.DEBUG||isDestroyed()||rewardPreparing||rewardShowing||simIndividualBusy)return;
   if(!adsStarted||!adsPermitted()){adMessage("Consentement ou SDK indisponible.");return;}
   final int generation=adGeneration;AdRequest request=new AdRequest.Builder().build();
   if(!request.isTestDevice(this)){adMessage("Appareil non reconnu en mode test : aucune annonce demandée.");return;}
   rewardPreparing=true;adMessage("Préparation du test SSV Google…");
   new Thread(()->{try{
    String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException("Compte individuel requis.");
    org.json.JSONObject r=individualHttp(t,"","status","",false,"pub-individuelle.php");
    if(r.optInt("http_status")!=200||!r.optBoolean("real_rewards_enabled")||r.optBoolean("credits_depensables_actifs"))throw new IllegalArgumentException("Réception seule requise.");
    org.json.JSONObject p=individualHttp(t,"","prepare","",false,"pub-individuelle.php");
    String uid=p.optString("user_id"),nonce=p.optString("custom_data");
    if(p.optInt("http_status")!=200||!uid.matches("b6_[a-f0-9]{32}")||!uid.equals(r.optString("compte"))||!nonce.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Autorisation refusée.");
    runOnUiThread(()->{if(isDestroyed()||isFinishing()){rewardPreparing=false;return;}
     if(!request.isTestDevice(this)||generation!=adGeneration||!adsPermitted()){rewardPreparing=false;adMessage("Mode test indisponible.");return;}
     RewardedAd.load(this,"ca-app-pub-6133833109928352/9571442997",request,new RewardedAdLoadCallback(){
      @Override public void onAdFailedToLoad(LoadAdError e){rewardPreparing=false;adMessage("Test SSV : chargement impossible ("+e.getCode()+").");}
      @Override public void onAdLoaded(RewardedAd ad){
       if(isDestroyed()||isFinishing()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(MainActivity.this)){rewardPreparing=false;return;}
       new android.app.AlertDialog.Builder(MainActivity.this).setTitle("Test SSV Google").setMessage("Vérifiez le badge Annonce test. S'il est absent, fermez immédiatement sans interaction.").setNegativeButton("Annuler",(d,w)->rewardPreparing=false).setOnCancelListener(d->rewardPreparing=false).setPositiveButton("Afficher le test",(d,w)->{
        rewardPreparing=false;if(isDestroyed()||isFinishing()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(MainActivity.this))return;
        rewardShowing=true;ad.setServerSideVerificationOptions(new ServerSideVerificationOptions.Builder().setUserId(uid).setCustomData(nonce).build());
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
         @Override public void onAdDismissedFullScreenContent(){rewardShowing=false;refreshIndividualPub();}
         @Override public void onAdFailedToShowFullScreenContent(AdError e){rewardShowing=false;adMessage("Test SSV : affichage impossible.");}
        });
        ad.show(MainActivity.this,item->adMessage("Test terminé. Attente du retour signé Google ; actualisez le quota. Aucun crédit attribué par Android."));
       }).show();
      }
     });
    });
   }catch(Exception e){String m=e instanceof IllegalArgumentException?e.getMessage():"Préparation SSV indisponible.";runOnUiThread(()->{rewardPreparing=false;adMessage(m);});}}).start();
 }
 private void oldCheckRewardPreparation(){
  if(!BuildConfig.DEBUG||isDestroyed()||rewardPreparing||rewardShowing||simIndividualBusy)return;
  rewardPreparing=true;adMessage("Test de préparation serveur, sans publicité…");
  new Thread(()->{String msg;try{
   String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException("Compte individuel requis.");
   org.json.JSONObject r=individualHttp(t,"","status","",false,"pub-individuelle.php");
   if(r.optInt("http_status")!=200||!r.optBoolean("real_rewards_enabled")||r.optBoolean("credits_depensables_actifs"))throw new IllegalArgumentException("Test réservé au mode réception seule.");
   org.json.JSONObject p=individualHttp(t,"","prepare","",false,"pub-individuelle.php");
   boolean ok=p.optInt("http_status")==200 && r.optString("compte").matches("b6_[a-f0-9]{32}") && r.optString("compte").equals(p.optString("user_id")) && p.optString("custom_data").matches("[a-f0-9]{64}");
   msg=ok?"Autorisation individuelle créée. Aucun crédit attribué, aucune publicité affichée. Autorisation temporaire (30 min).":"Préparation refusée : HTTP "+p.optInt("http_status")+" — "+p.optString("error","Réponse invalide");
  }catch(Exception e){msg=e instanceof IllegalArgumentException?e.getMessage():"Test serveur indisponible.";}final String m=msg;runOnUiThread(()->{rewardPreparing=false;if(!isDestroyed()){adMessage(m);refreshIndividualPub();}});}).start();
 }
 private void presentReward(String uid,String nonce,boolean test){
  if(test!=BuildConfig.DEBUG||(!test&&!liveRewardAllowed)||isDestroyed()||reward==null||rewardShowing||!adsPermitted())return;
  RewardedAd ad=reward;reward=null;rewardShowing=true;final boolean[] earned={false};
  if(!test)ad.setServerSideVerificationOptions(new ServerSideVerificationOptions.Builder().setUserId(uid).setCustomData(nonce).build());
  ad.setFullScreenContentCallback(new FullScreenContentCallback(){
   @Override public void onAdDismissedFullScreenContent(){rewardShowing=false;loadReward();individualRequest("",null);refreshIndividualPub();}
   @Override public void onAdFailedToShowFullScreenContent(AdError e){rewardShowing=false;adMessage("Annonce indisponible.");loadReward();}
  });
  ad.show(this,item->{earned[0]=true;if(test && nonce!=null){simulationAction("sim_award",nonce);return;}adMessage(test?"Annonce de test terminée : aucun crédit réel attribué.":"Annonce terminée. En attente de la confirmation Google ; actualisez le solde si nécessaire.");});
 }
 private boolean simIndividualBusy=false;
 private void simulationAction(String action,String nonce){
  if(!BuildConfig.DEBUG||isDestroyed()||simIndividualBusy)return;
  simIndividualBusy=true;
  new Thread(()->{String msg;try{
   String t=deviceSecret(false);org.json.JSONObject r=individualHttp(t,"",action,nonce,false,"pub-individuelle.php");
   if(r.optInt("http_status")!=200)msg="Simulation refusée : "+r.optString("error");
   else if(action.equals("sim_award")){
    org.json.JSONObject duplicate=individualHttp(t,"",action,nonce,false,"pub-individuelle.php");
    msg=(r.optBoolean("attribue")?"1 crédit fictif attribué.":"Aucun crédit fictif ajouté.")+" "+(duplicate.optInt("http_status")==200&&!duplicate.optBoolean("attribue")?"Double attribution refusée.":"Contrôle doublon à vérifier.");
   }else msg=r.optBoolean("consomme")?"Analyse fictive réussie : 1 crédit fictif consommé, sans IA.":"Analyse fictive refusée : aucun crédit fictif.";
  }catch(Exception e){msg="Simulation indisponible : actualisez le solde.";}
  final String m=msg;runOnUiThread(()->{simIndividualBusy=false;if(!isDestroyed()){adMessage(m);refreshIndividualPub();}});}).start();
 }
 private boolean simulationBusy=false;
 private void simulationMessage(String msg){if(web!=null&&!isDestroyed())web.evaluateJavascript("(function(){var e=document.getElementById('rewardSimStatus');if(e)e.textContent="+org.json.JSONObject.quote(msg)+";})()",null);}
 private void quotaMessage(String msg){if(web!=null&&!isDestroyed())web.evaluateJavascript("(function(){var e=document.getElementById('ionosQuota');if(e)e.textContent="+org.json.JSONObject.quote(msg)+";})()",null);}
 private void refreshQuota(){
  if(isDestroyed()||quotaBusy||betaBusy)return;
  final String t=loadBetaToken();if(!validBetaToken(t)){quotaMessage("le service IA : jeton à configurer");return;}
  quotaBusy=true;quotaMessage("le service IA : actualisation du quota…");
  new Thread(()->{String msg;try{org.json.JSONObject r=betaCall(t,"status","",false);if(r.optInt("http_status")!=200)msg="le service IA : quota indisponible (HTTP "+r.optInt("http_status")+")";else msg="Analyse gratuite : "+(r.optBoolean("gratuit_disponible")?"disponible":"utilisée")+" • Crédits vérifiés : "+r.optInt("credits_verifies_disponibles");}catch(Exception e){msg="le service IA : quota indisponible hors connexion";}final String value=msg;runOnUiThread(()->{quotaBusy=false;if(!isDestroyed()){if(t.equals(loadBetaToken()))quotaMessage(value);else refreshQuota();}});}).start();
 }
 @Override protected void onPause(){if(banner!=null)banner.pause();super.onPause();}
 @Override protected void onResume(){super.onResume();if(banner!=null&&adsPermitted())banner.resume();individualRequest("",null);}
 @Override protected void onDestroy(){stopAdContent();super.onDestroy();}

  private boolean individualBusy=false;
 private String deviceSecret(boolean create) throws Exception {
  android.content.SharedPreferences prefs=getSharedPreferences("beta6_device_private",MODE_PRIVATE);
  String stored=prefs.getString("encrypted","");
  if(!stored.isEmpty()){
   String[] p=stored.split(":",2);
   javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
   c.init(javax.crypto.Cipher.DECRYPT_MODE,storageKey(false),new javax.crypto.spec.GCMParameterSpec(128,android.util.Base64.decode(p[0],android.util.Base64.NO_WRAP)));
   String value=new String(c.doFinal(android.util.Base64.decode(p[1],android.util.Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);
   if(!validBetaToken(value))throw new java.io.IOException();return value;
  }
  if(!create)return "";
  byte[] bytes=new byte[32];new java.security.SecureRandom().nextBytes(bytes);
  String value=android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP);
  javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");c.init(javax.crypto.Cipher.ENCRYPT_MODE,storageKey(true));
  String encrypted=android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP)+":"+android.util.Base64.encodeToString(c.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
  if(!prefs.edit().putString("encrypted",encrypted).commit())throw new java.io.IOException();return value;
 }
 private org.json.JSONObject individualHttp(String secret,String invitation,String action,String question,boolean deep) throws Exception {return individualHttp(secret,invitation,action,question,deep,invitation.isEmpty()?"analyse-individuelle-6D54.php":"inscription-beta.php");}
 private org.json.JSONObject individualHttp(String secret,String invitation,String action,String question,boolean deep,String endpoint) throws Exception {
  if("analyse".equals(action)&&aiBlocked())throw new IllegalArgumentException(AI_BLOCKED_MESSAGE);
  if(!endpoint.equals("inscription-beta.php")&&!endpoint.equals("pub-individuelle.php")&&!endpoint.equals("analyse-individuelle-6D54.php")&&!endpoint.equals("pub-individuelle-6D23.php")&&!endpoint.equals("pub-commerciale-6D52A.php")&&!endpoint.equals("pub-validation-6D38C.php"))throw new IllegalArgumentException();
  javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new java.net.URL("https://astres.jeboost.com/api/"+endpoint).openConnection();
  try {
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(action.equals("analyse")?120000:45000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("X-Astres-Device-Token",secret);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
   String body=invitation.isEmpty()?"action="+action+"&mode="+(deep?"approfondi":"rapide")+"&question="+java.net.URLEncoder.encode(question,"UTF-8"):"action=register&invitation="+java.net.URLEncoder.encode(invitation,"UTF-8");
   try(java.io.OutputStream o=c.getOutputStream()){o.write(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   int code=c.getResponseCode();try(java.io.InputStream in=code==200?c.getInputStream():c.getErrorStream();java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream()){
    if(in==null)throw new java.io.IOException();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){o.write(b,0,n);if(o.size()>((question.startsWith("CYCLES_6D399Z11\n")||question.startsWith("CYCLES_6D399Z12\n"))&&deep?262144:65536))throw new java.io.IOException();}
    org.json.JSONObject r=new org.json.JSONObject(o.toString("UTF-8"));r.put("http_status",code);return r;
   }
  }finally{c.disconnect();}
 }
 private org.json.JSONObject individualCall(String secret,String invitation) throws Exception {return individualHttp(secret,invitation,"status","",false);}
 private void individualMessage(String message){if(web!=null&&!isDestroyed())web.evaluateJavascript("(function(){var e=document.getElementById('individualStatus');if(e)e.textContent="+org.json.JSONObject.quote(message)+";})()",null);}
 // 6D388 : affichage aligné sur le serveur 6D384 ; aucun crédit créé côté Android.
 private String individualCreditStatus(org.json.JSONObject r){
  String message="Compte actif";
  if(!r.has("credits_reels_actifs"))return message+"\nCrédits IA : à vérifier.";
  boolean real=r.optBoolean("credits_reels_actifs");
  int commercial=Math.max(0,r.optInt("credits_commerciaux_disponibles"));
  boolean test=r.optBoolean("credit_pilote_disponible")||r.optBoolean("credit_test_ssv_disponible")||r.optBoolean("credit_test_6d25_disponible")||r.optInt("credits_test_6d25_disponibles")>0||r.optInt("credit_validation_disponible")>0;
  message+="\nCrédits IA disponibles : "+(real?commercial:0);
  if(BuildConfig.DEBUG&&test)message+="\nCrédit de test disponible.";
  if(!r.optBoolean("analyse_active"))message+="\nConseiller en ligne indisponible.";
  return message;
 }
 private android.widget.TextView accountDebugStatus;
 private void individualRequest(String invite,android.widget.TextView result){
  if(individualBusy||isDestroyed())return;individualBusy=true;if(result!=null)result.setText("Connexion en cours…");
  new Thread(()->{String msg;String publicMsg=null;try{
   String secret=deviceSecret(!invite.isEmpty());
   if(secret.isEmpty())msg="Compte individuel non activé — invitation requise une seule fois.";
   else {
    org.json.JSONObject r=individualCall(secret,invite);org.json.JSONObject a=r.optJSONObject("compte");
    if(r.optInt("http_status")==200 && a!=null && a.optInt("active")==1){publicMsg=individualCreditStatus(r);msg="Compte individuel actif : "+a.optString("id")+"\nCrédit requis pour chaque analyse IA • Solde historique : "+a.optInt("balance")+(r.has("reservations_incertaines")?"\nCrédit pilote : "+(r.optBoolean("credit_pilote_disponible")?"disponible":"indisponible")+"\nCrédit publicitaire de test : "+(r.optInt("credits_test_6d25_disponibles",r.optBoolean("credit_test_6d25_disponible")?1:0)+" disponible(s)")+"\nCrédits commerciaux disponibles : "+(r.has("credits_commerciaux_disponibles")?String.valueOf(r.optInt("credits_commerciaux_disponibles")):"non renseignés")+"\nCrédit de validation disponible : "+(r.has("credit_validation_disponible")?String.valueOf(r.optInt("credit_validation_disponible")):"non renseigné")+"\nMonétisation réelle : "+(r.optBoolean("credits_reels_actifs")?"active côté serveur":"désactivée")+"\nRéservations incertaines : "+r.optInt("reservations_incertaines"):"")+"\n"+(r.optBoolean("analyse_active")?"Analyses individuelles activées.":"Activation enregistrée. Retrouvez votre compte pour actualiser les analyses.");}
    else msg="Compte individuel : "+r.optString("error","Réponse serveur invalide")+" (HTTP "+r.optInt("http_status")+")";
   }
  }catch(Exception e){msg="Compte individuel : connexion ou stockage chiffré indisponible. Réessayez sans effacer les données.";}
  final String m=msg;final String pm=publicMsg!=null?publicMsg:(msg.startsWith("Compte individuel non activé")?"Compte non activé. Utilisez votre invitation.":"Compte indisponible. Réessayez sans effacer vos données.");runOnUiThread(()->{individualBusy=false;if(!isDestroyed()){individualMessage(pm);if(result!=null)result.setText(pm);if(BuildConfig.DEBUG&&accountDebugStatus!=null&&accountDebugStatus.isAttachedToWindow())accountDebugStatus.setText(m);refreshIndividualPub();}});
  }).start();
 }
 private static final String COMMERCIAL_REWARD_UNIT = "ca-app-pub-6133833109928352/3193439153"; // Loaded only by the debug validation flow on a recognized test device.
 private void commercialStatus6D37(android.widget.Button button,android.widget.TextView result){
  if(isDestroyed()||isFinishing())return;
  button.setEnabled(false);result.setText("Vérification commerciale en cours…");
  new Thread(()->{String msg;try{
   String secret=deviceSecret(false);
   if(!validBetaToken(secret))msg="Compte individuel actif requis.";
   else {
    org.json.JSONObject r=individualHttp(secret,"","status","",false,"pub-commerciale-6D52A.php");
    if(r.optInt("http_status")==200 && r.has("credits_commerciaux_actifs")){
     msg="Serveur commercial : HTTP 200 — compte reconnu.\nMonétisation serveur : "+(r.optBoolean("credits_commerciaux_actifs")?"active (affichage bloqué dans cette bêta)":"désactivée")+"\nAutorisations en attente : "+r.optInt("autorisations_en_attente")+"\nAucune publicité commerciale chargée.";
    }else msg="Serveur commercial : HTTP "+r.optInt("http_status")+" — "+r.optString("error","Réponse invalide");
   }
  }catch(Exception e){msg="Serveur commercial indisponible.";}final String m=msg;
  runOnUiThread(()->{if(!isDestroyed()){button.setEnabled(true);result.setText(m);}});
  }).start();
 }
 private void accountStyle(android.widget.Button b,boolean primary){
  b.setAllCaps(false);b.setTextColor(primary?0xff142237:0xffe5c27c);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(primary?0xffd6b574:0xff20364b);bg.setCornerRadius(16);bg.setStroke(2,0xffd6b574);b.setBackground(bg);b.setPadding(16,16,16,16);android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,8,0,8);b.setLayoutParams(lp);
 }
 private void individualDialog(){
  android.widget.LinearLayout panel=new android.widget.LinearLayout(this);panel.setOrientation(1);panel.setPadding(24,16,24,16);panel.setBackgroundColor(0xff101e30);
  android.widget.TextView info=new android.widget.TextView(this);info.setText("Activation unique sur invitation. Votre identifiant est généré et enregistré automatiquement. Les analyses IA utilisent ce compte individuel.");panel.addView(info);
  android.widget.EditText invitation=new android.widget.EditText(this);invitation.setSingleLine(true);invitation.setHint("Code d’invitation (44 caractères)");invitation.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);invitation.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());panel.addView(invitation);
  android.widget.Button register=new android.widget.Button(this);register.setText("Activer mon compte");panel.addView(register);
  android.widget.Button status=new android.widget.Button(this);status.setText("Retrouver mon compte");panel.addView(status);
  android.widget.TextView result=new android.widget.TextView(this);panel.addView(result);
  register.setOnClickListener(v->{String code=invitation.getText().toString().trim();if(!validBetaToken(code)){result.setText("Invitation invalide : 44 caractères requis.");return;}individualRequest(code,result);});
  status.setOnClickListener(v->individualRequest("",result));
  android.widget.TextView guidance=new android.widget.TextView(this);guidance.setText("Chaque analyse IA nécessite un crédit. Les calculs et interprétations hors connexion restent gratuits.");panel.addView(guidance);
  android.widget.Button analyse=new android.widget.Button(this);analyse.setText("Ouvrir mon conseiller astrologique");panel.addView(analyse);
  android.widget.Button obtain=new android.widget.Button(this);obtain.setText("Regarder une publicité — bientôt disponible");obtain.setEnabled(false);panel.addView(obtain);
  android.widget.Button debugToggle=new android.widget.Button(this);debugToggle.setText("Outils de test (bêta)");if(BuildConfig.DEBUG)panel.addView(debugToggle);
  android.widget.LinearLayout debugPanel=new android.widget.LinearLayout(this);debugPanel.setOrientation(1);debugPanel.setVisibility(android.view.View.GONE);if(BuildConfig.DEBUG)panel.addView(debugPanel);
  accountDebugStatus=new android.widget.TextView(this);debugPanel.addView(accountDebugStatus);debugToggle.setOnClickListener(v->debugPanel.setVisibility(debugPanel.getVisibility()==android.view.View.VISIBLE?android.view.View.GONE:android.view.View.VISIBLE));
  android.widget.Button pubTest=new android.widget.Button(this);pubTest.setText("Regarder une publicité de test");debugPanel.addView(pubTest);
  android.widget.TextView pubResult=new android.widget.TextView(this);debugPanel.addView(pubResult);
  pubTest.setOnClickListener(v->testPub6D24(pubTest,pubResult,result));
  android.widget.Button commercial=new android.widget.Button(this);commercial.setText("Tester le serveur commercial 6D52A");debugPanel.addView(commercial);
  android.widget.TextView commercialResult=new android.widget.TextView(this);debugPanel.addView(commercialResult);
  commercial.setOnClickListener(v->commercialStatus6D37(commercial,commercialResult));
  android.widget.Button validation=new android.widget.Button(this);validation.setText("Tester le circuit commercial (annonce test)");debugPanel.addView(validation);
  android.widget.TextView validationResult=new android.widget.TextView(this);debugPanel.addView(validationResult);
  validation.setOnClickListener(v->testValidation38(validation,validationResult));
  android.widget.Button validationStatus=new android.widget.Button(this);validationStatus.setText("Actualiser le compteur de validation");debugPanel.addView(validationStatus);
  validationStatus.setOnClickListener(v->validationStatus38(validationStatus,validationResult));
  android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(panel);
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Mon compte — Les Astres d’Éric").setView(scroll).setPositiveButton("Fermer",null).show();
  android.widget.Button recovery=new android.widget.Button(this);recovery.setText("Activation / récupération");panel.addView(recovery,0);recovery.setVisibility(android.view.View.GONE);
  result.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence t,int start,int count,int after){} public void onTextChanged(CharSequence t,int start,int before,int count){if(t.toString().startsWith("Compte actif")){info.setVisibility(android.view.View.GONE);invitation.setVisibility(android.view.View.GONE);register.setVisibility(android.view.View.GONE);status.setText("Actualiser mes crédits");recovery.setVisibility(android.view.View.VISIBLE);}}public void afterTextChanged(android.text.Editable e){}});
  recovery.setOnClickListener(v->{info.setVisibility(android.view.View.VISIBLE);invitation.setVisibility(android.view.View.VISIBLE);register.setVisibility(android.view.View.VISIBLE);status.setText("Retrouver mon compte");});
  analyse.setOnClickListener(v->{dialog.dismiss();web.evaluateJavascript("document.querySelector('nav button[data-tab=advisor]').click()",null);});
  for(android.widget.LinearLayout group:new android.widget.LinearLayout[]{panel,debugPanel}){for(int i=0;i<group.getChildCount();i++){android.view.View child=group.getChildAt(i);if(child instanceof android.widget.Button)accountStyle((android.widget.Button)child,child==analyse||child==obtain);else if(child instanceof android.widget.TextView){((android.widget.TextView)child).setTextColor(0xffe4e9ef);if(child instanceof android.widget.EditText)((android.widget.EditText)child).setHintTextColor(0xffaab8ca);}}}
  dialog.setOnDismissListener(d->accountDebugStatus=null);
  individualRequest("",result);
 }

 private void testValidation38(android.widget.Button button,android.widget.TextView result){
  if(!BuildConfig.DEBUG||isDestroyed()||isFinishing()||rewardPreparing||rewardShowing)return;
  if(!adsStarted||!adsPermitted()){result.setText("SDK ou consentement indisponible.");return;}
  final int generation=adGeneration;AdRequest request=new AdRequest.Builder().build();
  if(!request.isTestDevice(this)){result.setText("Appareil non reconnu en mode test : aucune annonce demandée.");return;}
  rewardPreparing=true;button.setEnabled(false);result.setText("Autorisation sécurisée en cours…");
  new Thread(()->{try{
   String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException("Compte individuel requis.");
   org.json.JSONObject r=individualHttp(t,"","prepare","",false,"pub-validation-6D38C.php");
   if(r.optInt("http_status")!=200)throw new IllegalArgumentException("HTTP "+r.optInt("http_status")+" : "+r.optString("error","Autorisation refusée"));
   String uid=r.optString("user_id"),nonce=r.optString("custom_data");
   if(!"validation_isolee".equals(r.optString("mode"))||r.optBoolean("attribution_commerciale_active",true)||r.optInt("recompenses_validation",-1)<0||r.optBoolean("gemini_called",true)||!uid.matches("b6_[a-f0-9]{32}")||!nonce.matches("[a-f0-9]{64}")||r.optInt("validite_secondes")!=1800||r.optInt("autorisations_en_attente")!=1)throw new IllegalArgumentException("Autorisation inattendue.");
   runOnUiThread(()->{
    if(isDestroyed()||isFinishing()||!button.isAttachedToWindow()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(this)){finishPub24(button,result,"Test annulé.");return;}
    result.setText("Autorisation obtenue. Chargement de l’annonce test…");
    RewardedAd.load(this,COMMERCIAL_REWARD_UNIT,request,new RewardedAdLoadCallback(){
     @Override public void onAdFailedToLoad(LoadAdError e){finishPub24(button,result,"Chargement impossible ("+e.getCode()+"). Autorisation valable 30 minutes.");}
     @Override public void onAdLoaded(RewardedAd ad){
      if(isDestroyed()||isFinishing()||!button.isAttachedToWindow()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(MainActivity.this)){finishPub24(button,result,"Test annulé.");return;}
      new android.app.AlertDialog.Builder(MainActivity.this).setTitle("Validation commerciale 6D38E").setMessage("Vérifiez la mention Annonce test. Si elle est absente, fermez immédiatement sans interaction.").setNegativeButton("Annuler",(d,w)->finishPub24(button,result,"Test annulé.")).setOnCancelListener(d->finishPub24(button,result,"Test annulé.")).setPositiveButton("Afficher",(d,w)->{
       if(isDestroyed()||isFinishing()||!button.isAttachedToWindow()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(MainActivity.this)){finishPub24(button,result,"Test annulé.");return;}
       rewardShowing=true;rewardPreparing=false;final boolean[] earned={false};
       ad.setServerSideVerificationOptions(new ServerSideVerificationOptions.Builder().setUserId(uid).setCustomData(nonce).build());
       ad.setFullScreenContentCallback(new FullScreenContentCallback(){
        @Override public void onAdDismissedFullScreenContent(){rewardShowing=false;finishPub24(button,result,earned[0]?"Récompense locale reçue. Actualisez le compteur de validation.":"Annonce fermée. Aucune récompense locale reçue.");}
        @Override public void onAdFailedToShowFullScreenContent(AdError e){rewardShowing=false;finishPub24(button,result,"Affichage impossible.");}
       });
       ad.show(MainActivity.this,item->{earned[0]=true;result.setText("Récompense locale reçue. Validation serveur en attente.");});
      }).show();
     }
    });
   });
  }catch(Exception e){String m=e instanceof IllegalArgumentException?e.getMessage():"Connexion indisponible. Autorisation éventuellement en attente.";runOnUiThread(()->finishPub24(button,result,m));}}).start();
 }
 private void validationStatus38(android.widget.Button button,android.widget.TextView result){
  button.setEnabled(false);
  new Thread(()->{String msg;try{
   String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException();
   org.json.JSONObject r=individualHttp(t,"","status","",false,"pub-validation-6D38C.php");
   if(r.optInt("http_status")==200 && "validation_isolee".equals(r.optString("mode")) && !r.optBoolean("attribution_commerciale_active",true) && r.optInt("recompenses_validation",-1)>=0)msg="Récompenses de validation : "+r.optInt("recompenses_validation")+"\nAutorisations en attente : "+r.optInt("autorisations_en_attente")+"\nMonétisation réelle : désactivée.";
   else msg="HTTP "+r.optInt("http_status")+" : "+r.optString("error","Réponse inattendue");
  }catch(Exception e){msg="Validation indisponible.";}final String m=msg;runOnUiThread(()->{if(!isDestroyed()){button.setEnabled(true);result.setText(m);}});}).start();
 }
 private void testPub6D24(android.widget.Button button,android.widget.TextView result,android.widget.TextView accountStatus){
  if(!BuildConfig.DEBUG||isDestroyed()||isFinishing()||rewardPreparing||rewardShowing)return;
  if(!adsStarted||!adsPermitted()){result.setText("SDK ou consentement indisponible.");return;}
  final int generation=adGeneration;AdRequest request=new AdRequest.Builder().build();
  if(!request.isTestDevice(this)){result.setText("Appareil non reconnu en mode test : aucune annonce demandée.");return;}
  rewardPreparing=true;button.setEnabled(false);result.setText("Autorisation sécurisée en cours…");
  new Thread(()->{try{
   String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException("Compte individuel requis.");
   org.json.JSONObject r=individualHttp(t,"","prepare","",false,"pub-individuelle-6D23.php");
   if(r.optInt("http_status")!=200)throw new IllegalArgumentException("HTTP "+r.optInt("http_status")+" : "+r.optString("error","Autorisation refusée"));
   String uid=r.optString("user_id"),nonce=r.optString("custom_data");
   if(!"test_isole".equals(r.optString("mode"))||r.optBoolean("credits_commerciaux_actifs",true)||r.optInt("credits_attribues",-1)!=0||r.optBoolean("gemini_called",true)||!uid.matches("b6_[a-f0-9]{32}")||!nonce.matches("[a-f0-9]{64}")||r.optInt("validite_secondes")!=1800||r.optInt("autorisations_en_attente")!=1)throw new IllegalArgumentException("Autorisation inattendue.");
   runOnUiThread(()->{
    if(isDestroyed()||isFinishing()||!button.isAttachedToWindow()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(this)){finishPub24(button,result,"Test annulé.");return;}
    result.setText("Autorisation obtenue. Chargement de l’annonce test…");
    RewardedAd.load(this,"ca-app-pub-6133833109928352/9571442997",request,new RewardedAdLoadCallback(){
     @Override public void onAdFailedToLoad(LoadAdError e){finishPub24(button,result,"Chargement impossible ("+e.getCode()+"). Autorisation valable 30 minutes.");}
     @Override public void onAdLoaded(RewardedAd ad){
      if(isDestroyed()||isFinishing()||!button.isAttachedToWindow()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(MainActivity.this)){finishPub24(button,result,"Test annulé.");return;}
      new android.app.AlertDialog.Builder(MainActivity.this).setTitle("Publicité de test 6D24").setMessage("Vérifiez la mention Annonce test. Si elle est absente, fermez immédiatement sans interaction.").setNegativeButton("Annuler",(d,w)->finishPub24(button,result,"Test annulé.")).setOnCancelListener(d->finishPub24(button,result,"Test annulé.")).setPositiveButton("Afficher",(d,w)->{
       if(isDestroyed()||isFinishing()||!button.isAttachedToWindow()||generation!=adGeneration||!adsPermitted()||!request.isTestDevice(MainActivity.this)){finishPub24(button,result,"Test annulé.");return;}
       rewardShowing=true;rewardPreparing=false;final boolean[] earned={false};
       ad.setServerSideVerificationOptions(new ServerSideVerificationOptions.Builder().setUserId(uid).setCustomData(nonce).build());
       ad.setFullScreenContentCallback(new FullScreenContentCallback(){
        @Override public void onAdDismissedFullScreenContent(){rewardShowing=false;finishPub24(button,result,earned[0]?"Récompense locale reçue. Vérification automatique du solde serveur en cours.":"Annonce fermée. Aucune récompense locale reçue.");if(earned[0]){android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());for(long delay:new long[]{3000,12000,30000,60000})handler.postDelayed(()->{if(!isDestroyed()&&!isFinishing()&&accountStatus.isAttachedToWindow()&&!individualBusy)individualRequest("",accountStatus);},delay);}}
        @Override public void onAdFailedToShowFullScreenContent(AdError e){rewardShowing=false;finishPub24(button,result,"Affichage impossible.");}
       });
       ad.show(MainActivity.this,item->{earned[0]=true;result.setText("Récompense locale reçue. Validation serveur en attente.");});
      }).show();
     }
    });
   });
  }catch(Exception e){String m=e instanceof IllegalArgumentException?e.getMessage():"Connexion indisponible. Autorisation éventuellement en attente.";runOnUiThread(()->finishPub24(button,result,m));}}).start();
 }
 private void finishPub24(android.widget.Button button,android.widget.TextView result,String message){rewardPreparing=false;if(!isDestroyed()){button.setEnabled(true);result.setText(message);}}


 private void individualAnalyse(String question,boolean deep,android.widget.TextView answer,android.widget.TextView status){
  if(aiBlocked()){answer.setText(AI_BLOCKED_MESSAGE);return;}if(betaBusy){answer.setText("Analyse déjà en cours.");return;}betaBusy=true;answer.setText("Analyse en cours…");
  new Thread(()->{String msg;try{String t=deviceSecret(false);if(!validBetaToken(t))msg="Activez votre compte individuel.";else{org.json.JSONObject r=individualHttp(t,"","analyse",question,deep);msg=r.optInt("http_status")==200?r.optString("analyse")+"\n\nSource du crédit : "+r.optString("source_credit","inconnue")+"\nDurée serveur : "+r.optDouble("duree_secondes")+" s":"HTTP "+r.optInt("http_status")+" : "+r.optString("error","Erreur serveur");}}catch(Exception e){msg="Connexion interrompue ou réponse invalide. Vérifiez votre quota avant de relancer.";}final String m=msg;runOnUiThread(()->{betaBusy=false;if(!isDestroyed()){answer.setText(m);individualRequest("",status);answer.post(()->{android.view.ViewParent p=answer.getParent();if(p instanceof android.widget.LinearLayout&&p.getParent() instanceof android.widget.ScrollView)((android.widget.ScrollView)p.getParent()).smoothScrollTo(0,answer.getTop());});}});}).start();
 }
 private String betaToken="";
 private boolean saveBetaToken(String value){
  if(!validBetaToken(value))return false;
  try {javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");c.init(javax.crypto.Cipher.ENCRYPT_MODE,storageKey(true));
   String iv=android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP);
   String data=android.util.Base64.encodeToString(c.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
   return getSharedPreferences("beta_private",MODE_PRIVATE).edit().putString("encrypted",iv+":"+data).commit();
  }catch(Exception e){return false;}
 }
 private String loadBetaToken(){
  try {String value=getSharedPreferences("beta_private",MODE_PRIVATE).getString("encrypted","");if(value.isEmpty())return "";
   String[] p=value.split(":",2);javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");c.init(javax.crypto.Cipher.DECRYPT_MODE,storageKey(false),new javax.crypto.spec.GCMParameterSpec(128,android.util.Base64.decode(p[0],android.util.Base64.NO_WRAP)));
   String t=new String(c.doFinal(android.util.Base64.decode(p[1],android.util.Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);return validBetaToken(t)?t:"";
  }catch(Exception e){return "";}
 }

 private boolean betaBusy=false;
 private static boolean validBetaToken(String value){
  if(value==null || !value.matches("[A-Za-z0-9+/]{43}=")) return false;
  try { return android.util.Base64.decode(value,android.util.Base64.NO_WRAP).length==32; }
  catch(IllegalArgumentException e){return false;}
 }
 private void betaDialog(){
  android.widget.LinearLayout panel=new android.widget.LinearLayout(this);panel.setOrientation(1);panel.setPadding(24,12,24,12);
  android.widget.EditText token=new android.widget.EditText(this);token.setHint("Jeton Android bêta (pas le jeton pilote)");token.setSingleLine(true);token.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);token.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());token.setText(betaToken.isEmpty()?loadBetaToken():betaToken);panel.addView(token);
  android.widget.TextView tokenInfo=new android.widget.TextView(this);panel.addView(tokenInfo);
  android.widget.Button erase=new android.widget.Button(this);erase.setText("Effacer le jeton");panel.addView(erase);
  erase.setOnClickListener(v->{betaToken="";getSharedPreferences("beta_private",MODE_PRIVATE).edit().remove("encrypted").apply();token.setText("");token.requestFocus();quotaMessage("le service IA : jeton à configurer");});
  android.widget.EditText question=new android.widget.EditText(this);question.setHint("Question astrologique, sans données personnelles");question.setMinLines(2);panel.addView(question);
  android.widget.CheckBox deep=new android.widget.CheckBox(this);deep.setText("Analyse approfondie");panel.addView(deep);
  android.widget.TextView result=new android.widget.TextView(this);result.setTextIsSelectable(true);panel.addView(result);
  android.widget.Button status=new android.widget.Button(this);status.setText("Consulter mon quota");panel.addView(status);
  android.widget.Button analyse=new android.widget.Button(this);analyse.setText("Analyser via notre service IA");panel.addView(analyse);
  Runnable refreshToken=()->{
   String value=token.getText().toString().trim();boolean valid=validBetaToken(value);
   tokenInfo.setText(value.length()+" / 44 caractères — "+(valid?"format correct":"format incorrect"));
   tokenInfo.setTextColor(valid?0xff16743a:0xffb00020);
   status.setEnabled(valid);analyse.setEnabled(valid);
  };
  token.addTextChangedListener(new android.text.TextWatcher(){
   @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   @Override public void onTextChanged(CharSequence s,int start,int before,int count){refreshToken.run();}
   @Override public void afterTextChanged(android.text.Editable e){}
  });
  refreshToken.run();
  android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(panel);
  status.setOnClickListener(v->{betaToken=token.getText().toString().trim();saveBetaToken(betaToken);betaRequest("status","",false,result);});
  analyse.setOnClickListener(v->{betaToken=token.getText().toString().trim();saveBetaToken(betaToken);String q=question.getText().toString().trim();if(q.isEmpty()){result.setText("Saisissez une question.");return;}new android.app.AlertDialog.Builder(this).setMessage("Votre question sera transmise via notre serveur au prestataire IA externe pour produire votre réponse. Un crédit est nécessaire. Ne saisissez pas de données personnelles. Confirmer l’envoi ?").setNegativeButton("Annuler",null).setPositiveButton("Continuer",(d,w)->betaRequest("analyse",q,deep.isChecked(),result)).show();});
  new android.app.AlertDialog.Builder(this).setTitle("Éric IA — bêta privée le service IA (bêta 5)").setView(scroll).setPositiveButton("Fermer",null).show();
 }
 private org.json.JSONObject betaCall(String token,String action,String question,boolean deep) throws Exception {if("analyse".equals(action)&&aiBlocked())throw new IllegalArgumentException(AI_BLOCKED_MESSAGE);return betaHttp(token,action,question,deep,"android-beta.php");}
 private org.json.JSONObject betaHttp(String token,String action,String question,boolean deep,String endpoint) throws Exception {
  if(!endpoint.equals("android-beta.php")&&!endpoint.equals("android-pub.php"))throw new java.io.IOException();
  javax.net.ssl.HttpsURLConnection c=null;
  try {
   c=(javax.net.ssl.HttpsURLConnection)new java.net.URL("https://astres.jeboost.com/api/"+endpoint).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(45000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("X-Astres-Beta-Token",token);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
   String body="action="+action+"&mode="+(deep?"approfondi":"rapide")+"&question="+java.net.URLEncoder.encode(question,"UTF-8");try(java.io.OutputStream o=c.getOutputStream()){o.write(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   int code=c.getResponseCode();
   try(java.io.InputStream in=code==200?c.getInputStream():c.getErrorStream();java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream()){
    if(in==null)throw new java.io.IOException();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){o.write(b,0,n);if(o.size()>100000)throw new java.io.IOException();}
    org.json.JSONObject r=new org.json.JSONObject(o.toString("UTF-8"));r.put("http_status",code);return r;
   }
  }finally{if(c!=null)c.disconnect();}
 }
 private void betaRequest(String action,String question,boolean deep,android.widget.TextView result){
  if("analyse".equals(action)&&aiBlocked()){result.setText(AI_BLOCKED_MESSAGE);return;}if(betaBusy)return;final String token=betaToken;if(!validBetaToken(token)){result.setText("Jeton Android invalide.");return;}
  betaBusy=true;result.setText("Connexion en cours…");
  new Thread(()->{String message;try{org.json.JSONObject r=betaCall(token,action,question,deep);int code=r.optInt("http_status");message=code!=200?"HTTP "+code+" : "+r.optString("error","Erreur serveur"):action.equals("status")?"Analyse gratuite : "+(r.optBoolean("gratuit_disponible")?"disponible":"utilisée")+"\nCrédits vérifiés : "+r.optInt("credits_verifies_disponibles"):r.optString("analyse")+"\n\nSource du crédit : "+r.optString("source_credit","inconnue")+"\nDurée serveur : "+r.optDouble("duree_secondes")+" s";}catch(Exception e){message="Connexion impossible ou réponse invalide.";}final String m=message;runOnUiThread(()->{betaBusy=false;if(!isDestroyed()){result.setText(m);refreshQuota();result.post(()->{android.view.ViewParent p=result.getParent();if(p instanceof android.widget.LinearLayout && p.getParent() instanceof android.widget.ScrollView)((android.widget.ScrollView)p.getParent()).smoothScrollTo(0,result.getTop());});}});}).start();
 }
 // 6D402B1 — données enregistrées dans cette installation Android.
 // Liste explicite : ne jamais exporter ni effacer les préférences d'authentification,
 // le compte, les crédits, les paramètres de confidentialité ou les données UMP.
 private final Object localDataLock=new Object();
 private int localDataGeneration=0;
 private boolean dataExportBusy=false;
 private static final int EXPORT_LOCAL_DATA=742;
 private static final String DATA_CONTACT="ecordier75@gmail.com";
 private void dataNotice(String title,String message){
  if(!isFinishing()&&!isDestroyed())new android.app.AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("Fermer",null).show();
 }
 private void personalDataCenter(){
  if(isFinishing()||isDestroyed())return;
  new android.app.AlertDialog.Builder(this).setTitle("Mes données")
   .setItems(new String[]{"Exporter mes données locales","Effacer mes données locales","Confidentialité et données du compte"},(d,w)->{
    if(w==0)confirmLocalExport();else if(w==1)confirmLocalErase();else showDataContact();
   }).setNegativeButton("Fermer",null).show();
 }
 private void confirmLocalExport(){
  if(dataExportBusy){dataNotice("Exportation","Une exportation est déjà en cours.");return;}
  new android.app.AlertDialog.Builder(this).setTitle("Exporter mes données locales")
   .setMessage("Le fichier JSON contiendra les thèmes enregistrés, les entrées du journal et les grands cycles sauvegardés sur cet appareil. Il n’inclura ni les données du compte conservées sur le serveur, ni les résultats non enregistrés, ni les secrets de connexion.\n\nCe fichier n’est pas chiffré : choisissez un emplacement sûr.")
   .setNegativeButton("Annuler",null).setPositiveButton("Choisir un fichier",(d,w)->{
    android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
    intent.setType("application/json");
    intent.putExtra(android.content.Intent.EXTRA_TITLE,"Les-Astres-Eric-mes-donnees.json");
    try{dataExportBusy=true;startActivityForResult(intent,EXPORT_LOCAL_DATA);}
    catch(Exception e){dataExportBusy=false;dataNotice("Exportation impossible","Le sélecteur de fichiers n’est pas disponible.");}
   }).show();
 }
 private org.json.JSONObject localDataSnapshot() throws org.json.JSONException {
  synchronized(localDataLock){
   org.json.JSONObject data=new org.json.JSONObject();
   data.put("format","Les Astres d’Éric — données locales");
   data.put("version_format",1);
   data.put("exporte_le_utc",java.time.Instant.now().toString());
   data.put("themes_enregistres",new org.json.JSONArray(getSharedPreferences("birth_profiles",MODE_PRIVATE).getString("profiles","[]")));
   data.put("journal",new org.json.JSONArray(getSharedPreferences("astro_journal",MODE_PRIVATE).getString("entries","[]")));
   String cycles=getSharedPreferences("cycle_cache_private",MODE_PRIVATE).getString("last","");
   data.put("grands_cycles_sauvegardes",cycles.isEmpty()?org.json.JSONObject.NULL:new org.json.JSONObject(cycles));
   return data;
  }
 }
 private void writeLocalExport(android.net.Uri uri){
  dataExportBusy=true;
  new Thread(()->{
   boolean success=false;
   try{
    byte[] bytes=localDataSnapshot().toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
     if(out==null)throw new java.io.IOException();
     out.write(bytes);
    }
    success=true;
   }catch(Exception e){/* Ne jamais journaliser de données personnelles. */}
   final boolean ok=success;
   runOnUiThread(()->{
    dataExportBusy=false;
    dataNotice(ok?"Exportation terminée":"Exportation impossible",ok?
     "Le fichier JSON a été enregistré à l’emplacement choisi. Conservez-le en lieu sûr.":
     "Le fichier n’a pas pu être enregistré intégralement. Supprimez tout fichier incomplet éventuel et réessayez.");
   });
  }).start();
 }
 private void confirmLocalErase(){
  if(betaBusy||dataExportBusy){dataNotice("Opération en cours","Attendez la fin de l’analyse ou de l’exportation avant d’effacer les données.");return;}
  new android.app.AlertDialog.Builder(this).setTitle("Effacer mes données locales ?")
   .setMessage("Cette action effacera définitivement tous les thèmes enregistrés, les entrées du journal et les grands cycles sauvegardés dans l’application. Les saisies et résultats en cours seront réinitialisés.\n\nVotre compte, vos crédits et vos choix de confidentialité seront conservés. Les données du serveur et les fichiers déjà exportés (JSON, PDF, images…) ne seront pas supprimés.\n\nSi vous souhaitez garder une copie, exportez vos données avant de continuer.")
   .setNegativeButton("Annuler",null).setPositiveButton("Effacer",(d,w)->eraseLocalData()).show();
 }
 private void eraseLocalData(){
  if(betaBusy||dataExportBusy||isFinishing()||isDestroyed()){dataNotice("Opération en cours","Réessayez après la fin des opérations en cours.");return;}
  boolean ok=true;
  synchronized(localDataLock){
   // Invalider les écritures de l'ancienne page, même si un calcul local se termine.
   localDataGeneration++;
   String[][] entries={{"birth_profiles","profiles"},{"astro_journal","entries"},{"cycle_cache_private","last"}};
   for(String[] entry:entries){
    try{if(!getSharedPreferences(entry[0],MODE_PRIVATE).edit().remove(entry[1]).commit())ok=false;}
    catch(Exception e){ok=false;}
   }
  }
  // Une nouvelle WebView évite de conserver les formulaires, les résultats et le
  // chat non enregistré en mémoire. La bannière et l'état UMP restent en place.
  WebView old=web;
  LinearLayout parent=(LinearLayout)old.getParent();
  int index=parent.indexOfChild(old);
  old.stopLoading();old.removeJavascriptInterface("AstresAndroid");
  parent.removeView(old);old.destroy();
  web=createAstresWebView();
  parent.addView(web,index,new LinearLayout.LayoutParams(-1,0,1));
  web.loadUrl("file:///android_asset/index.html");
  dataNotice(ok?"Données locales effacées":"Effacement incomplet",ok?
   "Les thèmes enregistrés, le journal et les cycles sauvegardés ont été effacés. Votre compte, vos crédits et vos choix de confidentialité sont conservés.":
   "Certaines données n’ont pas pu être effacées. Vérifiez les thèmes, le journal et les cycles sauvegardés, puis réessayez.");
 }
 private void showDataContact(){
  new android.app.AlertDialog.Builder(this).setTitle("Confidentialité et données du compte")
   .setMessage("Pour demander l’accès à vos données du serveur, leur rectification ou la suppression de votre compte, contactez Éric Cordier :\n"+DATA_CONTACT+"\n\nN’envoyez jamais de jeton ou de clé de connexion. La demande sera traitée séparément ; aucune suppression du compte n’a lieu en ouvrant votre messagerie.")
   .setNegativeButton("Fermer",null).setNeutralButton("Politique de confidentialité",(d,w)->{
    try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://astres.jeboost.com/confidentialite.html")));}
    catch(Exception e){dataNotice("Politique de confidentialité","Consultez https://astres.jeboost.com/confidentialite.html dans votre navigateur.");}
   }).setPositiveButton("Écrire un e-mail",(d,w)->{
    android.net.Uri uri=android.net.Uri.parse("mailto:"+DATA_CONTACT+"?subject="+android.net.Uri.encode("Les Astres d’Éric — demande relative à mes données"));
    try{startActivity(new android.content.Intent(android.content.Intent.ACTION_SENDTO,uri));}
    catch(Exception e){dataNotice("Contact","Aucune messagerie disponible. Écrivez à "+DATA_CONTACT+".");}
   }).show();
 }

 private byte[] studioPng;
 @Override protected void onActivityResult(int requestCode,int resultCode,android.content.Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(requestCode==EXPORT_LOCAL_DATA){
   dataExportBusy=false;
   if(resultCode==RESULT_OK&&data!=null&&data.getData()!=null)writeLocalExport(data.getData());
   return;
  }
  if(requestCode!=741)return;
  byte[] bytes=studioPng;studioPng=null;
  if(resultCode!=RESULT_OK||data==null||data.getData()==null||bytes==null)return;
  try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new java.io.IOException();out.write(bytes);android.widget.Toast.makeText(this,"PNG enregistré",android.widget.Toast.LENGTH_LONG).show();}catch(Exception e){android.widget.Toast.makeText(this,"Enregistrement impossible",android.widget.Toast.LENGTH_LONG).show();}
 }

 private WebView createAstresWebView(){
  WebView web = new WebView(this);
  web.setBackgroundColor(0xff071324);
  web.getSettings().setJavaScriptEnabled(true);
  web.getSettings().setAllowFileAccess(true); // Required for bundled android_asset resources
  web.getSettings().setAllowFileAccessFromFileURLs(false);
  web.getSettings().setAllowUniversalAccessFromFileURLs(false);
  web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  web.getSettings().setAllowContentAccess(false);
  web.getSettings().setDomStorageEnabled(false);
  web.getSettings().setJavaScriptCanOpenWindowsAutomatically(false);
  web.setWebViewClient(new WebViewClient() {
   @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
    String url = request.getUrl().toString();
    if (url.equals("file:///android_asset/manuel-interne")) { showManual(); return true; }
    if (url.equals("https://aistudio.google.com/apikey") || url.equals("https://github.com/ecordier75-cell/astro/blob/HEAD/Manuel_Les_Astres_Eric_2.17.11.pdf")) {
     try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))); } catch (android.content.ActivityNotFoundException e) { android.widget.Toast.makeText(MainActivity.this, "Aucun navigateur disponible. Ouvrez le lien dans votre navigateur.", android.widget.Toast.LENGTH_LONG).show(); }
     return true;
    }
    return !url.startsWith("file:///android_asset/");
   }
   @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
    if (url.equals("file:///android_asset/manuel-interne")) { showManual(); return true; }
    if (url.equals("https://aistudio.google.com/apikey") || url.equals("https://github.com/ecordier75-cell/astro/blob/HEAD/Manuel_Les_Astres_Eric_2.17.11.pdf")) {
     try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))); } catch (android.content.ActivityNotFoundException e) { android.widget.Toast.makeText(MainActivity.this, "Aucun navigateur disponible. Ouvrez le lien dans votre navigateur.", android.widget.Toast.LENGTH_LONG).show(); }
     return true;
    }
    return !url.startsWith("file:///android_asset/");
   }
  });
  web.setWebChromeClient(new WebChromeClient());
  web.addJavascriptInterface(new Bridge(), "AstresAndroid");
  return web;
 }
 @Override public void onCreate(Bundle state) {
  super.onCreate(state);
  web=createAstresWebView();
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
  layout.addView(web,new LinearLayout.LayoutParams(-1,0,1));
  adSlot=new FrameLayout(this);adSlot.setVisibility(android.view.View.GONE);
  layout.addView(adSlot,new LinearLayout.LayoutParams(-1,-2));setContentView(layout);
  setupAds();
  web.loadUrl("file:///android_asset/index.html");
 }
 private void showManual() {
  android.graphics.pdf.PdfRenderer renderer = null;
  try {
   java.io.File file = new java.io.File(getCacheDir(), "manuel.pdf");
   try (java.io.InputStream in = getAssets().open("Manuel_Les_Astres_Eric_3.1.pdf"); java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
    byte[] buf = new byte[8192]; int n; while ((n=in.read(buf))!=-1) out.write(buf,0,n);
   }
   renderer = new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY));
   final android.graphics.pdf.PdfRenderer pdf = renderer;
   android.app.Dialog dialog = new android.app.Dialog(this);
   android.widget.LinearLayout root = new android.widget.LinearLayout(this); root.setOrientation(1); root.setBackgroundColor(0xff12243a);
   android.widget.Button close = new android.widget.Button(this); close.setText("Fermer le manuel"); root.addView(close); close.setOnClickListener(v -> dialog.dismiss());
   android.widget.LinearLayout bar = new android.widget.LinearLayout(this);
   android.widget.Button prev = new android.widget.Button(this), next = new android.widget.Button(this);
   prev.setText("Précédente"); next.setText("Suivante");
   android.widget.TextView label = new android.widget.TextView(this); label.setTextColor(0xffffffff); label.setGravity(17);
   bar.addView(prev,new android.widget.LinearLayout.LayoutParams(0,-2,1)); bar.addView(label,new android.widget.LinearLayout.LayoutParams(0,-1,1)); bar.addView(next,new android.widget.LinearLayout.LayoutParams(0,-2,1)); root.addView(bar);
   android.widget.LinearLayout zoomBar=new android.widget.LinearLayout(this);
   android.widget.Button minus=new android.widget.Button(this), plus=new android.widget.Button(this);
   minus.setText("Zoom −");plus.setText("Zoom +");zoomBar.addView(minus,new android.widget.LinearLayout.LayoutParams(0,-2,1));zoomBar.addView(plus,new android.widget.LinearLayout.LayoutParams(0,-2,1));root.addView(zoomBar);
   WebView page=new WebView(this);page.getSettings().setJavaScriptEnabled(false);page.getSettings().setAllowFileAccess(false);page.getSettings().setAllowContentAccess(false);page.getSettings().setSupportZoom(true);page.getSettings().setBuiltInZoomControls(true);page.getSettings().setDisplayZoomControls(false);page.getSettings().setUseWideViewPort(true);page.getSettings().setLoadWithOverviewMode(true);root.addView(page,new android.widget.LinearLayout.LayoutParams(-1,0,1));
   minus.setOnClickListener(v->page.zoomOut());plus.setOnClickListener(v->page.zoomIn());
   final int[] index={0};
   Runnable render = () -> {
    try (android.graphics.pdf.PdfRenderer.Page pg = pdf.openPage(index[0])) {
     int width = Math.min(2400, Math.max(1600,getResources().getDisplayMetrics().widthPixels*2)); int height = Math.round(width*(float)pg.getHeight()/pg.getWidth());
     android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xffffffff); pg.render(b,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
     java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes);b.recycle();
     page.loadDataWithBaseURL(null,"<html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1, maximum-scale=5, user-scalable=yes\"></head><body style=\"margin:0\"><img style=\"width:100%;height:auto\" src=\"data:image/png;base64,"+android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP)+"\"></body></html>","text/html","UTF-8",null);
     label.setText((index[0]+1)+" / "+pdf.getPageCount()); prev.setEnabled(index[0]>0); next.setEnabled(index[0]+1<pdf.getPageCount());
    } catch(Exception e) { android.widget.Toast.makeText(this,"Page illisible",android.widget.Toast.LENGTH_LONG).show(); }
   };
   prev.setOnClickListener(v->{if(index[0]>0){index[0]--;render.run();}}); next.setOnClickListener(v->{if(index[0]+1<pdf.getPageCount()){index[0]++;render.run();}});
   dialog.setContentView(root); dialog.setOnDismissListener(d->{page.destroy();pdf.close();}); dialog.show(); dialog.getWindow().setLayout(-1,-1); render.run();
  } catch(Exception e) { if(renderer!=null)try{renderer.close();}catch(Exception ignored){} android.widget.Toast.makeText(this,"Manuel indisponible : vérifiez le PDF dans assets.",android.widget.Toast.LENGTH_LONG).show(); }
 }
 private static final String KEY_ALIAS = "astres_gemini_v1";
 private javax.crypto.SecretKey storageKey(boolean create) throws Exception {
  java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
  if(ks.containsAlias(KEY_ALIAS)) return (javax.crypto.SecretKey)ks.getKey(KEY_ALIAS,null);
  if(!create) throw new java.security.KeyStoreException("Missing key");
  javax.crypto.KeyGenerator gen=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
  gen.init(new android.security.keystore.KeyGenParameterSpec.Builder(KEY_ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return gen.generateKey();
 }
 public class Bridge {
  private final int dataGeneration=localDataGeneration;
  @JavascriptInterface public void openPersonalData(){runOnUiThread(()->{if(dataGeneration==localDataGeneration)personalDataCenter();});}
  @android.webkit.JavascriptInterface public void hideCityKeyboard() {
   runOnUiThread(() -> {
    android.view.View focused = getCurrentFocus();
    if (focused != null) {
     android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
     if (imm != null) imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
    }
   });
  }
  @JavascriptInterface public String loadCycleCache(){try{return getSharedPreferences("cycle_cache_private",MODE_PRIVATE).getString("last","");}catch(Exception e){return "";}}
  @JavascriptInterface public boolean saveCycleCache(String value){if(value==null||value.length()>2000000)return false;try{org.json.JSONObject obj=new org.json.JSONObject(value);if(!obj.has("key")||!obj.has("data"))return false;synchronized(localDataLock){return dataGeneration==localDataGeneration&&getSharedPreferences("cycle_cache_private",MODE_PRIVATE).edit().putString("last",value).commit();}}catch(Exception e){return false;}}
  @JavascriptInterface public boolean clearCycleCache(){try{synchronized(localDataLock){return dataGeneration==localDataGeneration&&getSharedPreferences("cycle_cache_private",MODE_PRIVATE).edit().remove("last").commit();}}catch(Exception e){return false;}}

  @JavascriptInterface public void copyForecast(String text){if(text==null||text.length()>2000000)return;runOnUiThread(()->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("Prévisions",text));});}
  @JavascriptInterface public void shareForecast(String text){if(text==null||text.length()>400000)return;runOnUiThread(()->{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(android.content.Intent.EXTRA_TEXT,text);startActivity(android.content.Intent.createChooser(intent,"Partager les prévisions"));});}
  @JavascriptInterface public void openIndividual(){runOnUiThread(()->individualDialog());}
  @JavascriptInterface public void refreshIndividual(){runOnUiThread(()->{individualRequest("",null);refreshIndividualPub();});}
  @JavascriptInterface public void simulateRewardFlow(){runOnUiThread(()->{
   if(!BuildConfig.DEBUG || isDestroyed())return;
   final String t=loadBetaToken();
   if(!validBetaToken(t)){simulationMessage("Configurez le service IA avant le test.");return;}
   if(simulationBusy)return;simulationBusy=true;simulationMessage("Simulation isolée en cours…");
   new Thread(()->{String msg;try{
    org.json.JSONObject r=betaHttp(t,"selftest","",false,"android-pub.php");
    if(r.optInt("http_status")!=200 || !r.optBoolean("simulation_ok"))msg="Simulation non validée (HTTP "+r.optInt("http_status")+").";
    else msg="Simulation réussie : +1 crédit fictif, doublon refusé, crédit consommé une seule fois. Solde réel inchangé. Aucun appel IA.";
   }catch(Exception e){msg="Simulation indisponible : vérifiez la connexion et le fichier serveur bêta 5.";}
   final String m=msg;runOnUiThread(()->{simulationBusy=false;if(!isDestroyed()){simulationMessage(m);refreshQuota();}});
   }).start();
  });}
  @JavascriptInterface public void refreshIonosQuota(){runOnUiThread(()->refreshQuota());}
  @JavascriptInterface public boolean hasBetaToken(){try{return validBetaToken(deviceSecret(false));}catch(Exception e){return false;}}
  @JavascriptInterface public void ionos(String prompt,boolean deep,String id){
   if(!id.matches("[0-9]+"))return;
   runOnUiThread(()->{
    if(dataGeneration!=localDataGeneration)return;
    if(aiBlocked()){web.evaluateJavascript("window.receiveAstresIA("+id+","+org.json.JSONObject.quote("{\"error\":\""+AI_BLOCKED_MESSAGE+"\"}")+")",null);return;}
    if(betaBusy){web.evaluateJavascript("window.receiveAstresIA("+id+","+org.json.JSONObject.quote("{\"error\":\"Analyse déjà en cours.\"}")+")",null);return;}
    betaBusy=true;
    new Thread(()->{String raw;try{
     String t=deviceSecret(false);if(!validBetaToken(t))throw new IllegalArgumentException("Activez votre compte individuel avant de lancer une analyse.");
     if(prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>(deep&&(prompt.startsWith("CYCLES_6D399Z11\n")||prompt.startsWith("CYCLES_6D399Z12\n"))?32000:8000))throw new IllegalArgumentException("Données trop longues pour le service IA. Réduisez la période pour poursuivre.");
     org.json.JSONObject r=individualHttp(t,"","analyse",prompt,deep);if(r.optInt("http_status")!=200)raw=new org.json.JSONObject().put("error",r.optString("error","Service IA indisponible")).toString();
     else raw=new org.json.JSONObject().put("candidates",new org.json.JSONArray().put(new org.json.JSONObject().put("content",new org.json.JSONObject().put("parts",new org.json.JSONArray().put(new org.json.JSONObject().put("text",r.optString("analyse"))))))).toString();
    }catch(Exception e){try{raw=new org.json.JSONObject().put("error",e instanceof IllegalArgumentException?e.getMessage():"Connexion au service IA interrompue. Vérifiez votre quota avant de relancer.").toString();}catch(Exception ignored){raw="{}";}}
    final String response=raw;runOnUiThread(()->{betaBusy=false;if(!isDestroyed()){web.evaluateJavascript("window.receiveAstresIA("+id+","+org.json.JSONObject.quote(response)+")",null);individualRequest("",null);}});}).start();
   });
  }
  @JavascriptInterface public void openBeta(){runOnUiThread(()->betaDialog());}
  @JavascriptInterface public boolean isAdTest(){return BuildConfig.DEBUG;}
  @JavascriptInterface public void openManual(){runOnUiThread(()->showManual());}
  @JavascriptInterface public void simulateIndividualSpend(){runOnUiThread(()->simulationAction("sim_spend",""));}
  @JavascriptInterface public void checkRewardPreparation(){runOnUiThread(()->adMessage("Utilisez le bouton publicité de test dans Mon compte individuel."));}
  @JavascriptInterface public void testReward(){runOnUiThread(()->showReward());}
  @JavascriptInterface public void privacyAds(){runOnUiThread(()->privacyCenter());}
  @JavascriptInterface public boolean isAiBlocked(){return aiBlocked();}

  @JavascriptInterface public String loadJournal(){return getSharedPreferences("astro_journal",MODE_PRIVATE).getString("entries","[]");}
  @JavascriptInterface public boolean saveJournal(String value){if(value==null||value.length()>1000000)return false;try{new org.json.JSONArray(value);synchronized(localDataLock){return dataGeneration==localDataGeneration&&getSharedPreferences("astro_journal",MODE_PRIVATE).edit().putString("entries",value).commit();}}catch(Exception e){return false;}}

  @JavascriptInterface public void saveStudioPng(String data){
   if(data==null||!data.startsWith("data:image/png;base64,")||data.length()>16000000)return;
   try{byte[] bytes=android.util.Base64.decode(data.substring(22),android.util.Base64.DEFAULT);runOnUiThread(()->{studioPng=bytes;android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);intent.setType("image/png");intent.putExtra(android.content.Intent.EXTRA_TITLE,"Les-Astres-Eric.png");try{startActivityForResult(intent,741);}catch(Exception e){studioPng=null;android.widget.Toast.makeText(MainActivity.this,"Sélecteur de fichiers indisponible",android.widget.Toast.LENGTH_LONG).show();}});}catch(Exception e){}
  }

  private boolean saveApiKey(String value) {
   if(value==null || value.trim().isEmpty() || value.length()>512)return false;
   try {
    javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding"); c.init(javax.crypto.Cipher.ENCRYPT_MODE,storageKey(true));
    String iv=android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP);
    String data=android.util.Base64.encodeToString(c.doFinal(value.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
    return getSharedPreferences("gemini_private",MODE_PRIVATE).edit().putString("encrypted",iv+":"+data).commit();
   }catch(Exception e){return false;}
  }
  private String loadApiKey() {
   String value=getSharedPreferences("gemini_private",MODE_PRIVATE).getString("encrypted",null);
   if(value==null)return "";
   try {
    String[] parts=value.split(":",2);
    javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
    c.init(javax.crypto.Cipher.DECRYPT_MODE,storageKey(false),new javax.crypto.spec.GCMParameterSpec(128,android.util.Base64.decode(parts[0],android.util.Base64.NO_WRAP)));
    return new String(c.doFinal(android.util.Base64.decode(parts[1],android.util.Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);
   }catch(Exception e){return null;}
  }
  private boolean clearApiKey() {
   return getSharedPreferences("gemini_private",MODE_PRIVATE).edit().remove("encrypted").commit();
  }

  @JavascriptInterface public String loadProfiles() {
   return getSharedPreferences("birth_profiles", Context.MODE_PRIVATE).getString("profiles", "[]");
  }
  @JavascriptInterface public boolean saveProfiles(String value) {
   if(value == null || value.length()>500000) return false;
   try { org.json.JSONArray a=new org.json.JSONArray(value); if(a.length()>200)return false;
    synchronized(localDataLock){return dataGeneration==localDataGeneration&&getSharedPreferences("birth_profiles", Context.MODE_PRIVATE).edit().putString("profiles",a.toString()).commit();}
   } catch(Exception e){return false;}
  }

  @JavascriptInterface public void printPdf() { printPdfNamed("theme-astral"); }
  @JavascriptInterface public void printPdfNamed(String requestedName) {
   String clean = requestedName == null ? "" : requestedName.replaceAll("[^a-zA-Z0-9_-]", "-");
   final String name = clean.isEmpty() ? "Etude-astrologique" : clean.substring(0, Math.min(120, clean.length()));
   runOnUiThread(() -> {
    PrintManager manager = (PrintManager)getSystemService(Context.PRINT_SERVICE);
    manager.print(name, web.createPrintDocumentAdapter(name), new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build());
   });
  }
 }
 @Override public void onBackPressed() { if(web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
