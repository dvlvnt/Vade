package com.dvlvnt.vade.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dvlvnt.vade.data.Bill
import com.dvlvnt.vade.data.tl
import com.dvlvnt.vade.data.today
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.booleanOrNull
import java.time.LocalDate

/*
 * İnternetten borç sorgulama: odeme.com.tr sayfası uygulamanın içinde açılır.
 * Numara ve onay kutusu kendiliğinden dolar; "Borç Sorgula"ya kullanıcı basar
 * (sitenin güvenlik kontrolü gerçek dokunuşla geçer). Çıkan tablo okunur.
 * Sitenin ödeme/kart kısmına hiç girilmez.
 */

const val ODEME = "https://odeme.com.tr/fatura/"

/** Vade türü → sitedeki fatura türü sayfası */
fun qCat(cat: String) = when (cat) {
    "elektrik" -> "elektrik"; "su" -> "su"; "dogalgaz" -> "dogalgaz"
    "internet" -> "adsl"; "telefon" -> "gsm"; "kira" -> "kira"; "aidat" -> "aidat"
    else -> "diger"
}

/** Sık kullanılan kurumlar: tek dokunuşla seçilir */
data class Inst(val path: String, val name: String, val cat: String)
val KNOWN = listOf(
    Inst("elektrik/UEDAS", "Limak Uludağ Elektrik", "elektrik"),
    Inst("dogalgaz/CANAKKALEGAZ", "Aksa Çanakkale Doğalgaz", "dogalgaz"),
    Inst("su/BIGASU", "Biga Su", "su"),
)

data class QRow(val no: String, val due: LocalDate?, val amount: Double)
data class QResult(val rows: List<QRow>, val total: Double, val none: Boolean)

private fun parseDate(s: String): LocalDate? {
    val m = Regex("(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4})").find(s)
    if (m != null) return runCatching { LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt()) }.getOrNull()
    val i = Regex("(\\d{4})-(\\d{2})-(\\d{2})").find(s) ?: return null
    return runCatching { LocalDate.parse(i.value) }.getOrNull()
}

private fun parseResult(json: String): QResult? = runCatching {
    val o = Json.parseToJsonElement(json).jsonObject
    val rows = o["rows"]!!.jsonArray.map {
        val r = it.jsonObject
        QRow(r["no"]?.jsonPrimitive?.content ?: "", parseDate(r["due"]?.jsonPrimitive?.content ?: ""), r["amount"]!!.jsonPrimitive.doubleOrNull ?: 0.0)
    }.filter { it.amount > 0 }
    val total = o["total"]?.jsonPrimitive?.doubleOrNull ?: rows.sumOf { it.amount }
    QResult(rows, if (rows.isNotEmpty()) rows.sumOf { it.amount } else total, o["none"]?.jsonPrimitive?.booleanOrNull == true)
}.getOrNull()

