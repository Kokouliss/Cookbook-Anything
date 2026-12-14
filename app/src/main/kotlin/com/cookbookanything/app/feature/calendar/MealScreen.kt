package com.cookbookanything.app.feature.calendar

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cookbookanything.app.R
import com.cookbookanything.app.ui.components.AppIconButton
import com.cookbookanything.app.ui.components.CheckRow
import com.cookbookanything.app.ui.theme.appBarColors
import com.cookbookanything.core.domain.cooking.MealStep
import java.util.Date

@Composable
fun MealRoute(serveAt: Long, onBack: () -> Unit, viewModel: MealViewModel) {
    val steps by viewModel.steps.collectAsStateWithLifecycle()
    MealScreen(steps = steps.orEmpty(), serveAt = serveAt, onBack = onBack, onStepDone = viewModel::setStepDone)
}

/** One list for the whole meal: every dish's steps in the order one cook does them, each with the time to start it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealScreen(steps: List<MealStep>, serveAt: Long, onBack: () -> Unit, onStepDone: (String, Boolean) -> Unit) {
    // The phone's own clock style, so a 24-hour phone reads 19:23 and not 7:23 pm.
    val context = LocalContext.current
    val clock = remember(context) { DateFormat.getTimeFormat(context) }
    fun timeBefore(minutes: Int): String = clock.format(Date(serveAt - minutes * 60_000L))

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text(stringResource(R.string.meal_one_list)) },
                navigationIcon = { AppIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), onClick = onBack) },
            )
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            steps.firstOrNull()?.let { first ->
                item {
                    Text(
                        text = stringResource(R.string.meal_serve_start, timeBefore(0), timeBefore(first.startsBefore)),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            items(steps, key = { it.stepId }) { step ->
                if (step.freeBefore >= WORTH_SAYING_MINUTES) {
                    Text(
                        text = stringResource(R.string.meal_free, step.freeBefore),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 92.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = timeBefore(step.startsBefore),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (step.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(92.dp).padding(start = 16.dp, top = 18.dp),
                    )
                    CheckRow(
                        text = step.text,
                        checked = step.done,
                        onCheckedChange = { onStepDone(step.stepId, it) },
                        modifier = Modifier.weight(1f),
                        detail = listOfNotNull(
                            step.recipeTitle,
                            step.unattended.takeIf { it > 0 }?.let { stringResource(R.string.meal_unattended, it) },
                            step.ovenClash?.let { stringResource(R.string.meal_oven_clash, it) },
                        ).joinToString(" · "),
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.meal_guess_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

// A minute or two between steps is not a break.
private const val WORTH_SAYING_MINUTES = 5
