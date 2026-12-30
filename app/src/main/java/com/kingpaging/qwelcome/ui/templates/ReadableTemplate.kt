package com.kingpaging.qwelcome.ui.templates

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.PLACEHOLDER_LABELS

private val KnownDetails = PLACEHOLDER_LABELS.keys.joinToString("|", transform = Regex::escape).toRegex()

@Composable
internal fun templateDetailNames(): Map<String, String> = PLACEHOLDER_LABELS.mapValues { stringResource(it.value) }

/** [content] for reading only: each detail stands there with the name of its button, in colour. */
@Composable
internal fun readableTemplate(content: String): AnnotatedString =
    namedDetails(content, templateDetailNames(), MaterialTheme.colorScheme.primary)

/** The compact card text without color spans, including any unknown details the card still shows. */
internal fun readableTemplatePreviewText(
    content: String,
    names: Map<String, String>,
): String =
    KnownDetails.replace(MessageTemplate.normalize(compactTemplatePreview(content))) { names.getValue(it.value) }

/** Unknown details stay as they are, because the error text names them the same way. */
internal fun namedDetails(
    content: String,
    names: Map<String, String>,
    color: Color,
): AnnotatedString {
    val text = MessageTemplate.normalize(content)
    return buildAnnotatedString {
        var end = 0
        KnownDetails.findAll(text).forEach { detail ->
            append(text, end, detail.range.first)
            withStyle(SpanStyle(color = color)) { append(names.getValue(detail.value)) }
            end = detail.range.last + 1
        }
        append(text, end, text.length)
    }
}
