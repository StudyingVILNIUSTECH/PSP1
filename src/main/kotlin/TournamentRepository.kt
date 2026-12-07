// Storage, always addressed by organization: there is no call without an OrgId,
// so one organization can never reach another organization's data.
interface TournamentRepository {
    fun save(org: OrgId, tournament: Tournament)
    fun find(org: OrgId): Tournament?
}

// Prototype storage in memory (lost when the program stops). One tournament per organization.
class InMemoryTournamentRepository : TournamentRepository {
    private val data = mutableMapOf<OrgId, Tournament>()

    override fun save(org: OrgId, tournament: Tournament) {
        // Second guard: a tournament can only be stored under the organization that owns it.
        if (tournament.org != org) throw TournamentError("Negalima keisti kitos organizacijos turnyro")
        data[org] = tournament
    }

    override fun find(org: OrgId): Tournament? = data[org]
}
