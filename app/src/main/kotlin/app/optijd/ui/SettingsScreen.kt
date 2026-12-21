package app.optijd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Settings

private const val SOURCES = "https://transitous.org/sources/"
private const val OSM = "https://www.openstreetmap.org/copyright"

/** Train preference, and where the travel info comes from. */
@Composable
fun SettingsScreen(data: AppData, edit: Edit, version: String) = Screen("Instellingen") {
    val s = data.settings
    fun set(change: (Settings) -> Settings) = edit { it.copy(settings = change(it.settings)) }

    Section(title = "Welke trein?") {
        Choice("Laatste die past", "Zo lang mogelijk slapen", !s.preferDirect) { set { it.copy(preferDirect = false) } }
        Choice(
            "Liever direct", "Een trein zonder overstap, als die hooguit ${s.preferDirectMinutes} min eerder gaat",
            s.preferDirect,
        ) { set { it.copy(preferDirect = true) } }
        if (s.preferDirect) StepperRow("Hooguit eerder", s.preferDirectMinutes) { m -> set { it.copy(preferDirectMinutes = m) } }
        Text(
            "Geldt voor nieuwe lijstjes. Met ‹ › kies je altijd zelf een andere trein.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = "Vanaf Hier (GPS)") {
        StepperRow("Extra op het station", s.hereExtraMinutes, step = 1) { m -> set { it.copy(hereExtraMinutes = m) } }
        Text(
            "Transitous rekent fietsen of lopen tot de vertrektijd. Dit is erbovenop: fiets stallen en naar het perron.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = "Over optijd") {
        Link("Reisinfo: Transitous", "Gratis en open reisinformatie — bekijk de bronnen", SOURCES)
        Link("Transitous steunen", "Doneer aan het project dat de reisinfo levert", "https://transitous.org/donate/")
        Link("Broncode", "Open source onder GPL-3.0", "https://github.com/tomdelange/optijd")
        Text(
            "Versie $version · kaartdata © OpenStreetMap-bijdragers",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Choice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(selected, null)
    Column(Modifier.padding(start = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Link(title: String, subtitle: String, url: String) {
    val uri = LocalUriHandler.current
    Row(
        Modifier.fillMaxWidth().clickable { uri.openUri(url) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Ic.OpenInNew, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Credit line under a list with trains; Transitous asks for a visible link to its sources. */
@Composable
fun Credits(modifier: Modifier = Modifier) {
    val link = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    Text(
        buildAnnotatedString {
            append("Reisinfo: Transitous · ")
            withLink(LinkAnnotation.Url(SOURCES, link)) { append("bronnen") }
            append(" · © ")
            withLink(LinkAnnotation.Url(OSM, link)) { append("OpenStreetMap") }
        },
        modifier,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
