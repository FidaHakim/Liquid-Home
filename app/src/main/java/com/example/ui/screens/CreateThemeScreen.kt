package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.BackdropTone
import com.example.model.ClockFontStyle
import com.example.model.ClockLayoutMode
import com.example.model.ClockRenderMode
import com.example.model.GlassAppearanceMode
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockScreenUiState
import com.example.model.NumeralScript
import com.example.model.PresetWallpaper
import com.example.ui.components.LiquidGlassClock
import com.example.ui.theme.OutfitFont

private data class GalleryCategoryItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val circleColor: Color,
    val iconTint: Color,
    val isSelected: Boolean = false,
    val onClick: () -> Unit
)

private data class GalleryWallpaperCardSpec(
    val id: String,
    val title: String,
    val preset: PresetWallpaper,
    val tone: BackdropTone = BackdropTone.NATURAL,
    val glassMode: GlassAppearanceMode = GlassAppearanceMode.CLEAR,
    val colorArgb: Long = 0xFFE8EDFF,
    val isAdaptiveColor: Boolean = true,
    val fontStyle: ClockFontStyle = ClockFontStyle.TALL_CONDENSED,
    val stretchY: Float = 2.05f,
    val customPhotoUri: String? = null,
    val depthMaskUri: String? = null,
    val clockLayoutMode: ClockLayoutMode = ClockLayoutMode.HERO,
    val useSquircleWidgets: Boolean = preset.defaultSquircleWidgets,
    val darkHeaderInk: Boolean = false,
    val badgeLabel: String? = null
)

