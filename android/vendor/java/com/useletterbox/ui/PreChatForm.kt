package com.useletterbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.useletterbox.ChatStore
import com.useletterbox.PreChat
import com.useletterbox.PreChatQuestion
import com.useletterbox.VisitorInfo
import org.json.JSONObject

/** One thing the pre-chat form asks. */
internal sealed interface Field {
    val key: String

    data object Name : Field { override val key = "name" }
    data object Email : Field { override val key = "email" }
    data object Phone : Field { override val key = "phone" }
    data class Question(val question: PreChatQuestion) : Field { override val key = "q:${question.id}" }

    fun labelKey(): String = when (this) {
        Name -> "fieldName"
        Email -> "fieldEmail"
        Phone -> "fieldPhone"
        is Question -> ""
    }

    fun required(preChat: PreChat): Boolean = when (this) {
        Name -> preChat.name == "required"
        Email -> preChat.email == "required"
        Phone -> preChat.phone == "required"
        is Question -> question.required
    }

    companion object {
        /** What's still to ask: anything answered before, or known from `identify`, isn't asked again. */
        fun all(preChat: PreChat, visitor: VisitorInfo): List<Field> {
            if (!preChat.enabled) return emptyList()
            return buildList {
                if (preChat.name != "off" && visitor.name.isNullOrEmpty()) add(Name)
                if (preChat.email != "off" && visitor.email.isNullOrEmpty()) add(Email)
                if (preChat.phone != "off" && visitor.phone.isNullOrEmpty()) add(Phone)
                preChat.questions.filterNot { it.id in visitor.answered }.forEach { add(Question(it)) }
            }
        }
    }
}

/** What they've typed into the pre-chat form. */
@Immutable
internal data class PreChatValues(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val answers: Map<String, String> = emptyMap(),
    val checks: Map<String, Boolean> = emptyMap(),
) {
    sealed interface Result {
        data class Ready(val details: JSONObject) : Result
        /** A required answer is missing: "Email *". */
        data class Missing(val label: String) : Result
    }

    operator fun get(field: Field): String = when (field) {
        Field.Name -> name
        Field.Email -> email
        Field.Phone -> phone
        is Field.Question -> answers[field.question.id].orEmpty()
    }

    /** The details to start the chat with, or what's still missing. */
    fun details(preChat: PreChat, visitor: VisitorInfo, s: (String) -> String): Result {
        val details = JSONObject()
        val replies = JSONObject()
        for (field in Field.all(preChat, visitor)) {
            when (field) {
                Field.Name, Field.Email, Field.Phone -> {
                    val value = get(field).trim()
                    if (value.isEmpty()) {
                        if (field.required(preChat)) return Result.Missing("${s(field.labelKey())} *")
                    } else {
                        details.put(field.key, value)
                    }
                }
                is Field.Question -> {
                    val question = field.question
                    if (question.type == "checkbox") {
                        val checked = checks[question.id] ?: false
                        if (question.required && !checked) return Result.Missing("${question.label} *")
                        replies.put(question.id, checked)
                    } else {
                        val value = this.answers[question.id].orEmpty().trim()
                        if (value.isEmpty()) {
                            if (question.required) return Result.Missing("${question.label} *")
                            continue
                        }
                        val number = if (question.type == "number") value.replace(',', '.').toDoubleOrNull() else null
                        replies.put(question.id, number ?: value)
                    }
                }
            }
        }
        if (replies.length() > 0) details.put("answers", replies)
        return Result.Ready(details)
    }
}

/** What the business asks before a chat starts (Settings > In-app chat > Pre-chat form). */
@Composable
internal fun PreChatForm(
    store: ChatStore,
    preChat: PreChat,
    fields: List<Field>,
    values: PreChatValues,
    onChange: (PreChatValues) -> Unit,
) {
    ChatCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (preChat.message.isNotEmpty()) {
                Text(
                    preChat.message,
                    Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            fields.forEach { field -> Input(store, preChat, field, values, onChange) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Input(store: ChatStore, preChat: PreChat, field: Field, values: PreChatValues, onChange: (PreChatValues) -> Unit) {
    val look = LocalLook.current
    val suffix = if (field.required(preChat)) "" else " (${store.s("optional")})"
    val shape = RoundedCornerShape(16.dp)
    @Composable
    fun box(value: String, label: String, keyboard: KeyboardOptions, lines: Int = 1, set: (String) -> Unit) {
        OutlinedTextField(
            value = value,
            onValueChange = set,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = lines == 1,
            minLines = lines,
            maxLines = if (lines == 1) 1 else 5,
            shape = shape,
            keyboardOptions = keyboard,
            colors = fieldColors(),
        )
    }
    when (field) {
        Field.Name -> box(values.name, store.s("fieldName") + suffix, KeyboardOptions(capitalization = KeyboardCapitalization.Words)) {
            onChange(values.copy(name = it))
        }
        Field.Email -> box(values.email, store.s("fieldEmail") + suffix, KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false)) {
            onChange(values.copy(email = it))
        }
        Field.Phone -> box(values.phone, store.s("fieldPhone") + suffix, KeyboardOptions(keyboardType = KeyboardType.Phone)) {
            onChange(values.copy(phone = it))
        }
        is Field.Question -> {
            val question = field.question
            val label = question.label + suffix
            val text = values.answers[question.id].orEmpty()
            val set = { value: String -> onChange(values.copy(answers = values.answers + (question.id to value))) }
            when (question.type) {
                "checkbox" -> {
                    val checked = values.checks[question.id] ?: false
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(checked, role = Role.Checkbox) { onChange(values.copy(checks = values.checks + (question.id to it))) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = look.brand, checkmarkColor = look.onBrand))
                        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                "select" -> {
                    var open by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(label) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                            singleLine = true,
                            shape = shape,
                            colors = fieldColors(),
                        )
                        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            question.options.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        set(option)
                                        open = false
                                    },
                                )
                            }
                        }
                    }
                }
                "number" -> box(text, label, KeyboardOptions(keyboardType = KeyboardType.Decimal), set = set)
                "textarea" -> box(text, label, KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), lines = 2, set = set)
                else -> box(text, label, KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), set = set)
            }
        }
    }
}
