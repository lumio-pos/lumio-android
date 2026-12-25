package com.app.lumio.owner.feature.account.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioSpace
import com.app.lumio.designsystem.LumioTypography
import com.app.lumio.designsystem.StatusBanner
import com.app.lumio.designsystem.TopBar
import com.app.lumio.owner.R
import com.app.lumio.owner.feature.account.ui.CardWithChip
import com.app.lumio.owner.feature.account.ui.SettingsRow
import com.app.lumio.owner.feature.account.ui.SettingsRows
import kotlinx.coroutines.launch
import com.app.lumio.designsystem.R as DesignR

private const val TERMS = "lumiopos.com/syarat-layanan"
private const val PRIVACY = "lumiopos.com/kebijakan-privasi"

/** [onOpen] returns false when no app on the phone opens a web address. */
@Composable
fun AboutScreen(
    version: String,
    versionCode: String,
    onOpen: (String) -> Boolean,
    onLicenses: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    var notOpened by rememberSaveable { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun open(address: String) {
        notOpened = address.takeUnless { onOpen("https://$it") }
        // The banner is at the top, and with large text the rows are below the first screen.
        if (notOpened != null) scope.launch { scroll.animateScrollTo(0) }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.about_title), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(contentPadding + PaddingValues(LumioSpace.space16)),
            verticalArrangement = Arrangement.spacedBy(LumioSpace.space12),
        ) {
            notOpened?.let { StatusBanner(stringResource(R.string.sign_in_no_browser, it)) }
            CardWithChip(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                chip = { Image(painterResource(DesignR.drawable.logo_48), contentDescription = null) },
            ) {
                Text(stringResource(R.string.about_app_name), style = LumioTypography.titleM)
                Text(
                    text = stringResource(R.string.about_version, version, versionCode),
                    color = LumioColors.textSecondary,
                    style = LumioTypography.caption,
                )
            }
            SettingsRows {
                val opensBrowser = stringResource(R.string.about_opens_browser)
                SettingsRow(null, stringResource(R.string.about_terms), opensBrowser, onClick = { open(TERMS) })
                SettingsRow(null, stringResource(R.string.about_privacy), opensBrowser, onClick = { open(PRIVACY) })
                SettingsRow(
                    icon = null,
                    title = stringResource(R.string.about_licenses),
                    detail = stringResource(R.string.about_licenses_detail),
                    onClick = onLicenses,
                )
            }
        }
    }
}