/** Sayfaya enjekte edilen betik: alanları doldurur, düğmeyi gösterir, sonucu okuyup uygulamaya yollar */
private fun script(no: String): String {
    val n = no.replace("\\", "").replace("'", "")
    return """
(function(){
 if (window.__vade) return; window.__vade = true;
 var NO='$n';
 function vis(e){ return !!(e && (e.offsetWidth||e.offsetHeight||e.getClientRects().length)); }
 function arr(q){ return [].slice.call(document.querySelectorAll(q)); }
 function setVal(el,v){ var p=el.tagName=='SELECT'?HTMLSelectElement.prototype:HTMLInputElement.prototype; var d=Object.getOwnPropertyDescriptor(p,'value'); d.set.call(el,v);
   el.dispatchEvent(new Event('input',{bubbles:true})); el.dispatchEvent(new Event('change',{bubbles:true})); }
 function labelOf(c){ var t=''; if(c.id){ var l=document.querySelector('label[for="'+c.id+'"]'); if(l) t+=l.innerText; } var p=c.closest('label'); if(p) t+=p.innerText; if(c.parentElement) t+=c.parentElement.innerText; return t.toLowerCase(); }
 var filled=false;
 function fill(){
   arr('select').filter(vis).forEach(function(s){ if(s.selectedIndex>0) return; var o=[].slice.call(s.options);
     var keys=['sözleşme','sozlesme','abone','tesisat','müşteri','musteri','hizmet']; var pick=null;
     for(var i=0;i<keys.length&&!pick;i++){ pick=o.find(function(x){return x.text.toLowerCase().indexOf(keys[i])>=0;}); }
     if(!pick&&o.length>1) pick=o[1]; if(pick) setVal(s,pick.value); });
   var ins=arr('input').filter(function(i){ var t=(i.type||'text').toLowerCase(); var k=((i.placeholder||'')+' '+(i.name||'')+' '+(i.id||'')).toLowerCase();
     return vis(i) && ['text','number','tel','search',''].indexOf(t)>=0 && !/kurum|search|e-?posta|email|kart|card|cvv|ad soyad|telefon|gsm|cep/.test(k); });
   ins.sort(function(a,b){ function sc(i){ var k=((i.placeholder||'')+' '+(i.name||'')+' '+(i.id||'')).toLowerCase(); return /abone|sözleşme|sozlesme|tesisat|numara|no\b|hesap/.test(k)?0:1; } return sc(a)-sc(b); });
   if(ins.length){ if(ins[0].value!==NO) setVal(ins[0],NO); filled=true; }
   arr('input[type=checkbox]').forEach(function(c){ if(!c.checked && /kvkk|aydınlatma|aydinlatma|okudum/.test(labelOf(c))){ c.click(); if(!c.checked){ c.checked=true; c.dispatchEvent(new Event('change',{bubbles:true})); } } });
   var btn=arr('button,input[type=submit],a').filter(function(b){ return vis(b) && /borç sorgula|borc sorgula/i.test(b.innerText||b.value||''); })[0];
   if(btn && !btn.__v){ btn.__v=1; btn.scrollIntoView({block:'center'}); btn.style.outline='4px solid #FFE45C'; btn.style.outlineOffset='3px'; btn.style.boxShadow='0 0 0 8px rgba(255,228,92,.35)'; }
 }
 var tries=0; var ft=setInterval(function(){ fill(); if(++tries>25) clearInterval(ft); },400);
 document.addEventListener('click',function(e){ var t=e.target; var s=(t&&(t.innerText||t.value))||''; if(/sorgula/i.test(s)) { window.__q=Date.now(); VadeBridge.asked(); } },true);
 function num(s){ s=(s||'').replace(/[^\d.,]/g,''); if(!s) return null;
   if(s.indexOf(',')>=0 && s.lastIndexOf(',')>s.lastIndexOf('.')) s=s.replace(/\./g,'').replace(',','.'); else s=s.replace(/,/g,'');
   var v=parseFloat(s); return isNaN(v)?null:v; }
 function parse(){
   var rows=[];
   arr('table').forEach(function(t){ var h=t.innerText.toLowerCase(); if(h.indexOf('tutar')<0) return;
     var heads=[].slice.call(t.querySelectorAll('th')).map(function(x){return x.innerText.trim().toLowerCase();});
     var iDue=heads.findIndex(function(x){return x.indexOf('son ödeme')>=0||x.indexOf('tarih')>=0;});
     var iAmt=heads.findIndex(function(x){return x.indexOf('tutar')>=0;});
     var iNo=heads.findIndex(function(x){return x.indexOf('fatura no')>=0||x.indexOf('no')==0;});
     [].slice.call(t.querySelectorAll('tr')).forEach(function(tr){ var td=[].slice.call(tr.querySelectorAll('td')).map(function(x){return x.innerText.trim();});
       if(td.length<2) return; var a=num(td[iAmt>=0&&iAmt<td.length?iAmt:td.length-2]); if(a==null||a<=0) return;
       rows.push({no:iNo>=0&&iNo<td.length?td[iNo]:'', due:iDue>=0&&iDue<td.length?td[iDue]:'', amount:a}); });
   });
   var txt=document.body.innerText;
   var m=txt.match(/Toplam Tutar\s*:?\s*([\d.,]+)/i); var total=m?num(m[1]):null;
   var none=/borcunuz bulunma|borç bulunama|borc bulunama|kayıt bulunama|kayit bulunama|ödenmemiş fatura(nız)? bulunma|borcu bulunma/i.test(txt);
   return {rows:rows,total:total,none:none};
 }
 var last='';
 setInterval(function(){ var r=parse(); var j=JSON.stringify(r);
   var ready = r.rows.length>0 || (r.total&&r.total>0) || (window.__q && Date.now()-window.__q>4500 && (r.none || r.total===0));
   if(ready && j!==last){ last=j; VadeBridge.result(j); } },800);
})();
"""
}

