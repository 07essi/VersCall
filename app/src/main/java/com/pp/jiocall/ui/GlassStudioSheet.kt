package com.pp.jiocall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pp.jiocall.ui.glass.VersGlassButtonGroup
import com.pp.jiocall.ui.glass.VersGlassFloatingNavBar
import com.pp.jiocall.ui.glass.VersNavItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pp.jiocall.ui.glass.GlassSeedPalette
import com.pp.jiocall.ui.glass.VersDotGridBackdrop
import com.pp.jiocall.ui.glass.VersGlassConfig
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import dev.supergooey.materialglass.glass.GlassScope

/**
 * Interactive MaterialGlass appearance studio with live dot-grid refraction preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassStudioSheet(
    config: VersGlassConfig,
    darkMode: Boolean,
    onConfigChange: (VersGlassConfig) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "VersCall Glass Studio",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    )
                    Text(
                        "Live AGSL refraction preview (Android 13+)",
                        fontFamily = VersMonoFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Live interactive MaterialGlass sandbox (FloatingToolbar + ButtonGroup)
            var demoTab by remember { mutableIntStateOf(0) }
            var showDemoFab by remember { mutableStateOf(true) }
            val demoToggles = remember { mutableStateListOf(true, false, false) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
            ) {
                GlassScope(
                    modifier = Modifier.fillMaxSize(),
                    appearance = config.toAppearance(),
                    staticBackdropKey = Triple(config.palette, darkMode, "studio"),
                ) {
                    VersDotGridBackdrop(
                        dotColor = config.palette.seed.copy(alpha = if (darkMode) 0.58f else 0.42f),
                        surfaceColor = if (darkMode) config.palette.darkBg else config.palette.lightBg,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        VersGlassButtonGroup(
                            labels = listOf("Glass", "HD", "Rec"),
                            checked = demoToggles,
                            onCheckedChange = { idx, next -> demoToggles[idx] = next },
                            height = 44.dp,
                            appearance = config.toAppearance(),
                        )
                        VersGlassFloatingNavBar(
                            items = listOf(
                                VersNavItem("d", "Dial", Icons.Rounded.Dialpad),
                                VersNavItem("r", "Recents", Icons.Rounded.History),
                                VersNavItem("c", "Contacts", Icons.Rounded.Person),
                                VersNavItem("h", "Doctor", Icons.Rounded.HealthAndSafety),
                            ),
                            selectedIndex = demoTab,
                            onSelect = { demoTab = it },
                            accentColor = config.palette.seed,
                            config = config,
                            showFab = showDemoFab,
                            onFabClick = { showDemoFab = !showDemoFab },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Drag across tabs · tap toggles · hold FAB",
                    fontFamily = VersMonoFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { showDemoFab = !showDemoFab }) {
                    Text(if (showDemoFab) "Tuck FAB" else "Pop FAB")
                }
            }

            // Palette chips
            Text("Accent Family", fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlassSeedPalette.entries.forEach { pal ->
                    val selected = pal == config.palette
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onConfigChange(config.copy(palette = pal)) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(pal.seed)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(pal.label, fontSize = 10.sp, fontFamily = VersSansFamily)
                    }
                }
            }

            // Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Refraction Shader", fontFamily = VersSansFamily, fontSize = 14.sp)
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Dark Mode", fontFamily = VersSansFamily, fontSize = 14.sp)
                Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
            }

            // Sliders
            StudioSlider("Refraction Strength", "${config.refraction.toInt()}", config.refraction, 0f..160f) {
                onConfigChange(config.copy(refraction = it))
            }
            StudioSlider("Chromatic Aberration", "${config.aberration.toInt()}", config.aberration, 0f..64f) {
                onConfigChange(config.copy(aberration = it))
            }
            StudioSlider("Backdrop Blur", "${"%.1f".format(config.blurDp)} dp", config.blurDp, 0f..8f) {
                onConfigChange(config.copy(blurDp = it))
            }
        }
    }
}

@Composable
private fun StudioSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = VersSansFamily, fontSize = 13.sp)
            Text(valueText, fontFamily = VersMonoFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
