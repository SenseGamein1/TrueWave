package com.truewave.callerid.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.components.CallerProfileCard
import com.truewave.callerid.ui.components.ShimmerLookupCard
import com.truewave.callerid.ui.components.TrueWaveCard
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.util.PhoneNormalizer

@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    modifier: Modifier = Modifier
) {
    val query by viewModel.searchQuery.collectAsState()
    val result by viewModel.searchResult.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val clipboardNumber by viewModel.clipboardNumber.collectAsState()
    val history by viewModel.searchHistory.collectAsState()
    val cachedCallers by viewModel.cachedCallers.collectAsState()

    val instantMatches = remember(query, cachedCallers) {
        val q = query.trim()
        if (q.length < 2) emptyList()
        else cachedCallers.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.normalizedNumber.contains(q, ignoreCase = true) ||
                it.carrier.contains(q, ignoreCase = true)
        }.take(5)
    }

    var showNumpad by remember { mutableStateOf(false) }
    var ccDropdownExpanded by remember { mutableStateOf(false) }
    val countryCodes = listOf("+91" to "IN", "+1" to "US", "+44" to "UK", "+971" to "AE", "+65" to "SG", "+61" to "AU", "+49" to "DE")

    LaunchedEffect(Unit) {
        viewModel.checkClipboardForNumber()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Reverse Number Lookup",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Smart Clipboard Auto-Detect Pill
        if (!clipboardNumber.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentPasteSearch, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text(
                                text = "Lookup copied: ${PhoneNormalizer.formatDisplay(clipboardNumber!!)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = {
                                    val target = clipboardNumber!!
                                    viewModel.dismissClipboardHint()
                                    viewModel.performSearch(target)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Lookup")
                            }
                            IconButton(onClick = { viewModel.dismissClipboardHint() }) {
                                Icon(Icons.Rounded.Close, "Dismiss")
                            }
                        }
                    }
                }
            }
        }

        // Unified Material You Search Dock
        item {
            val style = LocalTrueWaveThemeStyle.current
            TrueWaveCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                    alpha = if (style.isBasicLightweight) 0.5f else 1f
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box {
                        FilledTonalButton(
                            onClick = { ccDropdownExpanded = true },
                            shape = style.pillShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(settings.defaultCountryCode, fontWeight = FontWeight.Bold)
                        }
                        DropdownMenu(
                            expanded = ccDropdownExpanded,
                            onDismissRequest = { ccDropdownExpanded = false }
                        ) {
                            countryCodes.forEach { (code, iso) ->
                                DropdownMenuItem(
                                    text = { Text("$iso ($code)") },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(defaultCountryCode = code) }
                                        ccDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    TextField(
                        value = query,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search name or phone number...") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.performSearch() }),
                        trailingIcon = {
                            Row {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Rounded.Clear, "Clear")
                                    }
                                }
                                IconButton(onClick = { showNumpad = !showNumpad }) {
                                    Icon(Icons.Rounded.Dialpad, "Quick Numpad")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            val style = LocalTrueWaveThemeStyle.current
            Button(
                onClick = { viewModel.performSearch() },
                enabled = query.isNotBlank() && !isSearching,
                shape = style.pillShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isSearching) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Rounded.Search, null)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isSearching) "Searching..." else "Lookup Caller Identity")
            }
        }

        // Quick T9 Numpad
        if (showNumpad) {
            item {
                QuickNumpad(
                    onDigit = { d -> viewModel.setSearchQuery(query + d) },
                    onBackspace = { if (query.isNotEmpty()) viewModel.setSearchQuery(query.dropLast(1)) },
                    onCall = { if (query.isNotBlank()) viewModel.dialNumber(query) }
                )
            }
        }

        // Instant Local Matches as you type
        if (instantMatches.isNotEmpty() && !isSearching) {
            item {
                TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Local Matches", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        instantMatches.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.performSearch(entry.normalizedNumber) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(PhoneNormalizer.formatDisplay(entry.normalizedNumber), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Loading Shimmer OR Result Card
        if (isSearching) {
            item { ShimmerLookupCard() }
        } else {
            result?.let { profile ->
            item {
                CallerProfileCard(
                    profile = profile,
                    spamThreshold = settings.spamScoreThreshold,
                    onCall = { viewModel.dialNumber(profile.normalizedNumber) },
                    onWhatsApp = { viewModel.openWhatsApp(profile.normalizedNumber) },
                    onTelegram = { viewModel.openTelegram(profile.normalizedNumber) },
                    onSms = { viewModel.sendSms(profile.normalizedNumber) },
                    onSave = { viewModel.saveContact(profile.normalizedNumber, profile.displayName) },
                    onCopy = { viewModel.copyNumber(profile.normalizedNumber) },
                    onToggleBlock = {
                        viewModel.saveCustomTag(profile.normalizedNumber, isBlocked = !profile.isBlocked)
                    },
                    onToggleVip = {
                        viewModel.saveCustomTag(profile.normalizedNumber, isVip = !profile.isVip)
                    },
                    onToggleSpamOverride = { markSpam ->
                        viewModel.saveCustomTag(profile.normalizedNumber, markedSpam = markSpam)
                    },
                    onSaveNote = { nick, note ->
                        viewModel.saveCustomTag(profile.normalizedNumber, nickname = nick, note = note)
                    },
                    onRefresh = { viewModel.performSearch(profile.normalizedNumber, forceRefresh = true) }
                )
            }
        }
        }

        // Quick Demo Shortcuts when Demo Mode is enabled and no active result
        if (result == null && settings.demoModeEnabled) {
            item {
                TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Try Demo Numbers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val demos = listOf(
                            "+918045678900" to "Zomato Verified Delivery",
                            "+911409876543" to "TRAI 140 Telemarketer Spam",
                            "+917940012345" to "Suspected Credit Card Spam",
                            "+919811223344" to "Aarav Sharma (Normal Caller)"
                        )
                        demos.forEach { (num, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.performSearch(num) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(num, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Quick Tips in Real User Mode when idle
        if (result == null && !settings.demoModeEnabled && instantMatches.isEmpty() && !isSearching) {
            item {
                TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Instant Lookup Ready", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (settings.truecallerInstallationId.isNotBlank() || settings.webhookEnabled) {
                                "Paste or type any phone number or cached name above. Results are cached offline for 30 days."
                            } else {
                                "Offline TRAI 140/160 & region rules active. Add your Truecaller installationId in Settings for global name lookups."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Search History
        if (history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Searches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { viewModel.clearSearchHistory() }) {
                        Text("Clear")
                    }
                }
            }
            items(history, key = { it.normalizedNumber }) { entry ->
                TrueWaveCard(
                    onClick = { viewModel.performSearch(entry.normalizedNumber) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(entry.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                PhoneNormalizer.formatDisplay(entry.normalizedNumber),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.NorthWest, null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickNumpad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onCall: () -> Unit
) {
    val rows = listOf(
        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
        listOf("*" to "", "0" to "+", "#" to "")
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (digit, sub) ->
                        FilledTonalButton(
                            onClick = { onDigit(digit) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(digit, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (sub.isNotEmpty()) {
                                    Text(sub, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onDigit("+") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("+") }
                Button(
                    onClick = onCall,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Call, "Dial")
                }
                FilledTonalButton(
                    onClick = onBackspace,
                    shape = LocalTrueWaveThemeStyle.current.pillShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, "Backspace")
                }
            }
        }
    }
}
