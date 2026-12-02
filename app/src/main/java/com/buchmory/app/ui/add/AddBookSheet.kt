@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.add

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * "Add a book" sheet: search online, scan the barcode on the back cover, or type it in.
 * The barcode scanner is Google's code scanner, so the app needs no camera permission.
 */
@Composable
fun AddBookSheet(
    onDismiss: () -> Unit,
    onSearch: () -> Unit,
    onScanned: (isbn: String) -> Unit,
    onManual: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                "Add a book",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            Option(Icons.Outlined.Search, "Search online", "By title, author or ISBN") {
                onDismiss()
                onSearch()
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp))
            Option(Icons.Outlined.QrCodeScanner, "Scan barcode", "Point the camera at the back cover") {
                val options = GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A)
                    .build()
                GmsBarcodeScanning.getClient(context, options)
                    .startScan()
                    .addOnSuccessListener { barcode ->
                        val value = barcode.rawValue
                        if (value.isNullOrBlank()) {
                            Toast.makeText(context, "Couldn't read that barcode", Toast.LENGTH_SHORT).show()
                        } else {
                            onDismiss()
                            onScanned(value)
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(
                            context,
                            "Barcode scanner unavailable: ${it.message ?: "Google Play services required"}",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp))
            Option(Icons.Outlined.Keyboard, "Enter manually", "Type in the details yourself") {
                onDismiss()
                onManual()
            }
        }
    }
}

@Composable
private fun Option(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
