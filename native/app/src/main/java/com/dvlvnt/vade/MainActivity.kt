package com.dvlvnt.vade

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.dvlvnt.vade.ui.App
import com.dvlvnt.vade.ui.Scr
import com.dvlvnt.vade.ui.Sheet
import com.dvlvnt.vade.ui.Vm

class MainActivity : FragmentActivity() {
    private val vm: Vm by viewModels()
    private var prompting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        vm.auth = { ok -> authenticate(ok) }
        vm.bioError = {
            when (BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)) {
                BiometricManager.BIOMETRIC_SUCCESS -> null
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Telefonda kayıtlı parmak izi ya da ekran kilidi yok"
                else -> "Bu telefonda parmak izi kullanılamıyor"
            }
        }
        handle(intent)
        setContent { App(vm) }
    }

    private fun authenticate(ok: () -> Unit) {
        if (prompting) return
        prompting = true
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { prompting = false; ok() }
            override fun onAuthenticationError(code: Int, msg: CharSequence) { prompting = false }
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Vade").setSubtitle("Devam etmek için parmak izini kullan")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL).build()
        runCatching { prompt.authenticate(info) }.onFailure { prompting = false }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    /** Bildirimden: faturayı aç ya da "Ödedim" ile ödeme ekranını aç */
    private fun handle(i: Intent?) {
        i ?: return
        val pay = i.getStringExtra("pay"); val period = i.getStringExtra("period"); val bill = i.getStringExtra("bill")
        i.removeExtra("pay"); i.removeExtra("bill")
        when {
            pay != null && period != null -> { vm.stack.clear(); vm.stack.add(Scr.Home); vm.go(Scr.BillS(pay)); vm.sheet = Sheet.Pay(pay, period) }
            bill != null -> { vm.stack.clear(); vm.stack.add(Scr.Home); vm.go(Scr.BillS(bill)) }
        }
    }

    override fun onStart() {
        super.onStart()
        if (vm.s.lock && vm.hiddenAt > 0 && System.currentTimeMillis() - vm.hiddenAt >= vm.s.lockAfter * 1000L) vm.locked = true
        vm.month = com.dvlvnt.vade.data.ym()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.hiddenAt = System.currentTimeMillis()
    }
}
