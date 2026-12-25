```kotlin
package com.example.omnifile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.*
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : ComponentActivity() {

    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permissions handled gracefully inside Compose UI */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request legacy storage permissions on Android 10 and below
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            storagePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }

        setContent {
            XpoloreUniversalTheme {
                XpoloreUniversalApp()
            }
        }
    }
}

/**
 * Clean Material 3 Theme adapting to system light/dark mode.
 */
@Composable
fun XpoloreUniversalTheme(content: @Composable () -> Unit) {
    val colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFF6366F1),
            secondary = Color(0xFF10B981),
            background = Color(0xFF0F172A),
            surface = Color(0xFF1E293B),
            onSurface = Color(0xFFF8FAFC)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF4F46E5),
            secondary = Color(0xFF059669),
            background = Color(0xFFF8FAFC),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

/**
 * Main App Scaffold with Bottom Navigation for Files, Converter, and App Manager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XpoloreUniversalApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var fileToConvert by remember { mutableStateOf<File?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FolderSpecial,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (selectedTab) {
                                0 -> "xpolore universal"
                                1 -> "File Converter"
                                else -> "App Manager"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Folder, contentDescription = "Files") },
                    label = { Text("Files") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Transform, contentDescription = "Convert") },
                    label = { Text("Convert") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Apps, contentDescription = "Apps") },
                    label = { Text("Apps") }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (selectedTab) {
                0 -> FileExplorerScreen(
                    onSendToConverter = { file ->
                        fileToConvert = file
                        selectedTab = 1
                    }
                )
                1 -> ConverterScreen(
                    selectedFile = fileToConvert,
                    onClearFile = { fileToConvert = null }
                )
                2 -> AppManagerScreen()
            }
        }
    }
}

/* ============================================================================
 * 1. FILE EXPLORER SCREEN
 * ============================================================================ */
@Composable
fun FileExplorerScreen(onSendToConverter: (File) -> Unit) {
    val context = LocalContext.current
    var hasAllFilesAccess by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else true
        )
    }

    var currentDir by remember { mutableStateOf(Environment.getExternalStorageDirectory()) }
    var searchQuery by remember { mutableStateOf("") }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val filesList by remember(currentDir, searchQuery, refreshTrigger, hasAllFilesAccess) {
        derivedStateOf {
            try {
                val rawFiles = currentDir.listFiles()?.toList() ?: emptyList()
                rawFiles
                    .filter { it.name.contains(searchQuery, ignoreCase = true) }
                    .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        // Permission banner for Android 11+ (MANAGE_EXTERNAL_STORAGE)
        AnimatedVisibility(visible = !hasAllFilesAccess) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "All-Files Access Required",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        "Grant permission to browse, read, and convert all file types on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        }
                    ) {
                        Text("Grant Permission")
                    }
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            hasAllFilesAccess = Environment.isExternalStorageManager()
                        }
                    }) {
                        Text("I Already Granted It (Refresh)")
                    }
                }
            }
        }

        // Navigation Header & Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val parent = currentDir.parentFile
                    if (parent != null && parent.canRead()) {
                        currentDir = parent
                    }
                },
                enabled = currentDir.absolutePath != Environment.getExternalStorageDirectory().absolutePath
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go Up")
            }
            Text(
                text = currentDir.absolutePath.replace(
                    Environment.getExternalStorageDirectory().absolutePath, "Internal Storage"
                ),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { refreshTrigger++ }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search files...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )

        // File List
        if (filesList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No files found in this folder.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filesList, key = { it.absolutePath }) { file ->
                    FileRowItem(
                        file = file,
                        onOpen = {
                            if (file.isDirectory) {
                                currentDir = file
                            } else {
                                openAnyFile(context, file)
                            }
                        },
                        onConvert = { onSendToConverter(file) },
                        onDelete = {
                            try {
                                if (file.deleteRecursively()) {
                                    Toast.makeText(context, "Deleted ${file.name}", Toast.LENGTH_SHORT).show()
                                    refreshTrigger++
                                } else {
                                    Toast.makeText(context, "Could not delete file", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FileRowItem(
    file: File,
    onOpen: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getFileIcon(file),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val details = if (file.isDirectory) {
                    val count = file.list()?.size ?: 0
                    "$count items"
                } else {
                    "${formatFileSize(file.length())} • ${formatDate(file.lastModified())}"
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }

            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (!file.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Convert Format") },
                            leadingIcon = { Icon(Icons.Default.Transform, null) },
                            onClick = {
                                showMenu = false
                                onConvert()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

/* ============================================================================
 * 2. FILE CONVERTER SCREEN
 * ============================================================================ */
@Composable
fun ConverterScreen(selectedFile: File?, onClearFile: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var targetFormat by remember(selectedFile) {
        mutableStateOf(
            when (selectedFile?.extension?.lowercase()) {
                "png", "jpg", "jpeg", "webp", "bmp" -> "PNG"
                "txt", "csv", "json", "md", "log" -> "TXT"
                else -> "ZIP"
            }
        )
    }
    var isConverting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val availableFormats = remember(selectedFile) {
        when (selectedFile?.extension?.lowercase()) {
            "png", "jpg", "jpeg", "webp", "bmp" -> listOf("PNG", "JPG", "WEBP", "ZIP")
            "txt", "csv", "json", "md", "log" -> listOf("TXT", "JSON", "CSV", "MD", "ZIP")
            else -> listOf("ZIP")
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (selectedFile == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Transform,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No File Selected", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Go to the Files tab, tap the 3-dot menu on any file, and choose 'Convert Format'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(getFileIcon(selectedFile), null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedFile.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Size: ${formatFileSize(selectedFile.length())}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                        IconButton(onClick = onClearFile) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Select Target Format:", fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableFormats.forEach { fmt ->
                            FilterChip(
                                selected = targetFormat == fmt,
                                onClick = { targetFormat = fmt },
                                label = { Text(fmt) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            isConverting = true
                            statusMessage = null
                            scope.launch {
                                val result = performConversion(selectedFile, targetFormat)
                                isConverting = false
                                statusMessage = result
                                Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = !isConverting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isConverting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Converting...")
                        } else {
                            Icon(Icons.Default.Check, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Convert to $targetFormat")
                        }
                    }

                    statusMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * 3. APP MANAGER (UNINSTALL APPS) SCREEN
 * ============================================================================ */
data class InstalledAppInfo(
    val name: String,
    val packageName: String,
    val apkSize: Long
)

@Composable
fun AppManagerScreen() {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val installedApps by remember(refreshTrigger) {
        derivedStateOf {
            val pm = context.packageManager
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }

            packages
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 } // Show user-installed apps
                .map { app ->
                    val size = try {
                        File(app.sourceDir).length()
                    } catch (e: Exception) { 0L }
                    InstalledAppInfo(
                        name = pm.getApplicationLabel(app).toString(),
                        packageName = app.packageName,
                        apkSize = size
                    )
                }
                .sortedBy { it.name.lowercase() }
        }
    }

    val filteredApps = installedApps.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
            it.packageName.contains(searchQuery, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { refreshTrigger++ }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Apps")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "${filteredApps.size} user apps installed",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filteredApps, key = { it.packageName }) { app ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Android, null, tint = MaterialTheme.colorScheme.secondary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("APK Size: ${formatFileSize(app.apkSize)}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                        FilledTonalButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DELETE).apply {
                                    data = Uri.parse("package:${app.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Text("Uninstall")
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * UTILITY FUNCTIONS (File Opening, Conversion Engine, Formatting)
 * ============================================================================ */

private fun openAnyFile(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val extension = file.extension.lowercase()
        val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open with"))
    } catch (e: Exception) {
        Toast.makeText(context, "No app found to open this file type.", Toast.LENGTH_SHORT).show()
    }
}

private suspend fun performConversion(source: File, targetFormat: String): String = withContext(Dispatchers.IO) {
    try {
        val baseName = source.nameWithoutExtension
        val parent = source.parentFile ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val outputFile = File(parent, "${baseName}_converted.${targetFormat.lowercase()}")

        when (targetFormat.uppercase()) {
            "PNG", "JPG", "WEBP" -> {
                val bitmap = BitmapFactory.decodeFile(source.absolutePath)
                    ?: return@withContext "Error: Could not decode image file."
                val compressFormat = when (targetFormat.uppercase()) {
                    "PNG" -> Bitmap.CompressFormat.PNG
                    "WEBP" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                    else -> Bitmap.CompressFormat.JPEG
                }
                FileOutputStream(outputFile).use { out ->
                    bitmap.compress(compressFormat, 92, out)
                }
                bitmap.recycle()
                "Saved: ${outputFile.name}"
            }
            "ZIP" -> {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { zos ->
                    FileInputStream(source).use { fis ->
                        val entry = ZipEntry(source.name)
                        zos.putNextEntry(entry)
                        fis.copyTo(zos)
                        zos.closeEntry()
                    }
                }
                "Archived: ${outputFile.name}"
            }
            "TXT", "JSON", "CSV", "MD" -> {
                val content = source.readText()
                outputFile.writeText(content)
                "Converted: ${outputFile.name}"
            }
            else -> "Unsupported format: $targetFormat"
        }
    } catch (e: Exception) {
        "Conversion failed: ${e.localizedMessage}"
    }
}

private fun getFileIcon(file: File): ImageVector {
    if (file.isDirectory) return Icons.Default.Folder
    return when (file.extension.lowercase()) {
        "jpg", "jpeg", "png", "webp", "gif", "bmp" -> Icons.Default.Image
        "mp4", "mkv", "avi", "mov", "webm" -> Icons.Default.VideoFile
        "mp3", "wav", "ogg", "flac", "m4a" -> Icons.Default.AudioFile
        "pdf" -> Icons.Default.PictureAsPdf
        "zip", "rar", "7z", "tar", "gz" -> Icons.Default.FolderZip
        "apk" -> Icons.Default.Android
        "txt", "md", "json", "csv", "xml", "html", "kt", "java", "py" -> Icons.Default.Description
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return DecimalFormat("#,##0.#").format(bytes / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
}

private fun formatDate(timestamp: Long): String {
    return SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestamp))
}
```
