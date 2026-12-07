object BracketGenerator {
    const val MIN_TEAMS = 2
    const val MAX_TEAMS = 16

    // Builds all matches of a Single Elimination bracket (teams[0] = seed 1).
    fun generate(teams: List<Team>): List<Match> {
        if (teams.size !in MIN_TEAMS..MAX_TEAMS) {
            throw TournamentError("Komandų turi būti nuo $MIN_TEAMS iki $MAX_TEAMS")
        }

        // Number of slots in round 1: the smallest power of two >= team count.
        var slots = 2
        while (slots < teams.size) slots *= 2

        val order = seedOrder(slots)
        val matches = mutableListOf<Match>()

        // Round 1: slots are taken in pairs. A seed larger than the team count does not
        // exist, so getOrNull gives null there = a bye for the opponent.
        for (k in 1..slots / 2) {
            val a = order[2 * k - 2]
            val b = order[2 * k - 1]
            val home = teams.getOrNull(minOf(a, b) - 1) // stronger seed listed first
            val away = teams.getOrNull(maxOf(a, b) - 1)
            matches.add(Match(number = matches.size + 1, round = 1, index = k, home = home, away = away))
        }

        // Later rounds: empty matches, each round has half as many as the previous one.
        // Numbers continue: for 8 slots round 1 is M1–M4, round 2 is M5–M6, the final is M7.
        var round = 2
        var count = slots / 4
        while (count >= 1) {
            for (k in 1..count) {
                matches.add(Match(number = matches.size + 1, round = round, index = k, home = null, away = null))
            }
            round++
            count /= 2
        }

        // Byes: a round-1 team without an opponent goes straight to round 2.
        for (match in matches.filter { it.round == 1 && it.away == null }) {
            val team = match.home!!
            matches[matches.indexOf(match)] = match.copy(winner = team)
            advanceWinner(matches, match, team)
        }
        return matches
    }

    // Standard seeding order of slots, top to bottom. For 8 slots: 1,8, 5,4, 3,6, 7,2
    // (matches 1–8, 4–5, 3–6, 2–7). Built by doubling: each seed s gets the partner
    // (n + 1 - s); at even positions s stays on top, at odd positions it goes below.
    // Result: seeds 1 and 2 end at opposite ends and can meet only in the final.
    fun seedOrder(slots: Int): List<Int> {
        var order = listOf(1)
        var n = 1
        while (n < slots) {
            n *= 2
            val next = mutableListOf<Int>()
            for ((i, s) in order.withIndex()) {
                if (i % 2 == 0) next.addAll(listOf(s, n + 1 - s)) else next.addAll(listOf(n + 1 - s, s))
            }
            order = next
        }
        return order
    }

    // The winner of match k goes to match ⌈k/2⌉ of the next round (null for the final).
    fun nextMatchOf(matches: List<Match>, match: Match): Match? =
        matches.find { it.round == match.round + 1 && it.index == (match.index + 1) / 2 }

    // Puts the winner into the next match: odd k -> top (home), even k -> bottom (away).
    fun advanceWinner(matches: MutableList<Match>, match: Match, winner: Team) {
        val next = nextMatchOf(matches, match) ?: return // the final has no next match
        val updated = if (match.index % 2 == 1) next.copy(home = winner) else next.copy(away = winner)
        matches[matches.indexOf(next)] = updated.copy(version = next.version + 1)
    }
}
