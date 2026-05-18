package com.tsj.smart_app.pipeline

import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewQueue @Inject constructor() {

    private val _items = MutableStateFlow<List<TriageResult>>(emptyList())
    val items: StateFlow<List<TriageResult>> = _items.asStateFlow()

    fun enqueue(result: TriageResult) = _items.update { it + result }

    /** Replace the item at the given index with an edited copy (slots manually changed by the user). */
    fun replaceAt(index: Int, updated: TriageResult) = _items.update { list ->
        list.toMutableList().also { it[index] = updated }
    }

    fun dequeue(result: TriageResult) = _items.update { it.filterNot { x -> x === result || x.rawPath == result.rawPath } }

    fun snapshot(): List<TriageResult> = _items.value
}
