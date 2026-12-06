package com.dvlvnt.vade.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun App(vm: Vm) {
    VadeTheme {
        val cx = LocalContext.current
        val still = remember { runCatching { android.provider.Settings.Global.getFloat(cx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
        CompositionLocalProvider(LocalReduceMotion provides still, LocalHapticOn provides vm.s.haptic) {
            val notifL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            LaunchedEffect(vm.askNotif) {
                if (vm.askNotif) { vm.askNotif = false; if (Build.VERSION.SDK_INT >= 33) notifL.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            val act = cx as? android.app.Activity
            LaunchedEffect(vm.s.secure) {
                if (vm.s.secure) act?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                else act?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
            BackHandler(enabled = vm.stack.size > 1 || vm.sheet != null || vm.month != com.dvlvnt.vade.data.ym()) { vm.back() }
            Box(Modifier.fillMaxSize().background(C.blueDeep)) {
                val depth = vm.stack.size
                var lastDepth by remember { mutableIntStateOf(depth) }
                val forward = depth >= lastDepth
                LaunchedEffect(depth) { lastDepth = depth }
                AnimatedContent(
                    targetState = vm.top,
                    transitionSpec = {
                        if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else if (forward) (slideInHorizontally(tween(280)) { it } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(280)) { -it / 4 } + fadeOut(tween(220)))
                        else (slideInHorizontally(tween(280)) { -it / 4 } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(280)) { it } + fadeOut(tween(220)))
                    },
                    label = "scr",
                ) { scr ->
                    when (scr) {
                        Scr.Home -> HomeScreen(vm)
                        is Scr.BillS -> BillScreen(vm, scr.id)
                        Scr.Stats -> StatsScreen(vm)
                        Scr.Settings -> SettingsScreen(vm)
                    }
                }
                Snack(vm)
                SheetHost(vm)
                vm.querying?.let { ids ->
                    val list = ids.mapNotNull { id -> vm.s.bills.find { it.id == id } }
                    QueryDialog(list, onBill = { b, r -> vm.saveQuery(b.id, r.total, r.rows.mapNotNull { it.due }.minOrNull()) }) {
                        vm.querying = null
                        vm.say("Sorgu bitti")
                    }
                }
                if (vm.locked) LockScreen(vm)
            }
        }
    }
}

@Composable
private fun Snack(vm: Vm) {
    val host = remember { SnackbarHostState() }
    val sn = vm.snack
    LaunchedEffect(sn?.id) {
        if (sn == null) return@LaunchedEffect
        val r = host.showSnackbar(sn.msg, sn.action, duration = if (sn.action != null) SnackbarDuration.Long else SnackbarDuration.Short)
        if (r == SnackbarResult.ActionPerformed) sn.undo?.invoke()
        if (vm.snack?.id == sn.id) vm.snack = null
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 88.dp), contentAlignment = Alignment.BottomCenter) {
        SnackbarHost(host) { d -> Snackbar(d, containerColor = C.ink, contentColor = Color.White, actionColor = C.hl) }
    }
}

@Composable
private fun LockScreen(vm: Vm) {
    LaunchedEffect(Unit) { vm.auth?.invoke { vm.locked = false } }
    Column(
        Modifier.fillMaxSize().blueBg().clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Fingerprint, null, tint = C.hl, modifier = Modifier.padding(bottom = 16.dp).size(64.dp))
        Text("Vade kilitli", style = T.title, color = Color.White)
        Text("Açmak için parmak izini kullan", style = T.body, color = C.onBlueMute, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
        BigBtn("Kilidi aç", true, Modifier.padding(horizontal = 48.dp).fillMaxWidth()) { vm.auth?.invoke { vm.locked = false } }
    }
}
