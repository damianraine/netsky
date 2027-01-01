package tv.netsky.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tv.netsky.core.catalog.PeopleCredits
import tv.netsky.core.model.Credit
import tv.netsky.core.tmdb.CreditsMerge
import tv.netsky.core.tmdb.TmdbCreditLine

class CreditsMergeTest {
    @Test
    fun mergeKeepsJellyfinAndAddsMissingTmdbInOrder() {
        val jellyfin = listOf(
            Credit(id = "jf1", name = "Alice Actor", role = "Lead", imageTag = "a"),
            Credit(id = "jf2", name = "Bob Director", role = "Director"),
        )
        val tmdb = listOf(
            TmdbCreditLine(10, "Alice Actor", "Hero", "cast", 0, "/alice.jpg"),
            TmdbCreditLine(11, "Carol Guest", "Self", "cast", 1, null),
            TmdbCreditLine(12, "Bob Director", "Director", "crew", 0, "/bob.jpg"),
        )
        val merged = CreditsMerge.merge(jellyfin, tmdb)
        assertTrue(merged.any { it.name == "Alice Actor" && it.id == "jf1" && it.imageUrl != null })
        assertTrue(merged.any { it.name == "Carol Guest" && it.id == "tmdb:11" })
        val carolIndex = merged.indexOfFirst { it.name == "Carol Guest" }
        val aliceIndex = merged.indexOfFirst { it.name == "Alice Actor" }
        assertTrue(carolIndex > aliceIndex)
    }

    @Test
    fun unionDoesNotDropDistinctRoles() {
        val first = listOf(Credit(id = "a", name = "Same", role = "A"))
        val second = listOf(Credit(id = "a", name = "Same", role = "B"))
        val union = CreditsMerge.union(first, second)
        assertEquals(2, union.size)
    }

    @Test
    fun withoutTmdbKeyKeepsJellyfinPeopleForDetail() {
        val jellyfin = listOf(
            Credit(id = "jf-cast", name = "Glenn Close", role = "Cruella de Vil"),
            Credit(id = "jf-dir", name = "Stephen Herek", role = "Director"),
        )
        val resolved = CreditsMerge.resolveForDetail(jellyfin, null)
        assertEquals(jellyfin, resolved)
        assertTrue(resolved.any { it.role == "Director" })
        assertTrue(resolved.any { it.name == "Glenn Close" })
    }

    @Test
    fun organizeGroupsComposersAndCinematographers() {
        val people = listOf(
            Credit(name = "Star", role = "Actor"),
            Credit(name = "Director", role = "Director"),
            Credit(name = "Composer", role = "Composer"),
            Credit(name = "DP", role = "Director of Photography"),
        )
        val groups = PeopleCredits.organize(people)
        assertEquals(1, groups.cast.size)
        assertEquals(1, groups.directors.size)
        assertEquals(1, groups.composers.size)
        assertEquals(1, groups.cinematographers.size)
    }
}