// Organization (tenant) identifier. Every repository and service call takes one.
data class OrgId(val value: String)

// Seed = order in which the team was entered (1 = first entered = strongest).
data class Team(val name: String, val seed: Int)

// One match of the bracket. number = M1, M2, ... across the whole bracket;
// round = 1, 2, ...; index = k (1-based) inside that round.
// home/away == null means the team is not known yet (or, in round 1, a bye).
// version starts at 1 and grows by 1 on every change; a save must name the version it was based on.
data class Match(
    val number: Int,
    val round: Int,
    val index: Int,
    val home: Team?,
    val away: Team?,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val winner: Team? = null,
    val version: Int = 1,
)

// One Single Elimination tournament, owned by exactly one organization.
data class Tournament(
    val org: OrgId,
    val name: String,
    val teams: List<Team>,
    val matches: List<Match>,
)

// The only error type of the prototype; the message is shown to the user as-is.
class TournamentError(message: String) : Exception(message)
