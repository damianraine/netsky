package tv.netsky.core.catalog

import tv.netsky.core.model.Credit

data class OrganizedCredits(
    val cast: List<Credit>,
    val directors: List<Credit>,
    val writers: List<Credit>,
    val producers: List<Credit>,
)

/** Splits Jellyfin people into cast and crew for detail and player panels. */
object PeopleCredits {
    private val writerTypes = setOf("writer", "screenwriter", "story", "novelist")
    private val producerTypes = setOf("producer", "executive producer", "co-producer")

    fun organize(people: List<Credit>): OrganizedCredits {
        val cast = mutableListOf<Credit>()
        val directors = mutableListOf<Credit>()
        val writers = mutableListOf<Credit>()
        val producers = mutableListOf<Credit>()
        for (person in people) {
            val role = person.role?.lowercase()?.trim().orEmpty()
            val type = role.ifBlank { "actor" }
            when {
                type.contains("director") -> directors += person
                writerTypes.any { type.contains(it) } -> writers += person
                producerTypes.any { type.contains(it) } -> producers += person
                type.contains("actor") || type.contains("guest") || role.isNotBlank() -> cast += person
                else -> cast += person
            }
        }
        return OrganizedCredits(
            cast = cast.distinctBy { "${it.id}:${it.name}:${it.role}" },
            directors = directors.distinctBy { "${it.id}:${it.name}" },
            writers = writers.distinctBy { "${it.id}:${it.name}" },
            producers = producers.distinctBy { "${it.id}:${it.name}" },
        )
    }

    fun primaryDirector(people: List<Credit>): Credit? =
        organize(people).directors.firstOrNull()

    fun primaryProducer(people: List<Credit>): Credit? =
        organize(people).producers.firstOrNull()
}