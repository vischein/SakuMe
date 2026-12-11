package com.sakume.personalfinance.ui.components

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Modifier

fun Modifier.touchTarget(): Modifier = this.minimumInteractiveComponentSize()
