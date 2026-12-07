import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

// T1–T6 from the design document (section 3), all on the same 6-team example A–F.
class TournamentTest {
    private val orgA = OrgId("org-a")
    private val orgB = OrgId("org-b")
    private val repository = InMemoryTournamentRepository()
    private val service = ResultService(repository)

    @BeforeEach
    fun createExample() {
        service.createTournament(orgA, "Kauno TF2 turnyras", listOf("A", "B", "C", "D", "E", "F"))
    }

    private fun names(match: Match) = Pair(match.home?.name, match.away?.name)

    @Test
    fun `T1 bracket for A-F is exactly the table from the document`() {
        val matches = service.getTournament(orgA).matches

        assertEquals(
            listOf(
                "A" to null, // M1: A gets a bye
                "D" to "E", // M2
                "C" to "F", // M3
                "B" to null, // M4: B gets a bye
                "A" to null, // M5: A already here, bottom = winner of M2
                null to "B", // M6: top = winner of M3, B already here
                null to null, // M7: final
            ),
            matches.map { names(it) },
        )
        assertEquals(listOf(1, 1, 1, 1, 2, 2, 3), matches.map { it.round })
    }

    @Test
    fun `T2 M2 with D 3 and E empty is saved as 3-0, D goes to the bottom of M5`() {
        val saved = service.saveResult(orgA, 2, "3", "", expectedVersion = 1)

        assertEquals(3 to 0, saved.homeScore to saved.awayScore)
        assertEquals("D", saved.winner?.name)
        assertEquals("A" to "D", names(service.getMatch(orgA, 5)))
    }

    @Test
    fun `T3 draw 2-2 in M3 is an error and nothing is saved`() {
        val error = assertThrows(TournamentError::class.java) { service.saveResult(orgA, 3, "2", "2", 1) }

        assertEquals("Šiame formate rezultatas negali būti lygus", error.message)
        assertNull(service.getMatch(orgA, 3).winner)
        assertNull(service.getMatch(orgA, 6).home) // top of M6 stays empty
    }

    @Test
    fun `T4 two admins save M3 with version 1 - Admin1 wins, Admin2 is rejected`() {
        assertEquals(1, service.getMatch(orgA, 3).version)

        service.saveResult(orgA, 3, "2", "1", expectedVersion = 1) // Admin1
        val error = assertThrows(TournamentError::class.java) {
            service.saveResult(orgA, 3, "0", "2", expectedVersion = 1) // Admin2, less than 1 s later
        }

        assertEquals("Rezultatas jau pakeistas. Dabartinis rezultatas: 2:1", error.message)
        val m3 = service.getMatch(orgA, 3)
        assertEquals(2 to 1, m3.homeScore to m3.awayScore)
        assertEquals(2, m3.version)
        assertEquals("C", service.getMatch(orgA, 6).home?.name)
    }

    @Test
    fun `T5 negative score -1 and -1 in M2 is an error and nothing is saved`() {
        val error = assertThrows(TournamentError::class.java) { service.saveResult(orgA, 2, "-1", "-1", 1) }

        assertEquals("Rezultatas negali būti neigiamas", error.message)
        assertNull(service.getMatch(orgA, 2).winner)
        assertEquals(1, service.getMatch(orgA, 2).version)
    }

    @Test
    fun `T6 a bracket for 1 team is not generated`() {
        assertTeamCountRejected(1)
    }

    @Test
    fun `T6 a bracket for 17 teams is not generated`() {
        assertTeamCountRejected(17)
    }

    private fun assertTeamCountRejected(count: Int) {
        val teamNames = (1..count).map { "Komanda $it" }
        val error = assertThrows(TournamentError::class.java) { service.createTournament(orgB, "X", teamNames) }
        assertEquals("Komandų turi būti nuo 2 iki 16", error.message)
        assertNull(repository.find(orgB))
    }

    @Test
    fun `rule 2 standard seeding for 16 slots`() {
        // Pairs 1-16, 8-9, 5-12, 4-13, 3-14, 6-11, 7-10, 2-15 (flattened)
        assertEquals(listOf(1, 16, 9, 8, 5, 12, 13, 4, 3, 14, 11, 6, 7, 10, 15, 2), BracketGenerator.seedOrder(16))
    }

    @Test
    fun `rule 5 a result is locked once the winner's next match has a result`() {
        service.saveResult(orgA, 2, "3", "0", 1) // D wins M2, goes to M5
        service.saveResult(orgA, 2, "0", "3", 2) // correction still allowed: E replaces D in M5
        assertEquals("A" to "E", names(service.getMatch(orgA, 5)))

        service.saveResult(orgA, 5, "2", "0", service.getMatch(orgA, 5).version)
        assertThrows(TournamentError::class.java) { service.saveResult(orgA, 2, "3", "0", 3) }
        assertEquals("E", service.getMatch(orgA, 2).winner?.name)
    }

    @Test
    fun `organization B can neither read nor change organization A's tournament`() {
        assertThrows(TournamentError::class.java) { service.getTournament(orgB) }
        assertThrows(TournamentError::class.java) { service.saveResult(orgB, 2, "3", "0", 1) }
        // Even directly in the repository, A's tournament cannot be stored under B.
        assertThrows(TournamentError::class.java) { repository.save(orgB, service.getTournament(orgA)) }

        assertNull(repository.find(orgB))
        assertNull(service.getMatch(orgA, 2).winner) // A's data untouched
    }
}
