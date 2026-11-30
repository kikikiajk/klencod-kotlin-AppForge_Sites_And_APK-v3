package com.appforge.ide

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppForgeMainScreen(state: AppState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCreateDialog by remember { mutableStateOf(false) }
    var importMakesApk by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val txt = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "index.html"
                if (txt.isNotBlank()) {
                    state.importHtml(name, txt, importMakesApk)
                }
            } catch (e: Exception) {
                state.error = e.localizedMessage
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AppForge") },
                actions = {
                    IconButton(onClick = {
                        importMakesApk = false
                        picker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    }) {
                        Icon(Icons.Default.UploadFile, contentDescription = "ملف HTML")
                    }
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "جديد")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = state.tabIndex == 0,
                    onClick = { state.tabIndex = 0 },
                    icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    label = { Text("المشاريع") }
                )
                NavigationBarItem(
                    selected = state.tabIndex == 1,
                    onClick = { state.tabIndex = 1 },
                    icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    label = { Text("الكود") }
                )
                NavigationBarItem(
                    selected = state.tabIndex == 2,
                    onClick = { state.tabIndex = 2 },
                    icon = { Icon(Icons.Default.Preview, contentDescription = null) },
                    label = { Text("المعاينة") }
                )
                NavigationBarItem(
                    selected = state.tabIndex == 3,
                    onClick = { state.tabIndex = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("التوكن والنشر") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (state.tabIndex) {
                0 -> ProjectsListTab(
                    state = state,
                    onNewSite = { state.addProject("موقعي", ProjectKind.HTML_SITE) },
                    onNew = { showCreateDialog = true },
                    onPickSite = {
                        importMakesApk = false
                        picker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    },
                    onPickApk = {
                        importMakesApk = true
                        picker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    }
                )
                1 -> CodeTab(state = state)
                2 -> PreviewTab(state = state)
                3 -> TokenAndPublishTab(
                    state = state,
                    onPublish = { sub ->
                        val proj = state.activeProject ?: return@TokenAndPublishTab
                        scope.launch {
                            state.busy = true
                            state.error = null
                            state.message = null
                            val res = GitHubClient.runForProject(
                                token = state.token,
                                ownerInput = state.owner,
                                siteRepoInput = state.siteRepo,
                                project = proj,
                                subPathSite = sub
                            )
                            state.busy = false
                            if (res.ok && res.url != null) {
                                state.setProjectOutputUrl(proj.id, res.url)
                                state.message = "${res.msg}: ${res.url}"
                            } else {
                                state.error = res.msg
                            }
                        }
                    }
                )
            }

            if (showCreateDialog) {
                CreateProjectDialog(
                    onDismiss = { showCreateDialog = false },
                    onConfirm = { name, kind ->
                        state.addProject(name, kind)
                        showCreateDialog = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ProjectsListTab(
    state: AppState,
    onNewSite: () -> Unit,
    onNew: () -> Unit,
    onPickSite: () -> Unit,
    onPickApk: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onNewSite, modifier = Modifier.weight(1f)) {
                    Text("إنشاء موقع")
                }
                OutlinedButton(onClick = onNew, modifier = Modifier.weight(1f)) {
                    Text("مشروع جديد")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onPickSite, modifier = Modifier.weight(1f)) {
                    Text("ملف HTML -> موقع")
                }
                OutlinedButton(onClick = onPickApk, modifier = Modifier.weight(1f)) {
                    Text("ملف HTML -> APK")
                }
            }
        }

        items(state.projects, key = { it.id }) { proj ->
            val selected = state.activeProject?.id == proj.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        state.activeProject = proj
                        state.activeFileIndex = 0
                        state.tabIndex = 1
                    },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(proj.name, style = MaterialTheme.typography.titleMedium)
                    Text(proj.kind.label, style = MaterialTheme.typography.bodySmall)
                    if (proj.outputUrl != null) {
                        Text(proj.outputUrl!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeTab(state: AppState) {
    val proj = state.activeProject ?: return
    val idx = state.activeFileIndex.coerceIn(0, (proj.files.size - 1).coerceAtLeast(0))
    val file = proj.files[idx]
    var text by remember(proj.id, idx) { mutableStateOf(file.content) }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            proj.files.forEachIndexed { i, f ->
                FilterChip(
                    selected = i == idx,
                    onClick = { state.activeFileIndex = i },
                    label = { Text(f.path.substringAfterLast('/')) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                state.updateFile(it)
            },
            modifier = Modifier.fillMaxSize(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        )
    }
}

@Composable
private fun PreviewTab(state: AppState) {
    val proj = state.activeProject
    val htmlFile = proj?.files?.firstOrNull { it.path.endsWith(".html") }
    val cur = proj?.files?.getOrNull(state.activeFileIndex)

    val html = if (htmlFile != null) {
        htmlFile.content
    } else {
        val safe = (cur?.content ?: "").replace("<", "&lt;").replace(">", "&gt;")
        "<html><body style='background:#121212;color:#fff;padding:16px;'><pre>$safe</pre></body></html>"
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
            }
        },
        update = { it.loadDataWithBaseURL("https://localhost/", html, "text/html", "UTF-8", null) }
    )
}

@Composable
private fun TokenAndPublishTab(
    state: AppState,
    onPublish: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    var tok by remember { mutableStateOf(state.token) }
    var own by remember { mutableStateOf(state.owner) }
    var repo by remember { mutableStateOf(state.siteRepo) }
    var subPath by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedButton(
                onClick = {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens")))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("فتح GitHub وإنشاء Token")
            }
        }

        item {
            OutlinedTextField(
                value = tok,
                onValueChange = { tok = it },
                label = { Text("GitHub Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = own,
                onValueChange = { own = it },
                label = { Text("اسم المستخدم في GitHub (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = repo,
                onValueChange = { repo = it },
                label = { Text("مستودع مواقع HTML") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = subPath, onCheckedChange = { subPath = it })
                Spacer(Modifier.width(8.dp))
                Text("مسار مستقل لكل موقع HTML")
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { state.saveTokenSettings(tok, own, repo) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("حفظ التوكن")
                }
                Button(
                    onClick = {
                        state.saveTokenSettings(tok, own, repo)
                        onPublish(subPath)
                    },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(if (state.busy) "جاري التنفيذ..." else "إنشاء موقع / بناء APK")
                }
            }
        }

        val outUrl = state.activeProject?.outputUrl
        if (outUrl != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الرابط الناتج:")
                        Text(outUrl, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("url", outUrl))
                                Toast.makeText(ctx, "تم النسخ", Toast.LENGTH_SHORT).show()
                            }) { Text("نسخ") }
                            OutlinedButton(onClick = {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(outUrl)))
                            }) { Text("فتح") }
                        }
                    }
                }
            }
        }

        if (state.message != null) {
            item { Text(state.message!!, color = MaterialTheme.colorScheme.secondary) }
        }
        if (state.error != null) {
            item { Text(state.error!!, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, ProjectKind) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ProjectKind.HTML_SITE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مشروع جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("الاسم") },
                    singleLine = true
                )
                ProjectKind.entries.forEach { k ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { kind = k }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = kind == k, onClick = { kind = k })
                        Text(k.label)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.ifBlank { "مشروع" }, kind) }) {
                Text("إنشاء")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
