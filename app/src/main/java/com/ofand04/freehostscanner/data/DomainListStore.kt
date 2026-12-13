package com.ofand04.freehostscanner.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object DomainListStore {
    private const val PREFS = "ranked_domain_store"
    private const val KEY_ENTRIES = "entries"

    fun load(context: Context): List<ImportedDomain> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()

        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val host = item.optString("host").takeIf { it.isNotBlank() } ?: continue
                    val rank = if (item.isNull("rank")) null else item.optInt("rank")
                    val source = item.optString("source", "Imported list")
                    add(ImportedDomain(host, rank, source))
                }
            }.sortedWith(compareBy<ImportedDomain>({ it.rank ?: Int.MAX_VALUE }, { it.host }))
        }.getOrDefault(emptyList())
    }

    fun merge(context: Context, incoming: List<ImportedDomain>): List<ImportedDomain> {
        val entries = load(context).associateBy { it.host }.toMutableMap()

        incoming.forEach { domain ->
            val previous = entries[domain.host]
            if (
                previous == null ||
                (domain.rank != null && (previous.rank == null || domain.rank < previous.rank))
            ) {
                entries[domain.host] = domain
            }
        }

        val result = entries.values.sortedWith(
            compareBy<ImportedDomain>({ it.rank ?: Int.MAX_VALUE }, { it.host })
        )

        val array = JSONArray()
        result.forEach { domain ->
            array.put(
                JSONObject()
                    .put("host", domain.host)
                    .put("rank", domain.rank)
                    .put("source", domain.source)
            )
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, array.toString())
            .apply()

        return result
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENTRIES)
            .apply()
    }
}
