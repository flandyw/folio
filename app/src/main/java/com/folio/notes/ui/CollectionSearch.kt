package com.folio.notes.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow

/** Shared by notebook and score collections. The caller owns filtering and debounce. */
@Composable internal fun CollectionSearch(
    query: String, placeholder: String, modifier: Modifier, onQuery: (String) -> Unit,
    onClear: () -> Unit, onSubmit: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        query, onQuery, modifier,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(FolioIcons.Search, null) },
        trailingIcon = if (query.isEmpty()) null else { {
            IconButton({ onClear(); focus.clearFocus() }) { Icon(FolioIcons.Close, "Clear search") }
        } },
        singleLine = true, shape = FolioShapes.shape,
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent,
            unfocusedContainerColor = colors.surfaceContainerHigh, focusedContainerColor = colors.surfaceContainerLowest),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit(); focus.clearFocus() }),
    )
}
