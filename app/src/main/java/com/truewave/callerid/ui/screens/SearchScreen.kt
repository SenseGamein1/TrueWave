package com.truewave.callerid.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.components.*
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.util.PhoneNormalizer

@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    modifier: Modifier = Modifier
) {
    val style = LocalTrueWaveThemeStyle.current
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Lookup",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Reverse search any number or cached contact",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Smart Clipboard Auto-Detect Pill
        if (!clipboardNumber.isNullOrBlank()) {
            item {
                TrueWaveCard(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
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
                                text = "Copied: ${PhoneNormalizer.formatDisplay(clipboardNumber!!)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = {
                                    val target = clipboardNumber!!
                                    viewModel.dismissClipboardHint()
                                    viewModel.performSearch(target)
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Lookup")
                            }
                            IconButton(onClick = { viewModel.dismissClipboardHint() }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Close, "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Apple Spotlight-style Unified Search Pill with Embedded Search Action
        item {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box {
                        Surface(
                            onClick = { ccDropdownExpanded = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = settings.defaultCountryCode,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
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
                        placeholder = { Text("Name or phone number...") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.performSearch() }),
                        modifier = Modifier.weight(1f)
                    )

                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Clear, "Clear", modifier = Modifier.size(18.dp))
                        }
                    }

                    IconButton(onClick = { showNumpad = !showNumpad }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.Dialpad,
                            "Quick Numpad",
                            tint = if (showNumpad) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Surface(
                        onClick = { if (query.isNotBlank() && !isSearching) viewModel.performSearch() },
                        shape = CircleShape,
                        color = if (query.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSearching) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(
                                    Icons.Rounded.Search,
                                    "Search",
                                    tint = if (query.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apple-style Circular T9 Quick Numpad with spring reveal
        item {
            AnimatedVisibility(
                visible = showNumpad,
                enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140))
            ) {
                AppleQuickNumpad(
                    onDigit = { d -> viewModel.setSearchQuery(query + d) },
                    onBackspace = { if (query.isNotEmpty()) viewModel.setSearchQuery(query.dropLast(1)) },
                    onCall = { if (query.isNotBlank()) viewModel.dialNumber(query) }
                )
            }
        }

        // Instant Local Matches
        if (instantMatches.isNotEmpty() && !isSearching) {
            item {
                AppleGroupedSection(title = "Saved & Cached Matches") {
                    instantMatches.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.performSearch(entry.normalizedNumber) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CallerAvatar(
                                displayName = entry.displayName,
                                isSpam = entry.spamScore >= settings.spamScoreThreshold,
                                isVerified = entry.isVerified,
                                photoUri = entry.avatarUrl.takeIf { it.isNotBlank() },
                                tint = MaterialTheme.colorScheme.primary,
                                size = 40.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(PhoneNormalizer.formatDisplay(entry.normalizedNumber), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (idx < instantMatches.lastIndex) GroupedInsetDivider(startIndent = 66.dp)
                    }
                }
            }
        }

        // Loading Shimmer OR Contact-Poster Caller Result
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

        // Demo Shortcuts if user explicitly enabled Demo Mode
        if (result == null && settings.demoModeEnabled && !isSearching) {
            item {
                AppleGroupedSection(title = "Demo Profiles") {
                    val demos = listOf(
                        "+918045678900" to "Zomato Verified Delivery",
                        "+911409876543" to "TRAI 140 Telemarketer Spam",
                        "+917940012345" to "Suspected Credit Card Spam",
                        "+919811223344" to "Aarav Sharma (Normal Caller)"
                    )
                    demos.forEachIndexed { idx, (num, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.performSearch(num) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CallerAvatar(displayName = label, isSpam = num.contains("140"), isVerified = num.contains("80456"), tint = MaterialTheme.colorScheme.primary, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(num, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
                        }
                        if (idx < demos.lastIndex) GroupedInsetDivider(startIndent = 64.dp)
                    }
                }
            }
        }

        // Recent Searches
        if (history.isNotEmpty()) {
            item {
                AppleGroupedSection(
                    title = "Recent Searches",
                    trailing = {
                        TextButton(onClick = { viewModel.clearSearchHistory() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("Clear")
                        }
                    }
                ) {
                    history.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.performSearch(entry.normalizedNumber) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallerAvatar(displayName = entry.displayName, isSpam = false, isVerified = false, tint = MaterialTheme.colorScheme.primary, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    PhoneNormalizer.formatDisplay(entry.normalizedNumber),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Rounded.NorthWest, null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (idx < history.lastIndex) GroupedInsetDivider(startIndent = 64.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleQuickNumpad(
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
    TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { (digit, sub) ->
                        Surface(
                            onClick = { onDigit(digit) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(66.dp).applePressScale()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(digit, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                if (sub.isNotEmpty()) {
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { onDigit("+") },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Surface(
                    onClick = onCall,
                    shape = CircleShape,
                    color = Color(0xFF10B981),
                    modifier = Modifier.size(66.dp).applePressScale()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Call, "Dial", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
                Surface(
                    onClick = onBackspace,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, "Backspace", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}
