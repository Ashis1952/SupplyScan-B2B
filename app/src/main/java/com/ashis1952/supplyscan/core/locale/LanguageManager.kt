package com.ashis1952.supplyscan.core.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.ashis1952.supplyscan.R

object LanguageManager {
    fun getCurrentLanguage(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (!locales.isEmpty && locales[0]?.language == "bn") "bn" else "en"
    }

    fun toggleLanguage() {
        val nextLang = if (getCurrentLanguage() == "bn") "en" else "bn"
        val appLocale = LocaleListCompat.forLanguageTags(nextLang)
        AppCompatDelegate.setApplicationLocales(appLocale)
    }
}

@Composable
fun LanguageSwitcherButton(modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = { LanguageManager.toggleLanguage() },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Default.Language,
            contentDescription = "Change Language",
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = stringResource(id = R.string.switch_language))
    }
}
