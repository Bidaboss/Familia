package fr.familia.app.feature.expenses

import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Attractions
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.EURO
import fr.familia.app.core.model.ExpenseCategory
import fr.familia.app.core.model.ExpenseContainerType
import fr.familia.app.core.model.SplitMode
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassEmptyState
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.core.ui.form.CategoryTiles
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.core.ui.form.PeopleRow
import fr.familia.app.core.ui.form.PersonChoice
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.feature.trips.TripCheckRow
import fr.familia.app.feature.trips.TripDayBox
import java.time.LocalDate

/** Add or change an expense of a trip (récit 16 bis). Stateless. */
@Composable
fun ExpenseEditScreen(
    state: ExpenseEditUiState,
    onChange: ((ExpenseForm) -> ExpenseForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
    /** The history of the expense being changed; null for a new one. */
    onHistory: (() -> Unit)? = null,
    /** A trip or an event (PRODUIT-57): only a few words change. */
    kind: ExpenseContainerType = ExpenseContainerType.Trip,
) {
    LaunchedEffect(state) { if (state == ExpenseEditUiState.Done) onDone() }
    val editing = state as? ExpenseEditUiState.Editing
    // The photo of the theme behind and the cream rounds, like the event form (brief habillage verre, 01/12).
    GlassPage(
        title = stringResource(if (editing?.isNew == false) R.string.expense_edit_title else R.string.expenses_add),
        onBack = onDone,
        // The button at the bottom, style D (refonte lot 4, maquette « Une dépense »).
        bottomBar = {
            if (editing != null) {
                StickyActionBar(
                    text = stringResource(if (editing.isNew) R.string.expenses_add else R.string.member_save),
                    onClick = onSave,
                    enabled = !editing.isSaving,
                    busy = editing.isSaving,
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                ExpenseEditUiState.Loading, ExpenseEditUiState.Done -> LoadingState(Modifier.align(Alignment.Center))
                ExpenseEditUiState.Unavailable -> GlassEmptyState(
                    icon = Icons.Outlined.Payments,
                    title = stringResource(R.string.expense_unavailable_title),
                    body = stringResource(
                        if (kind == ExpenseContainerType.Event) R.string.expense_unavailable_body_event else R.string.expense_unavailable_body,
                    ),
                )
                is ExpenseEditUiState.Editing -> Form(state, onChange, onDelete, onHistory)
            }
        }
    }
}

/** The tiles of the maquette: the expense, its category, who paid, which households share it. */
@Composable
private fun Form(
    state: ExpenseEditUiState.Editing,
    onChange: ((ExpenseForm) -> ExpenseForm) -> Unit,
    onDelete: () -> Unit,
    onHistory: (() -> Unit)?,
) {
    val form = state.form
    val errors = state.errors
    val scroll = rememberScrollState()
    // Where each tile starts, to bring the first one in error into view (recette commune n° 3).
    val tops = remember { mutableStateMapOf<ExpenseTile, Int>() }
    LaunchedEffect(errors) {
        val first = ExpenseTile.entries.firstOrNull { tile -> errors.any { it.tile == tile } } ?: return@LaunchedEffect
        tops[first]?.let { scroll.animateScrollTo(it) }
    }
    fun Modifier.top(tile: ExpenseTile) = onGloballyPositioned { tops[tile] = it.positionInParent().y.toInt() }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll).imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FormTile(Icons.Outlined.Euro, stringResource(R.string.expense_tile_main), Modifier.top(ExpenseTile.Main)) {
            Field(
                label = stringResource(R.string.expense_title_field),
                value = form.title,
                onValue = { value -> onChange { it.copy(title = value.take(EXPENSE_TITLE_MAX)) } },
                error = errorMessage(errors, ExpenseFormError.Title),
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Field(
                label = stringResource(R.string.expense_amount_field),
                value = form.amount,
                onValue = { value -> onChange { it.copy(amount = value) } },
                error = errorMessage(errors, ExpenseFormError.Amount),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            // PLA-38 (audit 18/12): a menu of the usual currencies, € first, instead of 3 free letters.
            CurrencyPicker(
                currency = form.currency,
                onCurrency = { code -> onChange { it.copy(currency = code) } },
                error = errorMessage(errors, ExpenseFormError.Currency),
            )
            if (form.currency.trim().uppercase() != EURO) {
                Field(
                    label = stringResource(R.string.expense_rate_field, form.currency.trim().uppercase()),
                    value = form.rate,
                    onValue = { value -> onChange { it.copy(rate = value) } },
                    error = errorMessage(errors, ExpenseFormError.Rate),
                    hint = stringResource(R.string.expense_rate_hint),
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            TripDayBox(
                label = stringResource(R.string.expense_date_field),
                date = form.date,
                onPick = { day -> onChange { it.copy(date = day) } },
                modifier = Modifier.fillMaxWidth(),
            )
            errorMessage(errors, ExpenseFormError.Date)?.let { FormHint(it, isError = true) }
        }

        FormTile(Icons.Outlined.ShoppingBasket, stringResource(R.string.expense_category)) {
            CategoryTiles(
                options = ExpenseCategory.entries,
                selected = form.category,
                onSelect = { c -> onChange { it.copy(category = c) } },
                label = { categoryLabel(it) },
                icon = ::categoryIcon,
            )
        }

        FormTile(Icons.Outlined.Group, stringResource(R.string.expense_payer), Modifier.top(ExpenseTile.Payer)) {
            PeopleRow(
                choices = state.payers.map { PersonChoice(it.id, it.name, selected = it.id == form.payerId, memberId = it.id) },
                multiple = false,
                onToggle = { id -> onChange { it.copy(payerId = id) } },
            )
            errorMessage(errors, ExpenseFormError.Payer)?.let { FormHint(it, isError = true) }
        }

        FormTile(Icons.Outlined.Home, stringResource(R.string.expense_split), Modifier.top(ExpenseTile.Split)) {
            ChipGroup {
                SplitMode.entries.forEach { mode ->
                    FormChip(splitLabel(mode), form.mode == mode, onClick = { onChange { it.copy(mode = mode) } })
                }
            }
            state.households.forEach { household ->
                val checked = household.id in form.householdIds
                TripCheckRow(household.name, checked, onCheckedChange = { on ->
                    onChange { it.copy(householdIds = if (on) it.householdIds + household.id else it.householdIds - household.id) }
                })
                if (checked && form.mode == SplitMode.Amounts) {
                    Field(
                        label = elidedStringResource(R.string.expense_household_amount, household.name),
                        value = form.amounts[household.id].orEmpty(),
                        onValue = { value -> onChange { it.copy(amounts = it.amounts + (household.id to value)) } },
                        error = null,
                        isError = ExpenseFormError.Amounts in errors,
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            }
            errorMessage(errors, ExpenseFormError.Households, ExpenseFormError.Amounts)?.let { FormHint(it, isError = true) }
        }

        if (state.saveFailed) {
            GlassCard { FormHint(stringResource(R.string.trip_save_failed), isError = true) }
        }
        if (!state.isNew && onHistory != null) {
            GlassButton(stringResource(R.string.expense_history_open), onClick = onHistory, modifier = Modifier.fillMaxWidth())
        }
        // « Supprimer » at the very bottom, outlined in pale red (recette commune n° 7).
        if (!state.isNew) DeleteButton(form.title, enabled = !state.isSaving, onDelete)
        Spacer(Modifier.height(8.dp))
    }
}

/** A label, the field in its tile, then its help or its error (recette commune n° 3). */
@Composable
private fun Field(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    error: String?,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
    hint: String? = null,
    isError: Boolean = error != null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FormLabel(label)
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            isError = isError,
            singleLine = true,
            shape = FamRadius.SmallShape,
            keyboardOptions = keyboard,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
        (error ?: hint)?.let { FormHint(it, isError = error != null) }
    }
}

/** PLA-38: the usual currencies of the family's trips, in the order of the menu, then « Autre… ». */
internal val COMMON_CURRENCIES = listOf(EURO, "USD", "GBP", "CHF")

@androidx.annotation.StringRes
private fun currencyName(code: String): Int = when (code) {
    "USD" -> R.string.expense_currency_usd
    "GBP" -> R.string.expense_currency_gbp
    "CHF" -> R.string.expense_currency_chf
    else -> R.string.expense_currency_eur
}

/**
 * « Devise » (PLA-38): a field that opens the menu « € Euro, $ Dollar américain, £ Livre sterling, CHF Franc
 * suisse, Autre… »; « Autre… » shows the 3 letters to type under it, as before.
 */
@Composable
private fun CurrencyPicker(currency: String, onCurrency: (String) -> Unit, error: String?) {
    val code = currency.trim().uppercase()
    var other by rememberSaveable { mutableStateOf(code !in COMMON_CURRENCIES) }
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.expense_currency_field)
    val shown = if (other) stringResource(R.string.expense_currency_other) else stringResource(currencyName(code))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FormLabel(label)
        Box {
            Surface(
                shape = FamRadius.SmallShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.material3.MaterialTheme.colorScheme.outline),
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = androidx.compose.ui.semantics.Role.DropdownList, onClickLabel = label) { open = true },
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Text(shown, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                COMMON_CURRENCIES.forEach { choice ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { androidx.compose.material3.Text(stringResource(currencyName(choice))) },
                        onClick = { open = false; other = false; onCurrency(choice) },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                }
                androidx.compose.material3.DropdownMenuItem(
                    text = { androidx.compose.material3.Text(stringResource(R.string.expense_currency_other)) },
                    onClick = {
                        open = false
                        other = true
                        if (code in COMMON_CURRENCIES) onCurrency("")
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        }
        if (other) {
            Field(
                label = stringResource(R.string.expense_currency_code_field),
                value = currency,
                onValue = { value -> onCurrency(value.uppercase().take(3)) },
                error = error,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            )
        } else {
            error?.let { FormHint(it, isError = true) }
        }
    }
}

/** The tiles that can hold an error, top to bottom. */
private enum class ExpenseTile { Main, Payer, Split }

private val ExpenseFormError.tile: ExpenseTile
    get() = when (this) {
        ExpenseFormError.Title, ExpenseFormError.Amount, ExpenseFormError.Currency, ExpenseFormError.Rate, ExpenseFormError.Date -> ExpenseTile.Main
        ExpenseFormError.Payer -> ExpenseTile.Payer
        ExpenseFormError.Households, ExpenseFormError.Amounts -> ExpenseTile.Split
    }

/** The drawing of each category, in the tiles of the form. */
internal fun categoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.Lodging -> Icons.Outlined.Hotel
    ExpenseCategory.Transport -> Icons.Outlined.DirectionsCar
    ExpenseCategory.Groceries -> Icons.Outlined.ShoppingCart
    ExpenseCategory.Restaurant -> Icons.Outlined.Restaurant
    ExpenseCategory.Activity -> Icons.Outlined.Attractions
    ExpenseCategory.Other -> Icons.Outlined.MoreHoriz
}

@Composable
private fun DeleteButton(title: String, enabled: Boolean, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    GlassButton(stringResource(R.string.expense_delete), onClick = { confirm = true }, modifier = Modifier.fillMaxWidth(), enabled = enabled, danger = true)
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.expense_delete_title, title.trim()),
            body = stringResource(R.string.expense_delete_body),
            confirm = stringResource(R.string.dialog_delete_expense),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { confirm = false; onDelete() },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun splitLabel(mode: SplitMode): String = stringResource(
    when (mode) {
        SplitMode.Shares -> R.string.expense_split_shares
        SplitMode.Equal -> R.string.expense_split_equal
        SplitMode.Amounts -> R.string.expense_split_amounts
    },
)

@Composable
private fun errorMessage(errors: Set<ExpenseFormError>, vararg kinds: ExpenseFormError): String? {
    val error = kinds.firstOrNull { it in errors } ?: return null
    return stringResource(
        when (error) {
            ExpenseFormError.Title -> R.string.expense_error_title
            ExpenseFormError.Amount -> R.string.expense_error_amount
            ExpenseFormError.Currency -> R.string.expense_error_currency
            ExpenseFormError.Rate -> R.string.expense_error_rate
            ExpenseFormError.Date -> R.string.expense_error_date
            ExpenseFormError.Payer -> R.string.expense_error_payer
            ExpenseFormError.Households -> R.string.expense_error_households
            ExpenseFormError.Amounts -> R.string.expense_error_amounts
        },
    )
}

@FamiliaPreviews
@Composable
private fun ExpenseEditScreenPreview() {
    val state = ExpenseEditUiState.Editing(
        form = ExpenseForm("Plein d'essence", "72,40", date = LocalDate.of(2027, 7, 11), payerId = "adult1", category = ExpenseCategory.Transport, householdIds = setOf("h1", "h2")),
        isNew = false,
        payers = listOf(ExpenseChoice("adult1", "Camille"), ExpenseChoice("adult2", "Sacha")),
        households = listOf(ExpenseChoice("h1", "Foyer Soleil"), ExpenseChoice("h2", "Foyer Lune")),
    )
    FamiliaTheme { Surface { ExpenseEditScreen(state, {}, {}, {}, {}) } }
}
