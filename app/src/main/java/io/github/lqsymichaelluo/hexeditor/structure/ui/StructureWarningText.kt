package io.github.lqsymichaelluo.hexeditor.structure.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.lqsymichaelluo.hexeditor.R
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisIssue
import io.github.lqsymichaelluo.hexeditor.structure.model.AnalysisWarning
import java.util.Locale

@Composable
internal fun structureWarningText(warning: AnalysisWarning): String {
    val message = stringResource(when (warning.issue) {
        AnalysisIssue.SIGNATURE -> R.string.structure_issue_signature
        AnalysisIssue.ASSERTION -> R.string.structure_issue_assertion
        AnalysisIssue.BOUNDS -> R.string.structure_issue_bounds
        AnalysisIssue.READ -> R.string.structure_issue_read
        AnalysisIssue.EXPRESSION -> R.string.structure_issue_expression
        AnalysisIssue.LIMIT -> R.string.structure_issue_limit
        AnalysisIssue.NO_PROGRESS -> R.string.structure_issue_progress
        AnalysisIssue.TERMINATOR -> R.string.structure_issue_terminator
        AnalysisIssue.VARINT -> R.string.structure_issue_varint
    })
    val detail = warning.detail?.takeIf(String::isNotBlank)?.let {
        stringResource(R.string.structure_warning_detail, message, it)
    } ?: message
    return stringResource(
        R.string.structure_warning_location, warning.field, warning.offset.toString(16).uppercase(Locale.ROOT), detail
    )
}
