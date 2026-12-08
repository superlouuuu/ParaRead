package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.model.BookFormat
import java.io.File
import kotlin.math.abs

@Composable
fun BookCoverArt(
    book: BookEntity,
    modifier: Modifier = Modifier,
    showFormatBadge: Boolean = true
) {
    val shape = RoundedCornerShape(12.dp)
    val coverFile = remember(book.coverPath) {
        book.coverPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val sampleDrawableId = remember(book.coverResName) {
        when (book.coverResName) {
            "img_cover_quiet_mind_1796709941181" -> R.drawable.img_cover_quiet_mind_1796709941181
            "img_cover_autumn_tales_1796709940895" -> R.drawable.img_cover_autumn_tales_1796709940895
            else -> null
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(0.72f)
            .clip(shape)
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = shape
            )
    ) {
        when {
            coverFile != null -> {
                AsyncImage(
                    model = coverFile,
                    contentDescription = stringResource(R.string.cd_book_cover),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            sampleDrawableId != null -> {
                Image(
                    painter = painterResource(id = sampleDrawableId),
                    contentDescription = stringResource(R.string.cd_book_cover),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                EditorialFallbackCover(book = book)
            }
        }

        // Subtle left book spine crease highlight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.16f),
                        0.05f to Color.White.copy(alpha = 0.10f),
                        0.12f to Color.Transparent
                    )
                )
        )

        if (showFormatBadge) {
            val format = BookFormat.fromString(book.format)
            Surface(
                color = Color(0xD91E1915),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Text(
                    text = format.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFAF6EE)
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorialFallbackCover(book: BookEntity) {
    val palettes = remember {
        listOf(
            Color(0xFF2D3A3A) to Color(0xFF192222),
            Color(0xFF5A3320) to Color(0xFF331B10),
            Color(0xFF2C354A) to Color(0xFF181E2C),
            Color(0xFF473E2B) to Color(0xFF292317),
            Color(0xFF4B2E39) to Color(0xFF2A1920)
        )
    }
    val (topColor, bottomColor) = palettes[abs(book.title.hashCode()) % palettes.size]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.32f)
                        .height(2.dp)
                        .background(Color(0xFFE59852))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = Color(0xFFFAF6EE)
                    ),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = book.author,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color(0xFFD5C8B8)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
