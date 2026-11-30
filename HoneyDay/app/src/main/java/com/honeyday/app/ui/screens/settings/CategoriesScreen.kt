package com.honeyday.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.CategoryVisuals
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.IconBadge
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.theme.HoneyColors

@Composable
fun CategoriesScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events)
    var kind by rememberSaveable { mutableStateOf(CategoryKind.EXPENSE) }
    var newName by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }
    val list = s.categories.filter { it.kind == kind }

    Scaffold(topBar = { HoneyTopBar("Kategoriler", onBack = { nav.popBackStack() }) }, containerColor = HoneyColors.Background) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ChipRow {
                    HoneyChip("Gider", kind == CategoryKind.EXPENSE, { kind = CategoryKind.EXPENSE })
                    HoneyChip("Gelir", kind == CategoryKind.INCOME, { kind = CategoryKind.INCOME })
                    HoneyChip("Borç", kind == CategoryKind.DEBT, { kind = CategoryKind.DEBT })
                }
            }
            item {
                HoneyCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoneyTextField(newName, { newName = it.take(30) }, "Yeni kategori adı", Modifier.weight(1f))
                        Button(onClick = {
                            val n = newName
                            vm.launchSafe("Kategori eklendi") { vm.repo.addCategory(n, kind); newName = "" }
                        }, colors = ButtonDefaults.buttonColors(containerColor = HoneyColors.Brown)) { Text("Ekle") }
                    }
                }
            }
            item {
                HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    list.forEach { c ->
                        ListRow(
                            c.name, if (c.isDefault) "Varsayılan" else "Özel kategori",
                            leading = { IconBadge(CategoryVisuals.icon(c.iconKey), CategoryVisuals.color(c.iconKey, c.id)) },
                            trailing = if (!c.isDefault) ({ IconButton(onClick = { deleting = c }) { Icon(Icons.Rounded.Delete, "Sil", tint = HoneyColors.TextSoft) } }) else null,
                        )
                    }
                }
            }
        }
    }
    deleting?.let { c ->
        ConfirmDialog("Kategori silinsin mi?", "Yalnızca hiçbir işlemde kullanılmayan kategoriler silinebilir.",
            onConfirm = { vm.launchSafe("Kategori silindi") { vm.repo.deleteCategory(c) } }, onDismiss = { deleting = null })
    }
}
