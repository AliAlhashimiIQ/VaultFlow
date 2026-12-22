package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ActionButton
import com.example.ui.theme.Vault

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val c = Vault.colors
    Column(
        Modifier.fillMaxSize().background(c.field).safeDrawingPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Icon(Icons.Rounded.Lock, null, tint = c.brickToday, modifier = Modifier.size(44.dp))
        Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineLarge, color = c.onField)
        ActionButton(stringResource(R.string.lock_open), onUnlock, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
}
