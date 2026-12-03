package com.dvlvnt.vade.ui

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.dvlvnt.vade.data.today

@Composable
fun SettingsScreen(vm: Vm) {
    val s = vm.s
    val ctx = LocalContext.current
    var pass by remember { mutableStateOf("") }
    var restore by remember { mutableStateOf<String?>(null) }
    var rPass by remember { mutableStateOf("") }
    var tick0 by remember { mutableIntStateOf(0) } // izin ekranından dönünce yeniden oku
    val exportL = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { it.write(vm.backupText(pass.ifEmpty { null }).toByteArray()) }; vm.say("Yedek kaydedildi") }.onFailure { vm.say("Yedek kaydedilemedi") }
    }
    val importL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.onSuccess { restore = it }.onFailure { vm.say("Dosya okunamadı") }
    }
    val notifOn = remember(tick0) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val exactOn = remember(tick0) { Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() }
    LaunchedEffect(Unit) { tick0++ }

    Column(Modifier.fillMaxSize().blueBg().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        TopRow("Ayarlar", { vm.back() })
        Printer("AYAR")
        Paper(Modifier.fillMaxWidth().padding(horizontal = 18.dp).offset(y = (-8).dp)) {
            Text("BİLDİRİM", style = T.smallM, color = C.mute)
            KV("Bildirim izni", if (notifOn) "Açık" else "Kapalı", vColor = if (notifOn) C.ok else C.stamp)
            if (!notifOn) InkBtn("Bildirimlere izin ver", Modifier.fillMaxWidth().padding(top = 6.dp)) { vm.askNotif = true; tick0++ }
            KV("Tam saatinde hatırlatma", if (exactOn) "Açık" else "Kapalı", vColor = if (exactOn) C.ok else C.stamp, sub = if (exactOn) "Hatırlatmalar seçtiğin dakikada gelir" else "Kapalıyken birkaç dakika gecikebilir")
            if (!exactOn && Build.VERSION.SDK_INT >= 31) InkBtn("İzin ver", Modifier.fillMaxWidth().padding(top = 6.dp)) {
                runCatching { ctx.startActivity(Intent(AS.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))) }; tick0++
            }
            Text("Hatırlatma günleri ve saatleri her faturanın kendi ayarında.", style = T.small, color = C.mute, modifier = Modifier.padding(top = 4.dp))
            Dash()
            Text("GÜVENLİK", style = T.smallM, color = C.mute)
            Toggle("Parmak iziyle kilit", "Açılışta ve arka planda kaldıktan sonra sorar", s.lock) { on ->
                if (on) { val e = vm.bioError(); if (e != null) vm.say(e) else vm.auth?.invoke { vm.update { it.copy(lock = true) }; vm.say("Kilit açıldı") } }
                else vm.auth?.invoke { vm.update { it.copy(lock = false) } }
            }
            if (s.lock) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Hemen", 60 to "1 dk", 300 to "5 dk").forEach { (v, l) -> Chip(l, s.lockAfter == v) { vm.update { it.copy(lockAfter = v) } } }
            }
            Toggle("Ekran görüntüsünü engelle", "Son uygulamalar ekranında içerik zaten gizli", s.secure) { on -> vm.update { it.copy(secure = on) } }
            Toggle("Titreşim", null, s.haptic) { on -> vm.update { it.copy(haptic = on) } }
            Text("Veriler telefonda şifreli saklanır.", style = T.small, color = C.mute)
            Dash()
            Text("YEDEK", style = T.smallM, color = C.mute)
            Lab("Yedek şifresi (önerilir)")
            Field(pass, { pass = it }, Modifier.fillMaxWidth(), hint = "Boş bırakırsan şifresiz", password = true)
            Text(if (pass.isEmpty()) "Şifresiz yedeği açan herkes faturalarını görür." else "Şifreyi unutursan yedek açılamaz.", style = T.small, color = if (pass.isEmpty()) C.stamp else C.mute, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InkBtn("Yedek al", Modifier.weight(1f)) { exportL.launch("vade-yedek-${today()}.json") }
                InkBtn("Geri yükle", Modifier.weight(1f), outline = true) { importL.launch(arrayOf("application/json", "text/plain", "*/*")) }
            }
            Text("Eski Vade uygulamasının yedeği de buradan yüklenir.", style = T.small, color = C.mute, modifier = Modifier.padding(top = 6.dp))
            restore?.let { text ->
                Gap(10.dp)
                Text("Şu anki faturalar ve ödemeler yerine yedektekiler gelecek.", style = T.bodyM, color = C.ink)
                if (vm.isLocked(text)) { Gap(8.dp); Field(rPass, { rPass = it }, Modifier.fillMaxWidth(), hint = "Yedek şifresi", password = true) }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InkBtn("Geri yükle", Modifier.weight(1f), color = C.stamp) {
                        when (vm.importBackup(text, rPass.ifEmpty { null })) {
                            0 -> { restore = null; rPass = ""; vm.say("Yedek geri yüklendi") }
                            1 -> vm.say("Şifre yanlış")
                            else -> { restore = null; vm.say("Bu dosya bir Vade yedeği değil") }
                        }
                    }
                    InkBtn("Vazgeç", Modifier.weight(1f), outline = true) { restore = null }
                }
            }
            Dash()
            Text("WIDGET", style = T.smallM, color = C.mute)
            Text("Ana ekrana uzun bas → Widget'lar → Vade N → Yaklaşan faturalar.", style = T.small, color = C.ink)
            Dash()
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Vade sürüm 2.0 · ", style = T.small, color = C.mute)
                Text("lvnt", style = T.smallM.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), color = C.blue,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable {
                        val msg = Uri.encode("Merhaba, Vade hakkında yazıyorum: ")
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/905301129810?text=$msg"))) }
                            .onFailure { vm.say("WhatsApp açılamadı") }
                    }.padding(horizontal = 6.dp, vertical = 12.dp))
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(24.dp))
    }
}
