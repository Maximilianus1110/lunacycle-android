package de.lunacycle.app.ui.screens.knowledge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BotanicalScreenBackdrop
import de.lunacycle.app.ui.components.JournalPaperCard
import de.lunacycle.app.ui.test.TestTags

private data class KnowledgeArticle(
    val id: String,
    val titleRes: Int,
    val bodyRes: Int,
    val icon: ImageVector,
)

private val KNOWLEDGE_ARTICLES = listOf(
    KnowledgeArticle("phases", R.string.knowledge_phases_title, R.string.knowledge_phases_body, Icons.Default.Spa),
    KnowledgeArticle("fertile", R.string.knowledge_fertile_title, R.string.knowledge_fertile_body, Icons.Default.LocalFlorist),
    KnowledgeArticle("nfp", R.string.knowledge_nfp_title, R.string.knowledge_nfp_body, Icons.Default.Thermostat),
    KnowledgeArticle("limits", R.string.knowledge_limits_title, R.string.knowledge_limits_body, Icons.Default.Eco),
    KnowledgeArticle("medical", R.string.knowledge_medical_title, R.string.knowledge_medical_body, Icons.Default.FavoriteBorder),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BotanicalScreenBackdrop(modifier = modifier) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.knowledge_title),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    },
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag(TestTags.KNOWLEDGE_SCREEN),
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                KNOWLEDGE_ARTICLES.forEach { article ->
                    JournalPaperCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.KNOWLEDGE_CARD_PREFIX + article.id),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = article.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(article.titleRes),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(article.bodyRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
