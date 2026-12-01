package com.salatipro.presentation.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salatipro.domain.model.Ayah
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.SalatiCard
import com.salatipro.presentation.components.SalatiSectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedSearchScreen(
    viewModel: MainViewModel,
    onOpenSurah: (Int) -> Unit,
    onBack: () -> Unit
) {
    val surahs by viewModel.surahs.collectAsState()
    val adhkar by viewModel.allAdhkar.collectAsState()
    var query by remember { mutableStateOf("") }
    var ayahMatches by remember { mutableStateOf<List<Ayah>>(emptyList()) }

    LaunchedEffect(query) {
        ayahMatches = if (query.trim().length >= 2) viewModel.searchQuranAyahs(query) else emptyList()
    }

    val surahMatches = remember(surahs, query) {
        if (query.trim().length < 2) emptyList()
        else surahs.filter { it.arabicName.contains(query, ignoreCase = true) || it.englishName.contains(query, ignoreCase = true) }
    }

    val dhikrMatches = remember(adhkar, query) {
        if (query.trim().length < 2) emptyList()
        else adhkar.filter { it.arabicText.contains(query) || it.reference.contains(query) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("البحث الموحد (القرآن والأذكار)", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث في السور، الآيات، والأذكار محلياً...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (surahMatches.isNotEmpty()) {
                    item { SalatiSectionHeader("السور (${surahMatches.size})") }
                    items(surahMatches) { s ->
                        SalatiCard(onClick = { onOpenSurah(s.number) }) {
                            Text("سورة ${s.arabicName}", fontWeight = FontWeight.Bold)
                            Text("${s.revelationType} • ${s.ayahCount} آية", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (ayahMatches.isNotEmpty()) {
                    item { SalatiSectionHeader("الآيات (${ayahMatches.size})") }
                    items(ayahMatches) { a ->
                        val sName = surahs.find { it.number == a.surahNumber }?.arabicName ?: "${a.surahNumber}"
                        SalatiCard(onClick = { onOpenSurah(a.surahNumber) }) {
                            Text(a.text, style = MaterialTheme.typography.bodyMedium)
                            Text("سورة $sName — آية ${a.ayahNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (dhikrMatches.isNotEmpty()) {
                    item { SalatiSectionHeader("الأذكار والأدعية (${dhikrMatches.size})") }
                    items(dhikrMatches) { d ->
                        SalatiCard {
                            Text(d.arabicText, style = MaterialTheme.typography.bodyMedium)
                            Text(d.reference, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
