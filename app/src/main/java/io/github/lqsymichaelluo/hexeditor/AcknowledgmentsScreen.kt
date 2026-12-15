package io.github.lqsymichaelluo.hexeditor

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

val thankList = listOf(
    OpenSourceProject(
        name = "Kotlin Standard Library",
        description = R.string.kotlin_stdlib_des,
        license = "Apache-2.0",
        url = "https://github.com/JetBrains/kotlin/tree/master/libraries/stdlib"
    ),
    OpenSourceProject(
        name = "kotlinx.coroutines",
        description = R.string.coroutines_des,
        license = "Apache-2.0",
        url = "https://github.com/Kotlin/kotlinx.coroutines"
    ),
    OpenSourceProject(
        name = "AndroidX Core KTX",
        description = R.string.ktx_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/core"
    ),
    OpenSourceProject(
        name = "AndroidX Annotation",
        description = R.string.annotation_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/annotation"
    ),
    OpenSourceProject(
        name = "AndroidX AppCompat",
        description = R.string.appcompat_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/appcompat"
    ),
    OpenSourceProject(
        name = "AndroidX Lifecycle",
        description = R.string.lifecycle_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/lifecycle"
    ),
    OpenSourceProject(
        name = "AndroidX Activity Compose",
        description = R.string.activity_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/activity"
    ),
    OpenSourceProject(
        name = "AndroidX Navigation Compose",
        description = R.string.nav_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/navigation"
    ),
    OpenSourceProject(
        name = "AndroidX Browser",
        description = R.string.browser_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/browser"
    ),
    OpenSourceProject(
        name = "Compose BOM",
        description = R.string.compose_bom_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/develop/ui/compose/bom"
    ),
    OpenSourceProject(
        name = "Compose Runtime",
        description = R.string.compose_runtime_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-runtime"
    ),
    OpenSourceProject(
        name = "Compose UI",
        description = R.string.compose_ui_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-ui"
    ),
    OpenSourceProject(
        name = "Compose Foundation",
        description = R.string.compose_foundation_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-foundation"
    ),
    OpenSourceProject(
        name = "Compose Animation",
        description = R.string.compose_animation_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-animation"
    ),
    OpenSourceProject(
        name = "Compose Material 3",
        description = R.string.m3_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-material3"
    ),
    OpenSourceProject(
        name = "Compose Material 3 Adaptive",
        description = R.string.adaptive_des,
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive"
    ),
    OpenSourceProject(
        name = "MaterialKolor",
        description = R.string.kolor_des,
        license = "MIT",
        url = "https://github.com/jordond/MaterialKolor"
    ),
    OpenSourceProject(
        name = "Material Design Icons",
        description = R.string.material_icons_des,
        license = "Apache-2.0",
        url = "https://github.com/google/material-design-icons"
    ),
    OpenSourceProject(
        name = "Gson",
        description = R.string.gson_des,
        license = "Apache-2.0",
        url = "https://github.com/google/gson"
    ),
    OpenSourceProject(
        name = "Shizuku",
        description = R.string.shizuku_des,
        license = "Apache-2.0",
        url = "https://github.com/RikkaApps/Shizuku-API"
    ),
    OpenSourceProject(
        name = "LintFile",
        description = R.string.lint_file_des,
        license = "Apache-2.0",
        url = "https://github.com/lumkit/LintFile"
    ),
    OpenSourceProject(
        name = "JUnit 4",
        description = R.string.junit_des,
        license = "Eclipse Public License 1.0",
        url = "https://github.com/junit-team/junit4"
    )
)

@Composable
fun AcknowledgementsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {}

) {
    val context = LocalContext.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.acknowledgements)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.baseline_arrow_back_24),
                            contentDescription = null
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ThankListHeader() }

            items(thankList, key = { it.name }) { project ->
                OpenSourceProjectCard(project) {
                    runCatching {
                        val intent = CustomTabsIntent.Builder()
                            .setShowTitle(true)
                            .build()
                        intent.launchUrl(
                            context,
                            project.url.toUri()
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.thanks_text_2),
                    modifier = Modifier
                        .padding(vertical = 24.dp)
                        .fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ThankListHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_thumb_up),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Text(
            text = stringResource(R.string.open_ack),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = stringResource(R.string.thanks_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OpenSourceProjectCard(
    project: OpenSourceProject,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceBright
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = stringResource(project.description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LicenseBadge(project.license)

                Spacer(Modifier.weight(1f))

                Text(
                    text = domainOf(project.url),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "↗",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun LicenseBadge(license: String) {
    val container = when {
        license.contains("MIT", ignoreCase = true) ->
            MaterialTheme.colorScheme.tertiaryContainer

        license.contains("Apache", ignoreCase = true) ->
            MaterialTheme.colorScheme.secondaryContainer

        else ->
            MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        license.contains("MIT", ignoreCase = true) ->
            MaterialTheme.colorScheme.onTertiaryContainer

        license.contains("Apache", ignoreCase = true) ->
            MaterialTheme.colorScheme.onSecondaryContainer

        else ->
            MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = container
    ) {
        Text(
            text = license,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = content,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun domainOf(url: String): String =
    url.substringAfter("://").substringBefore("/").removePrefix("www.")


data class OpenSourceProject(
    val name: String,
    val description: Int,
    val license: String,
    val url: String
)
