package com.ruangkerja.companion.notification

import com.ruangkerja.companion.data.db.Draft
import com.ruangkerja.companion.data.db.DraftSuggestion
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.util.DRAFT_DORMANT_MS

/*
 * [BARU, 4 Des — audit SOLID DIP, langkah 7] Aturan keputusan receiver alarm, dipisah dari `BroadcastReceiver` supaya dapat
 * diuji tanpa Android. Isi aturannya disalin apa adanya dari `BootReceiver` dan `DraftSuggestionCheckReceiver`.
 */

/** Tugas yang pengingatnya harus dipasang ulang setelah HP menyala: pengingat aktif dan tugas belum selesai (status 2 = selesai). */
internal fun tasksToRearm(tasks: List<Task>): List<Task> =
    tasks.filter { it.reminderEnabled && it.status != 2 }

/** Saran yang belum ditindaklanjuti (status PENDING, SEEN, atau SNOOZED). */
internal fun unresolvedSuggestions(suggestions: List<DraftSuggestion>): List<DraftSuggestion> =
    suggestions.filter { it.status == "SEEN" || it.status == "SNOOZED" || it.status == "PENDING" }

/**
 * Jumlah saran yang layak diberi notifikasi: draf sumbernya masih ada, sudah didiamkan sedikitnya [DRAFT_DORMANT_MS]
 * (satu ambang yang sama dengan `AppViewModel.checkDormantMatches()`), dan tidak sedang ditunda (`snoozedMatchUntil`).
 */
internal fun countEligibleSuggestions(unresolved: List<DraftSuggestion>, drafts: List<Draft>, now: Long): Int =
    unresolved.count { s ->
        val draft = drafts.firstOrNull { it.id == s.draftId }
        draft != null && now - draft.updatedAt >= DRAFT_DORMANT_MS && now >= draft.snoozedMatchUntil
    }
