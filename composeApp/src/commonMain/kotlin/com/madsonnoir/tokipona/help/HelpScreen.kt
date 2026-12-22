package com.madsonnoir.tokipona.help

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.madsonnoir.tokipona.SystemBackHandler
import com.madsonnoir.tokipona.TranslatorViewModel
import com.madsonnoir.tokipona.UiState
import com.madsonnoir.tokipona.UiTags
import com.madsonnoir.tokipona.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * The help: a list of [HELP_TOPICS], and each topic's page of steps with screenshots. The back arrow (or the system
 * Back on Android) goes from a topic to the list, and from the list back to the translator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpScreen(state: UiState, viewModel: TranslatorViewModel) {
    val topic = HELP_TOPICS.firstOrNull { it.id == state.helpTopic }
    val back = { if (topic != null) viewModel.onHelpTopic(null) else viewModel.onHelpOpen(false) }
    SystemBackHandler(back)
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(topic?.title ?: "Help") },
                navigationIcon = {
                    IconButton(onClick = back, modifier = Modifier.testTag(UiTags.HELP_BACK)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).testTag(UiTags.HELP_SCREEN), contentAlignment = Alignment.TopCenter) {
            if (topic == null) TopicList(viewModel::onHelpTopic) else TopicPage(topic)
        }
    }
}

/** Every topic, with its summary; tapping one opens it. */
@Composable
private fun TopicList(onOpen: (String) -> Unit) {
    LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
        item {
            Text(
                "How to use the app, one thing at a time.",
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(HELP_TOPICS, key = { it.id }) { topic ->
            ListItem(
                modifier = Modifier.clickable { onOpen(topic.id) }.testTag(UiTags.helpTopic(topic.id)),
                supportingContent = { Text(topic.summary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
            ) {
                Text(topic.title) // the headline
            }
            HorizontalDivider()
        }
    }
}

/** One topic: its steps in order, each with its screenshot. */
@Composable
private fun TopicPage(topic: HelpTopic) {
    Column(
        Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp).testTag(UiTags.helpPage(topic.id)),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(topic.summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (step in topic.steps) {
            Text(step.text, style = MaterialTheme.typography.bodyLarge)
            step.image?.let { HelpScreenshot(it, topic.title) }
        }
    }
}

/**
 * The screenshot [name] from this platform's own set (composeResources/files/help/[helpImageFolder]/[name].png),
 * shown whole and no taller than most screens; [description] is read out by screen readers. Shows a note instead if
 * the picture is missing.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun HelpScreenshot(name: String, description: String) {
    // null while loading; Result.failure if the file is missing or unreadable
    val loaded by produceState<Result<ImageBitmap>?>(null, name) {
        value = withContext(Dispatchers.Default) {
            runCatching { Res.readBytes("files/help/$helpImageFolder/$name.png").decodeToImageBitmap() }
        }
    }
    val shape = RoundedCornerShape(12.dp)
    val bitmap = loaded?.getOrNull()
    when {
        bitmap != null -> Image(
            bitmap, contentDescription = "Screenshot: $description",
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).testTag(UiTags.helpImage(name)),
            contentScale = ContentScale.Fit,
        )
        loaded != null -> Text(
            "(Picture unavailable)",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
