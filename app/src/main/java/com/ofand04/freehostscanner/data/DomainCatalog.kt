package com.ofand04.freehostscanner.data

data class DomainEntry(val host: String, val category: String)

object DomainCatalog {
    val entries = listOf(
        DomainEntry("google.com", "Search"),
        DomainEntry("bing.com", "Search"),
        DomainEntry("duckduckgo.com", "Search"),
        DomainEntry("wikipedia.org", "Education"),
        DomainEntry("archive.org", "Education"),
        DomainEntry("github.com", "Software"),
        DomainEntry("gitlab.com", "Software"),
        DomainEntry("npmjs.com", "Software"),
        DomainEntry("pypi.org", "Software"),
        DomainEntry("developer.android.com", "Software"),
        DomainEntry("cloudflare.com", "Cloud"),
        DomainEntry("fastly.com", "Cloud"),
        DomainEntry("amazonaws.com", "Cloud"),
        DomainEntry("azure.com", "Cloud"),
        DomainEntry("googleapis.com", "Cloud"),
        DomainEntry("youtube.com", "Social"),
        DomainEntry("instagram.com", "Social"),
        DomainEntry("facebook.com", "Social"),
        DomainEntry("reddit.com", "Social"),
        DomainEntry("linkedin.com", "Social"),
        DomainEntry("x.com", "Social"),
        DomainEntry("mit.edu", "Education"),
        DomainEntry("stanford.edu", "Education"),
        DomainEntry("coursera.org", "Education"),
        DomainEntry("maroc.ma", "Public"),
        DomainEntry("service-public.fr", "Public"),
        DomainEntry("europa.eu", "Public"),
        DomainEntry("gov.uk", "Public"),
        DomainEntry("data.gov", "Public")
    )

    val categories = entries.map { it.category }.distinct().sorted()
}
