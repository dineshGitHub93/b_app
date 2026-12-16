package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Blender
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class ProductIconSpec(
    val key: String,
    val label: String,
    val accentColor: Color,
    val bgTint: Color,
    val vectorIcon: ImageVector? = null
)

object ProductIconCatalog {

    val allIcons: List<ProductIconSpec> = listOf(
        ProductIconSpec("juice_orange", "Orange Juice", Color(0xFFFF6B2C), Color(0xFFFFEAE0)),
        ProductIconSpec("juice_mango", "Mango Juice", Color(0xFFF59E0B), Color(0xFFFFF3D1)),
        ProductIconSpec("juice_watermelon", "Watermelon", Color(0xFFEF4444), Color(0xFFFFE4E6)),
        ProductIconSpec("juice_green", "Green Detox", Color(0xFF0D7C66), Color(0xFFD6F5EC)),
        ProductIconSpec("juice_berry", "Berry / Pom", Color(0xFFBE185D), Color(0xFFFCE7F3)),
        ProductIconSpec("juice_pineapple", "Pineapple", Color(0xFFEAB308), Color(0xFFFEF9C3)),
        ProductIconSpec("smoothie_berry", "Berry Smoothie", Color(0xFF7C3AED), Color(0xFFEDE9FE), Icons.Rounded.Blender),
        ProductIconSpec("smoothie_cup", "Creamy Shake", Color(0xFFD97706), Color(0xFFFEF3C7), Icons.Rounded.LocalDrink),
        ProductIconSpec("shot_ginger", "Wellness Shot", Color(0xFFEA580C), Color(0xFFFFEDD5), Icons.Rounded.Spa),
        ProductIconSpec("coffee_iced", "Iced Coffee", Color(0xFF6B4423), Color(0xFFF3EAE1), Icons.Rounded.LocalCafe),
        ProductIconSpec("coffee_hot", "Hot Tea / Cafe", Color(0xFF9A3412), Color(0xFFFFEDD5), Icons.Rounded.Coffee),
        ProductIconSpec("snack_bowl", "Fruit Bowl", Color(0xFF059669), Color(0xFFD1FAE5), Icons.Rounded.Restaurant),
        ProductIconSpec("snack_bakery", "Bakery", Color(0xFFB45309), Color(0xFFFEF3C7), Icons.Rounded.BakeryDining),
        ProductIconSpec("snack_icecream", "Frozen Treat", Color(0xFFDB2777), Color(0xFFFCE7F3), Icons.Rounded.Icecream),
        ProductIconSpec("snack_burger", "Quick Bite", Color(0xFFDC2626), Color(0xFFFEE2E2), Icons.Rounded.LunchDining),
        ProductIconSpec("water_bottle", "Bottled Drink", Color(0xFF0284C7), Color(0xFFE0F2FE), Icons.Rounded.WaterDrop),
        ProductIconSpec("retail_bag", "Shop Item", Color(0xFF475569), Color(0xFFE2E8F0), Icons.Rounded.ShoppingBag)
    )

    val categoryIcons: List<Pair<String, ImageVector>> = listOf(
        "cat_citrus" to Icons.Rounded.LocalBar,
        "cat_smoothie" to Icons.Rounded.Blender,
        "cat_detox" to Icons.Rounded.Eco,
        "cat_snack" to Icons.Rounded.Fastfood,
        "cat_cafe" to Icons.Rounded.LocalCafe,
        "cat_retail" to Icons.Rounded.Inventory2
    )

    fun specFor(key: String): ProductIconSpec =
        allIcons.firstOrNull { it.key == key } ?: allIcons.first()

    fun categoryVector(key: String): ImageVector =
        categoryIcons.firstOrNull { it.first == key }?.second ?: Icons.Rounded.LocalBar
}

@Composable
fun ProductVisualBadge(
    iconKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    val spec = ProductIconCatalog.specFor(iconKey)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        spec.bgTint,
                        spec.accentColor.copy(alpha = 0.18f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        when (iconKey) {
            "juice_orange", "juice_mango", "juice_watermelon", "juice_green", "juice_berry", "juice_pineapple" -> {
                JuiceCupCanvasIcon(
                    liquidColor = spec.accentColor,
                    isGreen = iconKey == "juice_green",
                    isWatermelon = iconKey == "juice_watermelon",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = spec.vectorIcon ?: Icons.Rounded.LocalDrink,
                    contentDescription = spec.label,
                    tint = spec.accentColor,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
        }
    }
}

@Composable
private fun JuiceCupCanvasIcon(
    liquidColor: Color,
    isGreen: Boolean,
    isWatermelon: Boolean,
    modifier: Modifier = Modifier
) {
    val rimColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Straw
        drawLine(
            color = if (isGreen) Color(0xFFFF5A36) else Color(0xFF0D7C66),
            start = Offset(w * 0.54f, h * 0.45f),
            end = Offset(w * 0.72f, h * 0.08f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )

        // Citrus/fruit garnish on cup rim
        drawCircle(
            color = if (isWatermelon) Color(0xFF16A34A) else liquidColor.copy(alpha = 0.9f),
            radius = w * 0.18f,
            center = Offset(w * 0.27f, h * 0.28f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = w * 0.10f,
            center = Offset(w * 0.27f, h * 0.28f)
        )

        // Cup liquid body (trapezoid)
        val liquidPath = Path().apply {
            moveTo(w * 0.27f, h * 0.44f)
            lineTo(w * 0.73f, h * 0.44f)
            lineTo(w * 0.66f, h * 0.88f)
            lineTo(w * 0.34f, h * 0.88f)
            close()
        }
        drawPath(path = liquidPath, color = liquidColor)

        // Cup glass outline
        val glassPath = Path().apply {
            moveTo(w * 0.23f, h * 0.30f)
            lineTo(w * 0.77f, h * 0.30f)
            lineTo(w * 0.68f, h * 0.90f)
            lineTo(w * 0.32f, h * 0.90f)
            close()
        }
        drawPath(
            path = glassPath,
            color = rimColor,
            style = Stroke(width = w * 0.06f)
        )

        // Highlight reflection on glass
        drawRoundRect(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset(w * 0.36f, h * 0.50f),
            size = Size(w * 0.07f, h * 0.28f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}