/**
 * Sorgu penceresi. bills sırayla sorgulanır ("Hepsini sorgula"); her biri için sonuç onBill ile kaydedilir.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun QueryDialog(bills: List<Bill>, onBill: (Bill, QResult) -> Unit, onClose: () -> Unit) {
    if (bills.isEmpty()) { onClose(); return }
    var idx by remember { mutableIntStateOf(0) }
    val b = bills[idx.coerceIn(0, bills.lastIndex)]
    var result by remember(idx) { mutableStateOf<QResult?>(null) }
    var asked by remember(idx) { mutableStateOf(false) }
    var loading by remember(idx) { mutableStateOf(true) }
    var saved by remember(idx) { mutableStateOf(false) }
    val tick = haptic()
    BackHandler { onClose() }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(C.blueDeep)) {
            // üst çubuk
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Rounded.Close, "Kapat", onClick = onClose)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(b.name + if (bills.size > 1) "  ·  ${idx + 1}/${bills.size}" else "", style = T.h, color = Color.White, maxLines = 1)
                    Text((b.qName ?: "") + "  ·  " + (b.qNo ?: ""), style = T.small, color = C.onBlueMute, maxLines = 1)
                }
            }
            // ne yapacağını söyleyen şerit
            Text(
                when {
                    result != null -> "Sonuç okundu"
                    asked -> "Sonuç bekleniyor…"
                    loading -> "Sayfa açılıyor…"
                    else -> "Numara yazıldı. Sarı çerçeveli \"Borç Sorgula\"ya bas."
                },
                style = T.bodyB, color = C.ink, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(C.hl).padding(horizontal = 16.dp, vertical = 10.dp),
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = C.hl, trackColor = C.blueDeep)

            Box(Modifier.weight(1f).fillMaxWidth()) {
                key(idx) {
                    AndroidView(
                        factory = { c ->
                            WebView(c).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.setSupportZoom(false)
                                val main = Handler(Looper.getMainLooper())
                                addJavascriptInterface(object {
                                    @JavascriptInterface fun result(j: String) { main.post { parseResult(j)?.let { result = it } } }
                                    @JavascriptInterface fun asked() { main.post { asked = true } }
                                }, "VadeBridge")
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { loading = true }
                                    override fun onPageFinished(view: WebView, url: String?) {
                                        loading = false
                                        view.evaluateJavascript(script(b.qNo ?: ""), null)
                                    }
                                    // sitenin dışına çıkılmaz
                                    override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean =
                                        req.url.host?.endsWith("odeme.com.tr") != true
                                }
                                loadUrl(ODEME + (b.qPath ?: ""))
                            }
                        },
                        onRelease = { it.destroy() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // sonuç kartı
                val r = result
                androidx.compose.animation.AnimatedVisibility(r != null, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                    if (r != null) Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(C.paper)
                            .navigationBarsPadding().padding(20.dp),
                    ) {
                        if (r.rows.isEmpty() && (r.none || r.total == 0.0)) {
                            Text("BORÇ YOK", style = T.dotL, color = C.ok)
                            Text("${b.name} için ödenmemiş fatura görünmüyor.", style = T.body, color = C.ink, modifier = Modifier.padding(top = 4.dp))
                        } else {
                            Text(tl(r.total), style = T.dotL, color = C.ink)
                            Text("${r.rows.size.coerceAtLeast(1)} ödenmemiş fatura", style = T.small, color = C.mute)
                            r.rows.forEach { q -> Leader(q.due?.let { shortDay(it) + " " + it.year } ?: "Son ödeme ?", null, tl(q.amount), sub = q.no.takeIf { it.isNotBlank() }) }
                            r.rows.mapNotNull { it.due }.minOrNull()?.let { d ->
                                if (d.isBefore(today())) Text("Son ödeme tarihi geçmiş", style = T.bodyB, color = C.stamp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                        Gap(14.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!saved) InkBtn("Vade'ye kaydet", Modifier.weight(1f), color = C.ok) {
                                onBill(b, r); saved = true; tick(true)
                                if (idx < bills.lastIndex) idx++ else onClose()
                            }
                            if (idx < bills.lastIndex) InkBtn("Atla", Modifier.weight(0.6f), outline = true) { idx++ }
                        }
                        Text("Ödemeyi bu sayfadan yapma; İşCep'ten öde, sonra Vade'de \"ödendi\" işaretle.", style = T.small, color = C.mute, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }
    }
}

/**
 * Kurum seçici: sitenin fatura türü sayfası açılır, kurumuna dokununca sayfası yakalanır ve pencere kapanır.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PickInstDialog(cat: String, onPick: (path: String, name: String) -> Unit, onClose: () -> Unit) {
    BackHandler { onClose() }
    var loading by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(C.blueDeep)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Rounded.Close, "Kapat", onClick = onClose)
                Text("Kurumunu seç", style = T.h, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp))
            }
            Text(
                "Listeden kurumunu bul ve dokun. Seçince bu pencere kendiliğinden kapanır.",
                style = T.bodyB, color = C.ink, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(C.hl).padding(horizontal = 16.dp, vertical = 10.dp),
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = C.hl, trackColor = C.blueDeep)
            val re = remember { Regex("odeme\\.com\\.tr/fatura/([a-z]+)/([A-Za-z0-9_-]+)") }
            AndroidView(
                factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            private var done = false
                            fun check(view: WebView, url: String?): Boolean {
                                val m = re.find(url ?: "") ?: return false
                                if (done) return true
                                done = true
                                val path = m.groupValues[1] + "/" + m.groupValues[2]
                                view.stopLoading()
                                // kurum adını, tıklanan bağlantının yazısından ya da sayfa başlığından al
                                view.evaluateJavascript("(window.__lastPick||document.title||'').trim()") { raw ->
                                    val name = raw.trim('"').replace("\\n", " ").replace(Regex("\\s*[|–-]\\s*odeme.*", RegexOption.IGNORE_CASE), "").trim()
                                    onPick(path, name.ifBlank { m.groupValues[2] })
                                }
                                return true
                            }
                            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean =
                                check(view, req.url.toString()) || req.url.host?.endsWith("odeme.com.tr") != true
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { loading = true; check(view, url) }
                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                view.evaluateJavascript(
                                    "document.addEventListener('click',function(e){var a=e.target.closest('a');if(a)window.__lastPick=(a.innerText||'').trim();},true);" +
                                        "document.addEventListener('change',function(e){var s=e.target;if(s.tagName=='SELECT'&&s.selectedIndex>=0)window.__lastPick=s.options[s.selectedIndex].text;},true);",
                                    null,
                                )
                            }
                        }
                        loadUrl(ODEME + qCat(cat))
                    }
                },
                onRelease = { it.destroy() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}
