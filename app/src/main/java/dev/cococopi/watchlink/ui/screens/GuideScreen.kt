package dev.cococopi.watchlink.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cococopi.watchlink.ui.components.Pill

@Composable
fun GuideScreen() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Field guide",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            Text(
                text = "What Android can see — and what only Apple can unlock.",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "This guide is deliberately blunt. WatchLink does not pretend to " +
                    "replace an iPhone, and it does not ask you to trust a workaround.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            GuideSection(
                title = "What WatchLink does",
                tag = "SCOPE",
                initiallyExpanded = true,
            ) {
                GuideParagraph(
                    "WatchLink is a Bluetooth LE inspector focused on Apple Watch. " +
                        "It scans nearby advertisements, decodes Apple Continuity message " +
                        "types, connects over GATT, lists services and characteristics, " +
                        "reads standard Device Information values when they are exposed, " +
                        "and can send a standard Android BLE bond request.",
                )
                GuideParagraph(
                    "Everything happens locally. The app has no network permission and " +
                        "no account system.",
                )
                GuideBullet("Scan for BLE devices and filter Apple advertisements")
                GuideBullet("Decode Apple manufacturer data (company ID 0x004C)")
                GuideBullet("Connect, enumerate GATT and read device information")
                GuideBullet("Attempt a standard BLE bond and report the result honestly")
            }
        }

        item {
            GuideSection(
                title = "Why activation needs an iPhone",
                tag = "LIMIT",
                initiallyExpanded = true,
            ) {
                GuideParagraph(
                    "watchOS has no public pairing or activation API. Initial setup is " +
                        "performed by the iPhone Watch app, which uses a proprietary Apple " +
                        "service on the watch and validates the device against Apple's " +
                        "activation servers. The protocol, certificates and server " +
                        "exchange are not published.",
                )
                GuideParagraph(
                    "A Bluetooth LE bond is not watchOS pairing. Android can establish a " +
                        "standard SMP bond with some peripherals, but that bond carries no " +
                        "Apple credentials and unlocks no watch data.",
                )
                GuideParagraph(
                    "One public root-only research project demonstrates parts of the " +
                        "Apple protocol with Magisk on a rooted phone. It is experimental, " +
                        "was tested on a single phone and watch model, and does not cover " +
                        "Series 6. It is not a supported activation path and is not part " +
                        "of WatchLink.",
                )
                GuideParagraph(
                    "Any app that claims one-tap, root-free activation on Android is " +
                        "either misleading you or asking you to install something unsafe. " +
                        "WatchLink does neither.",
                )
            }
        }

        item {
            GuideSection(title = "Getting the watch to advertise", tag = "SETUP") {
                GuideStep(
                    "1",
                    "Unpair it from its iPhone. In the Watch app, open All Watches, " +
                        "tap the info button, then Unpair Apple Watch. Without the " +
                        "iPhone, use Erase All Content and Settings on the watch.",
                )
                GuideStep(
                    "2",
                    "Place the watch on its charger. A watch in pairing mode stays " +
                        "awake and advertises over Bluetooth LE.",
                )
                GuideStep(
                    "3",
                    "Keep it within about one metre of the Android phone and keep " +
                        "the screen awake.",
                )
                GuideStep(
                    "4",
                    "Grant Nearby devices (Android 12+) or location access " +
                        "(Android 11 and lower), turn Bluetooth on, then tap Scan.",
                )
                GuideStep(
                    "5",
                    "Look for a watch-like name or Apple manufacturer data. Addresses " +
                        "rotate, so identity is best confirmed by proximity and timing.",
                )
                Text(
                    text = "A watch that is still paired to an iPhone normally will not " +
                        "enter pairable advertising mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        item {
            GuideSection(title = "Reading scan results", tag = "DATA") {
                GuideParagraph(
                    "RSSI is signal strength in dBm. Roughly: −50 is very close, −70 is " +
                        "a few metres, −85 is weak. Walls and bodies change these numbers, " +
                        "so compare devices during the same scan.",
                )
                GuideParagraph(
                    "Apple manufacturer data starts with company ID 0x004C. The next " +
                        "byte is a Continuity message type. Common types include Nearby " +
                        "info (0x10), Nearby action (0x0F), Proximity pairing (0x07 and " +
                        "0x16) and Find My (0x12). Apple does not document the payloads, " +
                        "so WatchLink labels the type and shows the bytes rather than " +
                        "inventing meanings.",
                )
                GuideParagraph(
                    "The WATCH NAME badge appears when the advertised name contains " +
                        "“watch”. Names are often absent and can be spoofed, so treat the " +
                        "badge as a hint, not proof.",
                )
                GuideParagraph(
                    "Apple Watch uses a rotating private Bluetooth address. The same " +
                        "watch can appear with a different address on every scan.",
                )
            }
        }

        item {
            GuideSection(title = "GATT and the bond test", tag = "DIAGNOSTICS") {
                GuideParagraph(
                    "Connect & inspect opens a GATT connection, enumerates every service " +
                        "and characteristic, and reads standard Device Information values " +
                        "such as manufacturer, model and firmware when available.",
                )
                GuideParagraph(
                    "A watch that is not paired to an iPhone may refuse the GATT " +
                        "connection entirely or expose only a small generic service. " +
                        "That is expected and is not a bug in the app.",
                )
                GuideParagraph(
                    "Try BLE bond sends Android's standard bonding request. Apple Watch " +
                        "expects Apple's proprietary pairing handshake and will usually " +
                        "reject it. The request writes nothing to the watch; it only " +
                        "creates an Android-side bond if the peripheral accepts.",
                )
                GuideParagraph(
                    "GATT status 133 is a generic Android Bluetooth stack failure. It " +
                        "commonly appears when a peripheral drops the link during " +
                        "discovery. Retry once before assuming a hardware problem.",
                )
            }
        }

        item {
            GuideSection(title = "Compatibility and privacy", tag = "TRUST") {
                GuideBullet("Android 8.0 (API 26) or newer, with Bluetooth LE hardware")
                GuideBullet("Apple Watch Series 6 uses Bluetooth 5.0; no special radio is required")
                GuideBullet("No internet permission, no analytics, no accounts")
                GuideBullet("Session logs live in memory only and disappear when the app closes")
                GuideParagraph(
                    "Permissions are used only for their stated purpose: scanning, " +
                        "connecting and reading device information. WatchLink declares " +
                        "neverForLocation for its BLE scan on Android 12 and newer.",
                )
            }
        }

        item {
            GuideSection(title = "Trademarks and responsible use", tag = "LEGAL") {
                GuideParagraph(
                    "Apple Watch and watchOS are trademarks of Apple Inc. WatchLink is " +
                        "an independent diagnostic tool and is not affiliated with, " +
                        "endorsed by, or sponsored by Apple.",
                )
                GuideParagraph(
                    "Do not use this app to bypass activation locks or ownership " +
                        "controls. Only inspect hardware you own or are authorised to " +
                        "service.",
                )
            }
        }

        item {
            Text(
                text = "WatchLink 1.0 · built for Android 8.0+",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun GuideSection(
    title: String,
    tag: String,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Pill(text = tag, tint = MaterialTheme.colorScheme.secondary)
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 0.dp,
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun GuideParagraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GuideBullet(text: String) {
    Row {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GuideStep(number: String, text: String) {
    Row {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
