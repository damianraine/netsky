package tv.netsky.core.catalog

import tv.netsky.core.model.Credit

data class OrganizedCredits(
    val directors: List<Credit>,
    val writers: List<Credit>,
    val producers: List<Credit>,
    val composers: List<Credit>,
    val cinematographers: List<Credit>,
    val cast: List<Credit>,
)

/** Splits people into cast and crew for detail and player panels. */
object PeopleCredits {
    private val writerTypes = setOf("writer", "screenwriter", "story", "novelist", "teleplay", "lyricist")
    private val producerTypes = setOf("producer", "executive producer", "co-producer", "associate producer")

    fun organize(people: List<Credit>): OrganizedCredits {
        val cast = mutableListOf<Credit>()
        val directors = mutableListOf<Credit>()
        val writers = mutableListOf<Credit>()
        val producers = mutableListOf<Credit>()
        val composers = mutableListOf<Credit>()
        val cinematographers = mutableListOf<Credit>()
        for (person in people) {
            val role = person.role?.lowercase()?.trim().orEmpty()
            val department = role.ifBlank { "actor" }
            when {
                department.contains("director") && !department.contains("photography") -> directors += person
                writerTypes.any { department.contains(it) } -> writers += person
                producerTypes.any { department.contains(it) } -> producers += person
                department.contains("composer") || department.contains("original music") -> composers += person
                department.contains("cinematograph") || department.contains("director of photography") -> cinematographers += person
                else -> cast += person
            }
        }
        return OrganizedCredits(
            directors = directors,
            writers = writers,
            producers = producers,
            composers = composers,
            cinematographers = cinematographers,
            cast = cast,
        )
    }

    fun primaryDirector(people: List<Credit>): Credit? =
        organize(people).directors.firstOrNull()

    fun primaryProducer(people: List<Credit>): Credit? =
        organize(people).producers.firstOrNull()

    fun flattenGrouped(organized: OrganizedCredits): List<Credit> {
        val crew = organized.directors + organized.writers + organized.producers +
            organized.composers + organized.cinematographers
        return crew + organized.cast
    }
}