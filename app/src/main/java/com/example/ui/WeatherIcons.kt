package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.WeatherCondition
import com.example.ui.theme.SunYellow
import com.example.ui.theme.WeatherCloudyGray
import com.example.ui.theme.WeatherFogMist
import com.example.ui.theme.WeatherRainBlue
import com.example.ui.theme.WeatherSnowCyan
import com.example.ui.theme.WeatherStormViolet

@Composable
internal fun weatherConditionLabel(condition: WeatherCondition): String = when (condition) {
    WeatherCondition.CLEAR -> stringResource(R.string.weather_condition_clear)
    WeatherCondition.CLOUDY -> stringResource(R.string.weather_condition_cloudy)
    WeatherCondition.RAIN -> stringResource(R.string.weather_condition_rain)
    WeatherCondition.SNOW -> stringResource(R.string.weather_condition_snow)
    WeatherCondition.THUNDERSTORM -> stringResource(R.string.weather_condition_thunderstorm)
    WeatherCondition.FOG -> stringResource(R.string.weather_condition_fog)
}

internal fun weatherConditionColor(condition: WeatherCondition): Color = when (condition) {
    WeatherCondition.CLEAR -> SunYellow
    WeatherCondition.CLOUDY -> WeatherCloudyGray
    WeatherCondition.RAIN -> WeatherRainBlue
    WeatherCondition.SNOW -> WeatherSnowCyan
    WeatherCondition.THUNDERSTORM -> WeatherStormViolet
    WeatherCondition.FOG -> WeatherFogMist
}

internal fun weatherConditionIcon(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.CLEAR -> Icons.Outlined.WbSunny
    WeatherCondition.CLOUDY -> Icons.Outlined.WbCloudy
    WeatherCondition.RAIN -> WeatherRainLinearIcon
    WeatherCondition.SNOW -> Icons.Outlined.AcUnit
    WeatherCondition.THUNDERSTORM -> WeatherThunderLinearIcon
    WeatherCondition.FOG -> WeatherFogLinearIcon
}

private val WeatherRainLinearIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "WeatherRainLinear",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
        ) {
            // Outlined cloud
            moveTo(6.5f, 14.5f)
            lineTo(18.0f, 14.5f)
            arcTo(3.25f, 3.25f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.0f, 8.0f)
            arcTo(5.0f, 5.0f, 0f, isMoreThanHalf = false, isPositiveArc = false, 8.0f, 8.0f)
            arcTo(3.6f, 3.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.5f, 14.5f)
            close()
            // Three slanted rain drops
            moveTo(8.5f, 17.5f)
            lineTo(7.5f, 21.0f)
            moveTo(12.5f, 17.5f)
            lineTo(11.5f, 21.0f)
            moveTo(16.5f, 17.5f)
            lineTo(15.5f, 21.0f)
        }
    }.build()
}

private val WeatherThunderLinearIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "WeatherThunderLinear",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
        ) {
            // Outlined cloud
            moveTo(6.5f, 14.5f)
            lineTo(18.0f, 14.5f)
            arcTo(3.25f, 3.25f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.0f, 8.0f)
            arcTo(5.0f, 5.0f, 0f, isMoreThanHalf = false, isPositiveArc = false, 8.0f, 8.0f)
            arcTo(3.6f, 3.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.5f, 14.5f)
            close()
            // Linear lightning bolt
            moveTo(13.0f, 14.5f)
            lineTo(10.2f, 18.5f)
            lineTo(13.2f, 18.5f)
            lineTo(11.0f, 22.0f)
        }
    }.build()
}

private val WeatherFogLinearIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "WeatherFogLinear",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(4.0f, 8.0f)
            lineTo(20.0f, 8.0f)
            moveTo(6.0f, 12.5f)
            lineTo(18.0f, 12.5f)
            moveTo(4.5f, 17.0f)
            lineTo(16.5f, 17.0f)
        }
    }.build()
}
