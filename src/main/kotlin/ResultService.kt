// All business rules: creating a tournament and saving match results.
class ResultService(private val repository: TournamentRepository) {

    // Seed = entry order: the first name gets seed 1.
    fun createTournament(org: OrgId, name: String, teamNames: List<String>): Tournament {
        val teams = teamNames.mapIndexed { i, teamName -> Team(teamName, seed = i + 1) }
        val tournament = Tournament(org, name, teams, BracketGenerator.generate(teams))
        repository.save(org, tournament)
        return tournament
    }

    fun getTournament(org: OrgId): Tournament =
        repository.find(org) ?: throw TournamentError("Šioje organizacijoje turnyras nerastas")

    fun getMatch(org: OrgId, number: Int): Match =
        getTournament(org).matches.find { it.number == number } ?: throw TournamentError("Mačas M$number nerastas")

    // Saves a result. expectedVersion = the match version the user saw when opening the match.
    // @Synchronized: only one save runs at a time, so of two saves with the same version
    // exactly one succeeds (the first) and the other gets the "already changed" error.
    @Synchronized
    fun saveResult(org: OrgId, number: Int, homeText: String, awayText: String, expectedVersion: Int): Match {
        val tournament = getTournament(org) // only this organization's tournament is reachable
        val matches = tournament.matches.toMutableList()
        val match = matches.find { it.number == number } ?: throw TournamentError("Mačas M$number nerastas")
        val home = match.home
        val away = match.away
        if (home == null || away == null) throw TournamentError("Šiame mače dar nėra abiejų komandų")
        if (match.version != expectedVersion) {
            val current = if (match.homeScore == null) "dar neįvestas" else "${match.homeScore}:${match.awayScore}"
            throw TournamentError("Rezultatas jau pakeistas. Dabartinis rezultatas: $current")
        }

        val homeScore = parseScore(homeText)
        val awayScore = parseScore(awayText)
        if (homeScore == awayScore) throw TournamentError("Šiame formate rezultatas negali būti lygus")

        val next = BracketGenerator.nextMatchOf(matches, match)
        if (next?.winner != null) {
            throw TournamentError("Negalima keisti: laimėtojo kitas mačas jau turi rezultatą")
        }

        val winner = if (homeScore > awayScore) home else away
        val saved = match.copy(homeScore = homeScore, awayScore = awayScore, winner = winner, version = match.version + 1)
        matches[matches.indexOf(match)] = saved
        BracketGenerator.advanceWinner(matches, match, winner)
        repository.save(org, tournament.copy(matches = matches))
        return saved
    }

    // Empty input = 0. Not a whole number or negative = error.
    private fun parseScore(text: String): Int {
        if (text.isBlank()) return 0
        val score = text.trim().toIntOrNull() ?: throw TournamentError("Rezultatas turi būti sveikasis skaičius")
        if (score < 0) throw TournamentError("Rezultatas negali būti neigiamas")
        return score
    }
}
