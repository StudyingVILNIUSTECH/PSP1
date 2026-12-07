import kotlin.system.exitProcess

// Console menu only: reads input, calls ResultService, prints. No business rules here.

// The two hardcoded organizations (tenants). The menu just chooses which one is "logged in".
val ORG_A = OrgId("org-a")
val ORG_B = OrgId("org-b")
val ORG_NAMES = mapOf(ORG_A to "Organizacija A", ORG_B to "Organizacija B")

fun main() {
    val service = ResultService(InMemoryTournamentRepository())
    var org = ORG_A
    while (true) {
        println()
        println("=== Turnyrų prototipas | aktyvi: ${ORG_NAMES[org]} ===")
        println("1. Pakeisti organizaciją")
        println("2. Sukurti turnyrą")
        println("3. Sukurti pavyzdinį turnyrą (6 komandos A–F)")
        println("4. Rodyti turnyro lentelę")
        println("5. Įvesti mačo rezultatą")
        println("6. Du administratoriai saugo tą patį mačą (konfliktas)")
        println("0. Išeiti")
        try {
            when (ask("Pasirinkimas")) {
                "1" -> org = if (org == ORG_A) ORG_B else ORG_A
                "2" -> createTournament(service, org)
                "3" -> createSample(service, org)
                "4" -> printBracket(service.getTournament(org))
                "5" -> enterResult(service, org)
                "6" -> conflictDemo(service, org)
                "0" -> return
                else -> println("Tokio pasirinkimo nėra")
            }
        } catch (e: TournamentError) {
            println("KLAIDA: ${e.message}")
        }
    }
}

fun ask(prompt: String): String {
    print("$prompt: ")
    return readlnOrNull() ?: exitProcess(0) // input closed -> quit
}

fun createTournament(service: ResultService, org: OrgId) {
    val name = ask("Turnyro pavadinimas")
    println("Įveskite komandas (pirma įvesta = 1 seed). Tuščia eilutė – pabaiga.")
    val teamNames = mutableListOf<String>()
    while (true) {
        val teamName = ask("Komanda ${teamNames.size + 1}")
        if (teamName.isBlank()) break
        teamNames.add(teamName.trim())
    }
    printBracket(service.createTournament(org, name, teamNames))
}

// The example from the design document (section 3): 6 teams A–F.
fun createSample(service: ResultService, org: OrgId) {
    val teamNames = listOf("A", "B", "C", "D", "E", "F")
    printBracket(service.createTournament(org, "Kauno TF2 turnyras", teamNames))
}

fun printBracket(tournament: Tournament) {
    println("Turnyras: ${tournament.name} (${ORG_NAMES[tournament.org]})")
    for ((round, matches) in tournament.matches.groupBy { it.round }) {
        println("-- $round etapas --")
        for (match in matches) println("  " + describe(match))
    }
    val champion = tournament.matches.last().winner // the last match is the final
    if (champion != null) println("TURNYRO LAIMĖTOJAS: ${champion.name}")
}

fun teamName(team: Team?): String = if (team == null) "?" else "${team.name} (${team.seed})"

fun describe(match: Match): String {
    val id = "M${match.number}"
    if (match.round == 1 && match.away == null) return "$id ${teamName(match.home)} – bye, patenka į kitą etapą"
    val score = if (match.homeScore == null) "vs" else "${match.homeScore} : ${match.awayScore}"
    val result = if (match.winner == null) "" else "  -> laimėjo ${match.winner.name}"
    return "$id ${teamName(match.home)} $score ${teamName(match.away)}$result  (versija ${match.version})"
}

fun askMatchNumber(): Int =
    ask("Mačo nr. (pvz. 2 = M2)").trim().removePrefix("M").toIntOrNull()
        ?: throw TournamentError("Mačo nr. turi būti skaičius")

fun enterResult(service: ResultService, org: OrgId) {
    val number = askMatchNumber()
    val match = service.getMatch(org, number)
    println("Mačas: ${describe(match)}")
    val home = ask("${teamName(match.home)} taškai (tuščia = 0)")
    val away = ask("${teamName(match.away)} taškai (tuščia = 0)")
    // match.version = the version this user saw; the service rejects the save if it changed.
    val saved = service.saveResult(org, number, home, away, match.version)
    println("Išsaugota: ${describe(saved)}")
}

// Both administrators open the same match (same version), type results, then both press "Save".
fun conflictDemo(service: ResultService, org: OrgId) {
    val number = askMatchNumber()
    val version = service.getMatch(org, number).version
    println("Abu administratoriai atidarė M$number, kurio versija $version.")
    val home1 = ask("Admin1: viršutinės komandos taškai")
    val away1 = ask("Admin1: apatinės komandos taškai")
    val home2 = ask("Admin2: viršutinės komandos taškai")
    val away2 = ask("Admin2: apatinės komandos taškai")
    trySave("Admin1") { service.saveResult(org, number, home1, away1, version) }
    trySave("Admin2") { service.saveResult(org, number, home2, away2, version) }
}

fun trySave(who: String, save: () -> Match) {
    try {
        println("$who: išsaugota ${describe(save())}")
    } catch (e: TournamentError) {
        println("$who: KLAIDA: ${e.message}")
    }
}
