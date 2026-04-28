package com.forge.bridge.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forge.bridge.ui.AuthResult
import com.forge.bridge.ui.BridgeViewModel
import com.forge.bridge.ui.ProviderUiModel
import com.forge.bridge.ui.webview.WebAuthActivity
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: BridgeViewModel) {
    val providers by viewModel.providers.collectAsState()
    val status by viewModel.serverStatus.collectAsState()
    var showAddMenu by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val webAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val token = result.data?.getStringExtra(WebAuthActivity.RESULT_TOKEN)
            val provider = result.data?.getStringExtra(WebAuthActivity.RESULT_PROVIDER) ?: "chatgpt"
            viewModel.handleWebAuthResult(provider, token, null)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.authResult.collectLatest { result ->
            when (result) {
                is AuthResult.Success -> {
                    // Could show snackbar here
                }
                is AuthResult.Failed -> {
                    // Could show error snackbar here
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Forge Bridge", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    // Reset ChatGPT conversation button
                    if (providers.any { it.id == "chatgpt-proxy" && it.status == "Connected" }) {
                        IconButton(onClick = { viewModel.resetChatGptConversation() }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "New ChatGPT conversation",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddMenu = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add provider")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            StatusCard(status = status)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Providers",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn {
                items(providers) { provider ->
                    ProviderCard(
                        provider = provider,
                        onDelete = { viewModel.removeProvider(provider.id) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            if (providers.isEmpty()) {
                EmptyState()
            }
        }
    }

    if (showAddMenu) {
        AlertDialog(
            onDismissRequest = { showAddMenu = false },
            title = { Text("Add Provider") },
            text = {
                Column {
                    Text(
                        "Official API (Stable)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                    )
                    TextButton(
                        onClick = {
                            showAddMenu = false
                            showApiKeyDialog = "openai"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("➕ OpenAI (API Key)")
                    }
                    TextButton(
                        onClick = {
                            showAddMenu = false
                            showApiKeyDialog = "anthropic"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("➕ Anthropic (API Key)")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        "Proxy Tier (Unofficial)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                    )
                    TextButton(
                        onClick = {
                            showAddMenu = false
                            val intent = viewModel.getWebAuthIntent("chatgpt")
                            webAuthLauncher.launch(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🔐 ChatGPT (Web Login)")
                    }
                    TextButton(
                        onClick = {
                            showAddMenu = false
                            val intent = viewModel.getWebAuthIntent("claude")
                            webAuthLauncher.launch(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🔐 Claude (Web Login)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddMenu = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    showApiKeyDialog?.let { provider ->
        val (title, providerId, name, type) = when (provider) {
            "openai" -> Quad("Add OpenAI", "openai-api", "OpenAI", "OPENAI")
            "anthropic" -> Quad("Add Anthropic", "anthropic-api", "Anthropic", "ANTHROPIC")
            else -> Quad("Add Provider", provider, provider, "UNKNOWN")
        }

        ApiKeyDialog(
            title = title,
            onDismiss = { showApiKeyDialog = null },
            onConfirm = { key ->
                viewModel.addApiKeyProvider(providerId, key, name, type)
                showApiKeyDialog = null
            }
        )
    }
}

// Helper for 4 values
data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun StatusCard(status: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isRunning = status.contains("Running")
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                Box(
                    modifier = Modifier
                        .size(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Status dot
                }
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ProviderCard(provider: ProviderUiModel, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Status: ${provider.status}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (provider.status == "Connected") 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Models: ${provider.models.take(3).joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (provider.features.contains("file_upload") || provider.features.contains("browsing") || provider.features.contains("thinking")) {
                    Text(
                        text = "✨ ${provider.features.filter { it in listOf("file_upload", "browsing", "memory", "thinking") }.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Remove",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No providers configured",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tap + to add OpenAI, Anthropic, or login via web",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun ApiKeyDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var apiKey by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text("Enter your API key. Stored encrypted on device.")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (apiKey.isNotBlank()) onConfirm(apiKey) },
                enabled = apiKey.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
