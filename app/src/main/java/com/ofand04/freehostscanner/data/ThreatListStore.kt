package com.ofand04.freehostscanner.data

import android.content.Context

object ThreatListStore {
    private const val PREFS = "local_threat_list"
    private const val KEY_HOSTS = "blocked_hosts"

    fun load(context: Context): Set<String> = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(KEY_HOSTS, emptySet())?.toSet() ?: emptySet()

    fun addFromText(context: Context, text: String): Int {
        val parsed = text.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotBlank() }
            .map { it.split(',', ';', '\t', ' ').firstOrNull().orEmpty() }
            .mapNotNull { raw ->
                runCatching { HostDiagnostics.normalizeHost(raw) }.getOrNull()
            }
            .toSet()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_HOSTS, emptySet()) ?: emptySet()) + parsed
        prefs.edit().putStringSet(KEY_HOSTS, updated).apply()
        return parsed.size
    }

    fun isBlocked(context: Context, host: String): Boolean {
        val normalized = runCatching { HostDiagnostics.normalizeHost(host) }.getOrNull() ?: return true
        return load(context).any { blocked -> normalized == blocked || normalized.endsWith(".$blocked") }
    }
}
