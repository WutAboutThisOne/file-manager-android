package local.files.explorer.ui.install

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.files.explorer.install.ApkInfo
import local.files.explorer.install.PermissionKind
import local.files.explorer.install.RequestedPermission
import local.files.explorer.install.RequestedPermissions
import local.files.explorer.ui.adaptive.LocalAdaptive
import local.files.explorer.ui.theme.MonoStyle

/**
 * Full-screen list of the permissions an APK asks for, opened from the permission count on the install sheet.
 * System back and the arrow both return to the sheet.
 */
@Composable
fun ApkPermissionsDialog(info: ApkInfo, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onDismiss)
        ApkPermissionsScreen(info, onBack = onDismiss)
    }
}

@Composable
fun ApkPermissionsScreen(
    info: ApkInfo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** For tests and previews; null looks the permissions up on this phone. */
    resolved: List<RequestedPermission>? = null,
) {
    val context = LocalContext.current
    var list by remember(info.packageName, info.permissions) { mutableStateOf(resolved) }
    // produceState (unlike LaunchedEffect) restarts if the composition is torn down and set up again, e.g. when the
    // dialog window attaches, so the lookup can't be cancelled and leave the spinner up for good.
    val loaded by produceState(resolved, info.packageName, info.permissions, resolved) {
        if (resolved == null) {
            value = withContext(Dispatchers.IO) { RequestedPermissions.resolve(context.packageManager, info.permissions) }
        }
    }
    if (resolved == null) list = loaded
    Surface(modifier.fillMaxSize().testTag("apkPermissionsScreen"), color = MaterialTheme.colorScheme.surface) {
        FoldAwarePane {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("apkPermissionsBack")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text("Permissions", style = MaterialTheme.typography.titleLarge)
                        Text(
                            info.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val items = list
                when {
                    items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    items.isEmpty() -> Text(
                        "This app doesn't ask for any permissions.",
                        Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge,
                    )
                    else -> PermissionList(items)
                }
            }
        }
    }
}

/**
 * Keeps the list off the hinge: with a separating vertical fold (book posture) it uses the left half,
 * with a horizontal fold (tabletop) the top half. Otherwise it fills the window, capped at a readable
 * width and centred on large unfolded screens.
 */
@Composable
private fun FoldAwarePane(content: @Composable () -> Unit) {
    val hinge = LocalAdaptive.current.hinge?.takeIf { it.separating }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        if (hinge != null && !hinge.horizontal && hinge.left in 1 until w) {
            Box(Modifier.width(with(density) { hinge.left.toDp() }).fillMaxHeight().testTag("permissionsPane")) { content() }
        } else if (hinge != null && hinge.horizontal && hinge.top in 1 until h) {
            Box(Modifier.fillMaxWidth().height(with(density) { hinge.top.toDp() }).testTag("permissionsPane")) { content() }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 720.dp).fillMaxSize().testTag("permissionsPane")) { content() }
            }
        }
    }
}

private fun sectionTitle(kind: PermissionKind, n: Int) = when (kind) {
    PermissionKind.DANGEROUS -> "Dangerous permissions ($n)"
    PermissionKind.NORMAL -> "Normal permissions ($n)"
    PermissionKind.SPECIAL -> "Special access ($n)"
    PermissionKind.UNKNOWN -> "Unknown or custom permissions ($n)"
}

private fun sectionNote(kind: PermissionKind) = when (kind) {
    PermissionKind.DANGEROUS -> "Android asks you before the app can use these."
    PermissionKind.NORMAL -> "Granted automatically when the app is installed."
    PermissionKind.SPECIAL -> "Allowed from a Settings screen, not a pop-up."
    PermissionKind.UNKNOWN -> "Not known to this phone. They may be defined by the app itself or by another app."
}

@Composable
private fun PermissionList(items: List<RequestedPermission>) {
    val dangerous = items.count { it.dangerous }
    LazyColumn(Modifier.fillMaxSize().testTag("apkPermissionsList"), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                "${items.size} permission${if (items.size == 1) "" else "s"} requested" +
                    if (dangerous > 0) " \u00b7 $dangerous dangerous" else "",
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RequestedPermissions.grouped(items).forEach { (kind, group) ->
            item(key = "h_$kind") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 4.dp)) {
                    Text(
                        sectionTitle(kind, group.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        color = if (kind == PermissionKind.DANGEROUS) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                    Text(sectionNote(kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            group.forEachIndexed { i, p ->
                item(key = p.name) {
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 24.dp))
                    PermissionRow(p)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(p: RequestedPermission) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp).testTag("permission_${p.name}"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge)
            if (p.dangerous) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "Dangerous",
                    Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        p.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (p.description == null && p.kind == PermissionKind.UNKNOWN) {
            Text("No description available.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(p.name, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