@Composable
fun CreateThemeScreen(
    state: LockScreenUiState,
    onCancel: () -> Unit,
    onPickPhoto: (autoDetectDepth: Boolean) -> Unit,
    onSelectGalleryPreset: (
        title: String,
        preset: PresetWallpaper,
        tone: BackdropTone,
        glassMode: GlassAppearanceMode,
        colorArgb: Long,
        isAdaptiveColor: Boolean,
        fontStyle: ClockFontStyle,
        stretchY: Float,
        customPhotoUri: String?,
        depthMaskUri: String?,
        clockLayoutMode: ClockLayoutMode,
        useSquircleWidgets: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val telemetry = state.telemetry
    val scrollState = rememberScrollState()
    var selectedFilter by remember { mutableStateOf("all") }

    val ios27ThemeCards = remember {
        listOf(
            GalleryWallpaperCardSpec(
                id = "preset_orbs",
                title = "Solar Eclipse",
                preset = PresetWallpaper.IOS27_ORBS,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFF4ECFF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "wave_titanium",
                title = "Titanium",
                preset = PresetWallpaper.TITANIUM_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFF7E5D4,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "wave_ocean",
                title = "Deep Ocean",
                preset = PresetWallpaper.OCEAN_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFD9EEFF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "wave_ice",
                title = "Glacier Blue",
                preset = PresetWallpaper.ICE_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_LIGHT,
                colorArgb = 0xFFFFFFFF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "wave_sage",
                title = "Sage Silk",
                preset = PresetWallpaper.SAGE_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFEFF8E9,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            )
        )
    }

    val depthSceneCards = remember {
        listOf(
            GalleryWallpaperCardSpec(
                id = "preset_peaks",
                title = "Alpine Mist",
                preset = PresetWallpaper.DEPTH_PEAKS,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_LIGHT,
                colorArgb = 0xFF21374D,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                darkHeaderInk = true,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "preset_lake",
                title = "Emerald Lake",
                preset = PresetWallpaper.DEPTH_LAKE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFFFFFFF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "preset_milkyway",
                title = "Milky Way",
                preset = PresetWallpaper.DEPTH_MILKYWAY,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_DARK,
                colorArgb = 0xFFEAF0FF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "preset_canopy",
                title = "Sky Canopy",
                preset = PresetWallpaper.DEPTH_CANOPY,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFFFFFFF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "preset_bridge",
                title = "Forest Bridge",
                preset = PresetWallpaper.DEPTH_BRIDGE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_DARK,
                colorArgb = 0xFFEBF5EF,
                isAdaptiveColor = true,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "preset_gt3",
                title = "Track RS",
                preset = PresetWallpaper.DEPTH_GT3,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_LIGHT,
                colorArgb = 0xFF20242A,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                darkHeaderInk = true,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "preset_hero",
                title = "Crimson Hero",
                preset = PresetWallpaper.DEPTH_HERO,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.TINTED,
                colorArgb = 0xFFFFEFEA,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            )
        )
    }

    val colorOsThemeCards = remember {
        listOf(
            GalleryWallpaperCardSpec(
                id = "wave_gold",
                title = "Liquid Gold",
                preset = PresetWallpaper.GOLD_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.TINTED,
                colorArgb = 0xFFFFEFC2,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = true,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "wave_crimson",
                title = "Crimson Silk",
                preset = PresetWallpaper.CRIMSON_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.TINTED,
                colorArgb = 0xFFFFDDE6,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = true,
                badgeLabel = "Depth"
            ),
            GalleryWallpaperCardSpec(
                id = "wave_pearl",
                title = "Pearl Silver",
                preset = PresetWallpaper.PEARL_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_LIGHT,
                colorArgb = 0xFF4F4A54,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.TALL_CONDENSED,
                stretchY = 2.28f,
                useSquircleWidgets = true,
                darkHeaderInk = true,
                badgeLabel = "Depth"
            )
        )
    }

    val savedPhotoCards = remember(state.profiles) {
        state.profiles
            .filter { !it.customPhotoUri.isNullOrBlank() }
            .distinctBy { it.customPhotoUri }
            .take(6)
            .mapIndexed { idx, p ->
                GalleryWallpaperCardSpec(
                    id = "suggested_photo_$idx",
                    title = p.title.ifBlank { "Photo" },
                    preset = p.preset,
                    tone = p.backdropTone,
                    glassMode = p.glassAppearanceMode,
                    colorArgb = p.colorArgb,
                    isAdaptiveColor = p.isAdaptiveColor,
                    fontStyle = p.fontStyle,
                    stretchY = p.clockStretchY,
                    customPhotoUri = p.customPhotoUri,
                    depthMaskUri = p.depthMaskUri,
                    clockLayoutMode = p.clockLayoutMode,
                    useSquircleWidgets = p.useSquircleWidgets,
                    badgeLabel = if (!p.depthMaskUri.isNullOrBlank()) "Depth" else null
                )
            }
    }

    val liquidModeCards = remember {
        listOf(
            GalleryWallpaperCardSpec(
                id = "mode_clear",
                title = "Clear Glass",
                preset = PresetWallpaper.TITANIUM_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.CLEAR,
                colorArgb = 0xFFF4E6D7,
                useSquircleWidgets = false
            ),
            GalleryWallpaperCardSpec(
                id = "mode_tinted",
                title = "Tinted Ruby",
                preset = PresetWallpaper.CRIMSON_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.TINTED,
                colorArgb = 0xFFFFDCE5,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.SERIF,
                stretchY = 1.55f,
                useSquircleWidgets = false
            ),
            GalleryWallpaperCardSpec(
                id = "mode_super_light",
                title = "Super Light",
                preset = PresetWallpaper.PEARL_WAVE,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_LIGHT,
                colorArgb = 0xFF3E3B42,
                isAdaptiveColor = false,
                fontStyle = ClockFontStyle.CLEAN_SANS,
                stretchY = 1.60f,
                useSquircleWidgets = true,
                darkHeaderInk = true
            ),
            GalleryWallpaperCardSpec(
                id = "mode_super_dark",
                title = "Eclipse Dark",
                preset = PresetWallpaper.IOS27_ORBS,
                tone = BackdropTone.NATURAL,
                glassMode = GlassAppearanceMode.SUPER_DARK,
                colorArgb = 0xFFF4ECFF,
                isAdaptiveColor = true,
                useSquircleWidgets = false,
                badgeLabel = "Depth"
            )
        )
    }

    val openCard: (GalleryWallpaperCardSpec) -> Unit = { spec ->
        onSelectGalleryPreset(
            spec.title,
            spec.preset,
            spec.tone,
            spec.glassMode,
            spec.colorArgb,
            spec.isAdaptiveColor,
            spec.fontStyle,
            spec.stretchY,
            spec.customPhotoUri,
            spec.depthMaskUri,
            spec.clockLayoutMode,
            spec.useSquircleWidgets
        )
    }

    val filterAllLabel = stringResource(R.string.label_filter_all)
    val filterPhotoLabel = stringResource(R.string.label_filter_photos)
    val filterDepthPhotoLabel = stringResource(R.string.label_filter_depth_photo)
    val filterIos27Label = stringResource(R.string.label_filter_ios27)
    val filterDepthLabel = stringResource(R.string.label_filter_depth)
    val filterColorOsLabel = stringResource(R.string.label_filter_coloros)

    val categories = remember(onPickPhoto, selectedFilter, filterAllLabel, filterPhotoLabel, filterDepthPhotoLabel, filterIos27Label, filterDepthLabel, filterColorOsLabel) {
        listOf(
            GalleryCategoryItem(
                id = "photos",
                label = filterPhotoLabel,
                icon = Icons.Rounded.PhotoLibrary,
                circleColor = Color(0xFF56B4FF),
                iconTint = Color(0xFF0A3260),
                onClick = { onPickPhoto(false) }
            ),
            GalleryCategoryItem(
                id = "depth_photo",
                label = filterDepthPhotoLabel,
                icon = Icons.Rounded.Person,
                circleColor = Color(0xFF5CC997),
                iconTint = Color(0xFF0C4029),
                onClick = { onPickPhoto(true) }
            ),
            GalleryCategoryItem(
                id = "all",
                label = filterAllLabel,
                icon = Icons.Rounded.GridView,
                circleColor = Color(0xFF474750),
                iconTint = Color.White,
                isSelected = selectedFilter == "all",
                onClick = { selectedFilter = "all" }
            ),
            GalleryCategoryItem(
                id = "ios27",
                label = filterIos27Label,
                icon = Icons.Rounded.AutoAwesome,
                circleColor = Color(0xFF9F7BFF),
                iconTint = Color(0xFF211054),
                isSelected = selectedFilter == "ios27",
                onClick = { selectedFilter = if (selectedFilter == "ios27") "all" else "ios27" }
            ),
            GalleryCategoryItem(
                id = "depth",
                label = filterDepthLabel,
                icon = Icons.Rounded.Layers,
                circleColor = Color(0xFFC5A88F),
                iconTint = Color(0xFF33261C),
                isSelected = selectedFilter == "depth",
                onClick = { selectedFilter = if (selectedFilter == "depth") "all" else "depth" }
            ),
            GalleryCategoryItem(
                id = "coloros",
                label = filterColorOsLabel,
                icon = Icons.Rounded.Palette,
                circleColor = Color(0xFFE5B35C),
                iconTint = Color(0xFF432E08),
                isSelected = selectedFilter == "coloros",
                onClick = { selectedFilter = if (selectedFilter == "coloros") "all" else "coloros" }
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .padding(top = 8.dp)
            .testTag("create_theme_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF1C1C1E))
                .navigationBarsPadding()
        ) {
            // Top Sheet Header: centered title + circular X close button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_add_new_wallpaper),
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Center)
                )
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag("create_theme_cancel")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF343438)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_sheet),
                            tint = Color(0xFFD2D2D8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 28.dp)
            ) {
                // Quick-action circular category row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(60.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = cat.onClick)
                                .padding(vertical = 4.dp)
                                .testTag("gallery_category_${cat.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(cat.circleColor)
                                    .then(
                                        if (cat.isSelected) {
                                            Modifier.border(2.dp, Color.White, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = cat.label,
                                    tint = cat.iconTint,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = cat.label,
                                color = if (cat.isSelected) Color.White else Color.White.copy(alpha = 0.84f),
                                fontFamily = OutfitFont,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (cat.isSelected) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Section 1: iOS 27 Liquid Glass
                if (selectedFilter == "all" || selectedFilter == "ios27") {
                    GallerySectionHeader(
                        title = stringResource(R.string.label_ios27_themes),
                        subtitle = stringResource(R.string.label_ios27_themes_desc)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(ios27ThemeCards, key = { it.id }) { card ->
                            GalleryPortraitPreviewCard(
                                spec = card,
                                telemetry = telemetry,
                                numeralScript = state.activeProfile.numeralScript,
                                onClick = { openCard(card) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(26.dp))
                }

                // Section 2: Depth Scenes (auto on-device foreground depth effect)
                if (selectedFilter == "all" || selectedFilter == "depth") {
                    GallerySectionHeader(
                        title = stringResource(R.string.label_depth_scenes),
                        subtitle = stringResource(R.string.label_depth_scenes_desc)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(depthSceneCards, key = { it.id }) { card ->
                            GalleryPortraitPreviewCard(
                                spec = card,
                                telemetry = telemetry,
                                numeralScript = state.activeProfile.numeralScript,
                                onClick = { openCard(card) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(26.dp))
                }

                // Section 3: ColorOS 17 Light Field
                if (selectedFilter == "all" || selectedFilter == "coloros") {
                    GallerySectionHeader(
                        title = stringResource(R.string.label_coloros_themes),
                        subtitle = stringResource(R.string.label_coloros_themes_desc)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(colorOsThemeCards, key = { it.id }) { card ->
                            GalleryPortraitPreviewCard(
                                spec = card,
                                telemetry = telemetry,
                                numeralScript = state.activeProfile.numeralScript,
                                onClick = { openCard(card) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(26.dp))
                }

                // Section 4: Your Photos (real user photos + Android Photo Picker)
                if (selectedFilter == "all") {
                    GallerySectionHeader(
                        title = stringResource(R.string.label_suggested_photos)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(savedPhotoCards, key = { it.id }) { card ->
                            GalleryPortraitPreviewCard(
                                spec = card,
                                telemetry = telemetry,
                                numeralScript = state.activeProfile.numeralScript,
                                onClick = { openCard(card) }
                            )
                        }
                        item(key = "pick_photo_card") {
                            GalleryActionPortraitCard(
                                title = filterPhotoLabel,
                                subtitle = stringResource(R.string.label_choose_photo),
                                icon = Icons.Rounded.AddPhotoAlternate,
                                gradient = Brush.verticalGradient(
                                    listOf(Color(0xFF2B4162), Color(0xFF1A2233))
                                ),
                                telemetry = telemetry,
                                onClick = { onPickPhoto(false) },
                                testTag = "gallery_pick_photo_card"
                            )
                        }
                        item(key = "depth_photo_card") {
                            GalleryActionPortraitCard(
                                title = filterDepthPhotoLabel,
                                subtitle = stringResource(R.string.label_detect_depth),
                                icon = Icons.Rounded.Layers,
                                gradient = Brush.verticalGradient(
                                    listOf(Color(0xFF214E4A), Color(0xFF132229))
                                ),
                                telemetry = telemetry,
                                onClick = { onPickPhoto(true) },
                                testTag = "gallery_depth_photo_card"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    // Section 5: Liquid Glass Modes (real preset wallpapers in 4 glass modes)
                    GallerySectionHeader(
                        title = stringResource(R.string.label_collections_gallery)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(liquidModeCards, key = { it.id }) { card ->
                            GalleryPortraitPreviewCard(
                                spec = card,
                                telemetry = telemetry,
                                numeralScript = state.activeProfile.numeralScript,
                                onClick = { openCard(card) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GallerySectionHeader(
    title: String,
    subtitle: String? = null
) {
    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
        Text(
            text = title,
            color = Color.White,
            fontFamily = OutfitFont,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = Color(0xFF9C9CA4),
                fontFamily = OutfitFont,
                fontSize = 13.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun GalleryPortraitPreviewCard(
    spec: GalleryWallpaperCardSpec,
    telemetry: LiveDeviceTelemetry,
    numeralScript: NumeralScript,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("gallery_card_${spec.id}")
    ) {
        GalleryLockPreviewSurface(
            spec = spec,
            telemetry = telemetry,
            numeralScript = numeralScript,
            width = 116.dp,
            height = 220.dp
        )
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = spec.title,
            color = Color.White.copy(alpha = 0.90f),
            fontFamily = OutfitFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GalleryActionPortraitCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: Brush,
    telemetry: LiveDeviceTelemetry,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(width = 116.dp, height = 220.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(gradient)
                .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = telemetry.fullDateShort,
                    color = Color.White.copy(alpha = 0.86f),
                    fontFamily = OutfitFont,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = telemetry.formattedTime,
                    color = Color.White.copy(alpha = 0.96f),
                    fontFamily = OutfitFont,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.40f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.82f),
                    fontFamily = OutfitFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.90f),
            fontFamily = OutfitFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GalleryLockPreviewSurface(
    spec: GalleryWallpaperCardSpec,
    telemetry: LiveDeviceTelemetry,
    numeralScript: NumeralScript,
    width: Dp,
    height: Dp
) {
    val isPreview = LocalInspectionMode.current
    val fallbackPainter = if (isPreview) painterResource(spec.preset.drawableRes) else null
    val toneFilter = remember(spec.tone) {
        when (spec.tone) {
            BackdropTone.NATURAL -> null
            BackdropTone.WARM_BRONZE -> ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(0.95f) }
            )
            BackdropTone.DEEP_PLUM -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.92f, 0f, 0.08f, 0f, 8f,
                        0f, 0.78f, 0.06f, 0f, 0f,
                        0.06f, 0f, 1.05f, 0f, 12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            BackdropTone.COOL_SLATE -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.76f, 0.08f, 0.06f, 0f, 0f,
                        0.06f, 0.88f, 0.12f, 0f, 6f,
                        0.08f, 0.14f, 1.08f, 0f, 16f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

    val dateInk = if (spec.darkHeaderInk) Color(0xFF4A3828) else Color.White.copy(alpha = 0.90f)
    val clockColor = Color(spec.colorArgb).copy(alpha = 0.96f)
    val scrimTint = if (spec.darkHeaderInk) Color.Transparent else Color(0x400A0C14)
    val supportsDepthBadge = spec.preset.autoDepth || spec.preset.supportsDepthCurve || !spec.depthMaskUri.isNullOrBlank()

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(18.dp))
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
    ) {
        val previewCtx = LocalContext.current
        val modelData = spec.customPhotoUri?.takeIf { it.isNotBlank() } ?: spec.preset.drawableRes
        val previewRequest = remember(previewCtx, modelData) {
            ImageRequest.Builder(previewCtx)
                .data(modelData)
                .size(280, 480)
                .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                .allowHardware(true)
                .crossfade(160)
                .build()
        }
        AsyncImage(
            model = previewRequest,
            contentDescription = spec.title,
            contentScale = ContentScale.Crop,
            colorFilter = toneFilter,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle legibility scrim behind miniature lock header & bottom label
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to scrimTint,
                        0.38f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1f to Color(0x6606070B)
                    )
                )
        )

        // Miniature authentic lock screen date + LiquidGlassClock preview
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 13.dp, start = 8.dp, end = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = telemetry.fullDateShort,
                color = dateInk,
                fontFamily = OutfitFont,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            LiquidGlassClock(
                rawTime = telemetry.formattedTime,
                fontStyle = spec.fontStyle,
                numeralScript = numeralScript,
                renderMode = ClockRenderMode.GLASS,
                tintColor = clockColor,
                fontWeightFraction = 0.34f,
                glassOpacity = 0.42f,
                stretchY = (spec.stretchY * 0.72f).coerceIn(0.85f, 1.85f),
                layoutMode = spec.clockLayoutMode,
                isInteractiveFrame = false,
                showSelectionOutline = false,
                baseHeight = 28.dp,
                maxTextSizePxFactor = 0.90f,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Honest Depth badge only when depth cutout / curve is supported
        if (supportsDepthBadge && !spec.badgeLabel.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.40f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = spec.badgeLabel,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = OutfitFont,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
