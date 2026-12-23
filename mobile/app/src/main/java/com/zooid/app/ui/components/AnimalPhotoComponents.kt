package com.zooid.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zooid.app.R
import com.zooid.app.data.image.RememberScaledImageBitmap
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import java.io.File
import java.util.Locale

/**
 * Hayvanın gerçek türüne uygun ikon kaynağını döndürür; asla rastgele stok hayvan fotoğrafı seçmez.
 */
fun ResolveSpeciesPlaceholderIconRes(species: String): Int {
    return when (species.trim().lowercase(Locale.ROOT)) {
        AnimalRecord.SPECIES_CAT -> R.drawable.ic_ui_cat
        AnimalRecord.SPECIES_DOG -> R.drawable.ic_ui_dog
        AnimalRecord.SPECIES_CATTLE -> R.drawable.ic_ui_cattle
        else -> R.drawable.ic_mabis_paw
    }
}

/**
 * Verilen görsel yolunun sunucu üzerinden indirilecek bir uzak URL olup olmadığını kontrol eder.
 */
fun IsRemoteAnimalImagePath(rawPath: String?): Boolean {
    val cleanPath = rawPath?.trim() ?: return false
    return cleanPath.startsWith("http://") ||
        cleanPath.startsWith("https://") ||
        cleanPath.startsWith("/map/") ||
        cleanPath.startsWith("/animals/")
}

/**
 * Hayvanın gerçek fotoğraf dosyasını (veya uzak URL'sini) öncelikle gösteren,
 * fotoğraf yoksa hayvanın gerçek türüne ait sade vektör ikonu çizen ortak bileşen.
 */
@Composable
fun AnimalThumbnailImage(
    species: String,
    localImagePath: String?,
    photoPaths: List<String> = emptyList(),
    contentDescription: String = "Hayvan Fotoğrafı",
    sizeDp: Dp = 56.dp,
    cornerRadiusDp: Dp = 12.dp,
    borderColor: Color = Color(0x3300E676),
    borderWidth: Dp = 1.dp,
    maxDimensionPx: Int = 420,
    modifier: Modifier = Modifier
) {
    val candidatePaths = buildList {
        if (!localImagePath.isNullOrBlank()) add(localImagePath.trim())
        photoPaths.forEach { entry ->
            val trimmed = entry.trim()
            if (trimmed.isNotBlank() && trimmed !in this) add(trimmed)
        }
    }

    val existingLocalPath = candidatePaths.firstOrNull { pathItem ->
        !IsRemoteAnimalImagePath(pathItem) &&
            runCatching { File(pathItem).let { file -> file.exists() && file.isFile } }.getOrDefault(false)
    }
    val remoteUrl = candidatePaths.firstOrNull { pathItem ->
        IsRemoteAnimalImagePath(pathItem)
    }

    val localBitmap = if (existingLocalPath != null) {
        RememberScaledImageBitmap(
            filePath = existingLocalPath,
            maxDimensionPx = maxDimensionPx
        )
    } else {
        null
    }
    val remoteBitmap = if (localBitmap == null && remoteUrl != null) {
        RememberRemoteImageBitmap(
            imageUrl = remoteUrl,
            maxDimensionPx = maxDimensionPx
        )
    } else {
        null
    }

    val shape = RoundedCornerShape(cornerRadiusDp)
    val accentColor = if (species.trim().lowercase(Locale.ROOT) == AnimalRecord.SPECIES_CATTLE) {
        MabisGreenPrimary
    } else {
        MabisCyanSecondary
    }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .background(Color(0xFF071B1E))
            .border(borderWidth, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            localBitmap != null -> {
                Image(
                    bitmap = localBitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            remoteBitmap != null -> {
                Image(
                    bitmap = remoteBitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    painter = painterResource(id = ResolveSpeciesPlaceholderIconRes(species)),
                    contentDescription = contentDescription,
                    tint = accentColor,
                    modifier = Modifier.size((sizeDp.value * 0.48f).dp)
                )
            }
        }
    }
}

/**
 * Yerel dosya yolu veya uzak sunucu URL'si (/animals/..., /map/..., http(s)://) üzerinden
 * tek bir hayvan fotoğrafını güvenli şekilde yükleyip gösterir.
 */
@Composable
fun AnimalAdaptivePhotoCell(
    photoPath: String,
    species: String,
    contentDescription: String = "Hayvan Fotoğrafı",
    cornerRadiusDp: Dp = 10.dp,
    borderColor: Color = Color(0x3300E676),
    maxDimensionPx: Int = 480,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val isRemote = IsRemoteAnimalImagePath(photoPath)
    val localBitmap = if (!isRemote) {
        RememberScaledImageBitmap(filePath = photoPath, maxDimensionPx = maxDimensionPx)
    } else {
        null
    }
    val remoteBitmap = if (isRemote) {
        RememberRemoteImageBitmap(imageUrl = photoPath, maxDimensionPx = maxDimensionPx)
    } else {
        null
    }
    val renderedBitmap = localBitmap ?: remoteBitmap
    val shape = RoundedCornerShape(cornerRadiusDp)
    val clickableModifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF071B1E))
            .border(1.dp, borderColor, shape)
            .then(clickableModifier),
        contentAlignment = Alignment.Center
    ) {
        if (renderedBitmap != null) {
            Image(
                bitmap = renderedBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(id = ResolveSpeciesPlaceholderIconRes(species)),
                contentDescription = contentDescription,
                tint = if (species.trim().lowercase(Locale.ROOT) == AnimalRecord.SPECIES_CATTLE) {
                    MabisGreenPrimary
                } else {
                    MabisCyanSecondary
                },
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Bir hayvanın en fazla 3 fotoğrafını yan yana şerit halinde gösterir (yerel ve uzak URL destekli).
 */
@Composable
fun AnimalPhotoStrip(
    photoPaths: List<String>,
    species: String,
    cellHeightDp: Dp = 74.dp,
    borderColor: Color = Color(0x4400E676),
    modifier: Modifier = Modifier,
    onPhotoClick: ((String) -> Unit)? = null
) {
    val cleanedPhotos = photoPaths.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(3)
    if (cleanedPhotos.isEmpty()) return

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cleanedPhotos.forEach { photoItem ->
            AnimalAdaptivePhotoCell(
                photoPath = photoItem,
                species = species,
                borderColor = borderColor,
                maxDimensionPx = 420,
                modifier = Modifier
                    .weight(1f)
                    .height(cellHeightDp),
                onClick = if (onPhotoClick != null) ({ onPhotoClick(photoItem) }) else null
            )
        }
        repeat(3 - cleanedPhotos.size) {
            Box(modifier = Modifier.weight(1f))
        }
    }
}
